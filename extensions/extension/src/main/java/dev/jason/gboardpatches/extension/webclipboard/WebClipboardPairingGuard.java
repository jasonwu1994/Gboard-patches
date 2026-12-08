package dev.jason.gboardpatches.extension.webclipboard;

import java.net.InetAddress;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Limits pairing code guesses per network source.
 *
 * <p>After {@link #MAX_FAILED_ATTEMPTS} different wrong codes from one source, that source is
 * blocked for {@link #BLOCK_DURATION_MS}. While blocked, even the correct code is refused. State
 * lives in memory only, so a new instance (the portal restarting) starts with no blocks.
 *
 * <p>A correct code does not clear earlier wrong codes. Several devices can share one source,
 * and a paired browser sends the correct code every few seconds; clearing on success would let
 * a guesser behind the same source try without ever reaching the limit. Wrong codes are
 * forgotten once the source has sent no new wrong code for {@link #FAILURE_MEMORY_MS}.
 *
 * <p>A source is one IPv4 address or one IPv6 /64 network, because a single device can use any
 * address inside its /64.
 *
 * <p>At most {@link #MAX_TRACKED_SOURCES} sources are tracked. A source's record can only be
 * dropped to make room once it is not blocked and holds no remembered wrong code. When no
 * record can be dropped, every untracked source shares one extra record, so each wrong guess is
 * always counted somewhere and the total guess rate stays bounded no matter how many addresses
 * are used.
 */
public final class WebClipboardPairingGuard {
    public static final int MAX_FAILED_ATTEMPTS = 5;
    public static final long BLOCK_DURATION_MS = 60_000L;
    public static final long FAILURE_MEMORY_MS = 10L * 60_000L;
    public static final int MAX_TRACKED_SOURCES = 256;
    private static final String UNKNOWN_SOURCE = "unknown";

    public interface Clock {
        /** Milliseconds from a clock that never goes backwards. */
        long monotonicMs();

        /** Milliseconds since the epoch, used only to label when a block started. */
        long wallMs();
    }

    public interface BlockListener {
        void onSourceBlocked(String source, long blockedAtWallMs);
    }

    public enum Verdict {
        AUTHORIZED,
        REJECTED,
        BLOCKED
    }

    public static final class Decision {
        private static final Decision AUTHORIZED = new Decision(Verdict.AUTHORIZED, 0L);
        private static final Decision REJECTED = new Decision(Verdict.REJECTED, 0L);

        public final Verdict verdict;
        public final long retryAfterMs;

        private Decision(Verdict verdict, long retryAfterMs) {
            this.verdict = verdict;
            this.retryAfterMs = retryAfterMs;
        }

        public boolean isAuthorized() {
            return verdict == Verdict.AUTHORIZED;
        }

        public boolean isBlocked() {
            return verdict == Verdict.BLOCKED;
        }

        /** Whole seconds until the block ends, rounded up; 0 when not blocked. */
        public int retryAfterSeconds() {
            return toSeconds(retryAfterMs);
        }
    }

    public static final class ActiveBlock {
        public final String source;
        public final long remainingMs;

        private ActiveBlock(String source, long remainingMs) {
            this.source = source;
            this.remainingMs = remainingMs;
        }

        public int remainingSeconds() {
            return toSeconds(remainingMs);
        }
    }

    private static final class SourceState {
        private final Set<String> wrongAttempts = new HashSet<>();
        private boolean blocked;
        private long blockedUntilMs;
        private long lastFailureMs;
    }

    private static final Clock SYSTEM_CLOCK = new Clock() {
        @Override
        public long monotonicMs() {
            return System.nanoTime() / 1_000_000L;
        }

        @Override
        public long wallMs() {
            return System.currentTimeMillis();
        }
    };

    private final Object lock = new Object();
    private final Clock clock;
    private final Map<String, SourceState> sources = new LinkedHashMap<>();
    private final SourceState overflow = new SourceState();
    private volatile BlockListener blockListener;

    public WebClipboardPairingGuard() {
        this(SYSTEM_CLOCK);
    }

    public WebClipboardPairingGuard(Clock clock) {
        this.clock = clock == null ? SYSTEM_CLOCK : clock;
    }

    public void setBlockListener(BlockListener listener) {
        blockListener = listener;
    }

    /**
     * Checks one supplied pairing code. The block check, the comparison and the failure count
     * happen under one lock, so parallel requests cannot get more guesses than the limit.
     *
     * <p>An empty supplied code is refused without counting as a guess.
     */
    public Decision authorize(InetAddress address, String expectedCode, String suppliedCode) {
        String source = sourceKey(address);
        String supplied = suppliedCode == null ? "" : suppliedCode.trim();
        long blockedAtWallMs;
        synchronized (lock) {
            long nowMs = clock.monotonicMs();
            SourceState state = sources.get(source);
            if (state == null && !hasRoomForNewSource(nowMs)) {
                state = overflow;
            }
            long remainingMs = remainingBlockMs(state, nowMs);
            if (remainingMs > 0L) {
                return new Decision(Verdict.BLOCKED, remainingMs);
            }
            if (supplied.isEmpty()) {
                return Decision.REJECTED;
            }
            if (WebClipboardPairingCodePolicy.matches(expectedCode, supplied)) {
                // The source's wrong codes stay counted; see the class comment.
                return Decision.AUTHORIZED;
            }
            forgetStaleAttempts(state, nowMs);
            if (state == null) {
                state = admit(source, nowMs);
            }
            state.wrongAttempts.add(WebClipboardPairingCodePolicy.attemptIdentity(supplied));
            state.lastFailureMs = nowMs;
            if (state.wrongAttempts.size() < MAX_FAILED_ATTEMPTS) {
                return Decision.REJECTED;
            }
            state.wrongAttempts.clear();
            state.blocked = true;
            state.blockedUntilMs = nowMs + BLOCK_DURATION_MS;
            blockedAtWallMs = clock.wallMs();
        }
        notifyBlocked(source, blockedAtWallMs);
        return new Decision(Verdict.BLOCKED, BLOCK_DURATION_MS);
    }

    /** Sources that are blocked right now, in the order they were first tracked. */
    public List<ActiveBlock> activeBlocks() {
        List<ActiveBlock> blocks = new ArrayList<>();
        synchronized (lock) {
            long nowMs = clock.monotonicMs();
            for (Map.Entry<String, SourceState> entry : sources.entrySet()) {
                long remainingMs = remainingBlockMs(entry.getValue(), nowMs);
                if (remainingMs > 0L) {
                    blocks.add(new ActiveBlock(entry.getKey(), remainingMs));
                }
            }
        }
        return Collections.unmodifiableList(blocks);
    }

    /**
     * Stable name of the network source behind an address: the dotted IPv4 address, or the
     * first four groups of an IPv6 address followed by {@code ::/64}.
     */
    public static String sourceKey(InetAddress address) {
        if (address == null) {
            return UNKNOWN_SOURCE;
        }
        byte[] bytes = address.getAddress();
        if (bytes == null) {
            return UNKNOWN_SOURCE;
        }
        if (bytes.length == 4) {
            return dottedQuad(bytes, 0);
        }
        if (bytes.length != 16) {
            return UNKNOWN_SOURCE;
        }
        if (isIpv4Mapped(bytes)) {
            return dottedQuad(bytes, 12);
        }
        StringBuilder builder = new StringBuilder(24);
        for (int group = 0; group < 4; group++) {
            int value = ((bytes[group * 2] & 0xFF) << 8) | (bytes[group * 2 + 1] & 0xFF);
            builder.append(Integer.toHexString(value)).append(':');
        }
        return builder.append(":/64").toString();
    }

    private long remainingBlockMs(SourceState state, long nowMs) {
        if (state == null || !state.blocked) {
            return 0L;
        }
        long remainingMs = state.blockedUntilMs - nowMs;
        if (remainingMs <= 0L) {
            state.blocked = false;
            state.blockedUntilMs = 0L;
            return 0L;
        }
        if (remainingMs > BLOCK_DURATION_MS) {
            // The clock stepped backwards; never hold a block longer than its duration.
            state.blockedUntilMs = nowMs + BLOCK_DURATION_MS;
            return BLOCK_DURATION_MS;
        }
        return remainingMs;
    }

    private boolean hasRoomForNewSource(long nowMs) {
        if (sources.size() < MAX_TRACKED_SOURCES) {
            return true;
        }
        for (SourceState state : sources.values()) {
            if (isDroppable(state, nowMs)) {
                return true;
            }
        }
        return false;
    }

    /** Only called after {@link #hasRoomForNewSource} returned true under the same lock. */
    private SourceState admit(String source, long nowMs) {
        if (sources.size() >= MAX_TRACKED_SOURCES) {
            Iterator<SourceState> iterator = sources.values().iterator();
            while (iterator.hasNext()) {
                if (isDroppable(iterator.next(), nowMs)) {
                    iterator.remove();
                    break;
                }
            }
        }
        SourceState state = new SourceState();
        sources.put(source, state);
        return state;
    }

    /**
     * A record may be dropped once forgetting it cannot give its source extra guesses: it is not
     * blocked and holds no remembered wrong code.
     */
    private boolean isDroppable(SourceState state, long nowMs) {
        if (remainingBlockMs(state, nowMs) > 0L) {
            return false;
        }
        forgetStaleAttempts(state, nowMs);
        return state.wrongAttempts.isEmpty();
    }

    /** Clears the wrong codes of a source that sent none for {@link #FAILURE_MEMORY_MS}. */
    private void forgetStaleAttempts(SourceState state, long nowMs) {
        if (state == null || state.wrongAttempts.isEmpty()) {
            return;
        }
        long idleMs = nowMs - state.lastFailureMs;
        if (idleMs < 0L) {
            // The clock stepped backwards; keep the wrong codes and restart their idle time.
            state.lastFailureMs = nowMs;
        } else if (idleMs >= FAILURE_MEMORY_MS) {
            state.wrongAttempts.clear();
        }
    }

    private void notifyBlocked(String source, long blockedAtWallMs) {
        BlockListener listener = blockListener;
        if (listener == null) {
            return;
        }
        try {
            listener.onSourceBlocked(source, blockedAtWallMs);
        } catch (Throwable ignored) {
            // Recording the block is best effort; the block itself is already in force.
        }
    }

    private static boolean isIpv4Mapped(byte[] bytes) {
        for (int index = 0; index < 10; index++) {
            if (bytes[index] != 0) {
                return false;
            }
        }
        return (bytes[10] & 0xFF) == 0xFF && (bytes[11] & 0xFF) == 0xFF;
    }

    private static String dottedQuad(byte[] bytes, int offset) {
        return (bytes[offset] & 0xFF) + "." + (bytes[offset + 1] & 0xFF)
                + "." + (bytes[offset + 2] & 0xFF) + "." + (bytes[offset + 3] & 0xFF);
    }

    private static int toSeconds(long durationMs) {
        if (durationMs <= 0L) {
            return 0;
        }
        return (int) Math.min(Integer.MAX_VALUE, (durationMs + 999L) / 1_000L);
    }
}
