package dev.jason.gboardpatches.extension.webclipboard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Record of which network sources were blocked for wrong pairing codes, kept for
 * {@link #RETENTION_MS}.
 *
 * <p>The record is one string so it fits in a single preference: one line per source,
 * {@code source<TAB>blockCount<TAB>firstBlockedAtMs<TAB>lastBlockedAtMs}. Parsing drops anything
 * malformed, expired or dated in the future.
 */
public final class WebClipboardPairingBlockHistory {
    public static final long RETENTION_MS = 24L * 60L * 60L * 1_000L;
    public static final int MAX_ENTRIES = 64;
    private static final int MAX_SOURCE_LENGTH = 64;
    private static final int MAX_SERIALIZED_LENGTH = 16 * 1024;
    private static final int MAX_BLOCK_COUNT = 1_000_000;
    private static final long MAX_CLOCK_SKEW_MS = 5L * 60L * 1_000L;
    private static final Comparator<Entry> NEWEST_FIRST = (left, right) -> {
        int byTime = Long.compare(right.lastBlockedAtMs, left.lastBlockedAtMs);
        return byTime != 0 ? byTime : left.source.compareTo(right.source);
    };

    public static final class Entry {
        public final String source;
        public final int blockCount;
        public final long firstBlockedAtMs;
        public final long lastBlockedAtMs;

        Entry(String source, int blockCount, long firstBlockedAtMs, long lastBlockedAtMs) {
            this.source = source;
            this.blockCount = blockCount;
            this.firstBlockedAtMs = firstBlockedAtMs;
            this.lastBlockedAtMs = lastBlockedAtMs;
        }
    }

    private WebClipboardPairingBlockHistory() {
    }

    /** Entries still inside the retention window, most recently blocked first. */
    public static List<Entry> parse(String serialized, long nowWallMs) {
        List<Entry> entries = new ArrayList<>();
        if (serialized == null || serialized.isEmpty()
                || serialized.length() > MAX_SERIALIZED_LENGTH) {
            return entries;
        }
        for (String line : serialized.split("\n")) {
            Entry entry = parseLine(line);
            if (entry == null || !isRetained(entry, nowWallMs)
                    || indexOf(entries, entry.source) >= 0) {
                continue;
            }
            entries.add(entry);
        }
        Collections.sort(entries, NEWEST_FIRST);
        if (entries.size() > MAX_ENTRIES) {
            entries = new ArrayList<>(entries.subList(0, MAX_ENTRIES));
        }
        return entries;
    }

    /** Adds one block to the record and returns the new serialized form. */
    public static String recordBlock(String serialized, String source, long blockedAtWallMs) {
        if (blockedAtWallMs <= 0L) {
            // Without a usable time the kept entries cannot be aged, so nothing is changed.
            return serialized == null ? "" : serialized;
        }
        List<Entry> entries = parse(serialized, blockedAtWallMs);
        if (!isUsableSource(source)) {
            return serialize(entries);
        }
        int existingIndex = indexOf(entries, source);
        if (existingIndex >= 0) {
            Entry existing = entries.remove(existingIndex);
            entries.add(new Entry(
                    source,
                    Math.min(MAX_BLOCK_COUNT, existing.blockCount + 1),
                    Math.min(existing.firstBlockedAtMs, blockedAtWallMs),
                    Math.max(existing.lastBlockedAtMs, blockedAtWallMs)));
        } else {
            entries.add(new Entry(source, 1, blockedAtWallMs, blockedAtWallMs));
        }
        Collections.sort(entries, NEWEST_FIRST);
        while (entries.size() > MAX_ENTRIES) {
            entries.remove(entries.size() - 1);
        }
        return serialize(entries);
    }

    public static String serialize(List<Entry> entries) {
        StringBuilder builder = new StringBuilder();
        if (entries == null) {
            return "";
        }
        for (Entry entry : entries) {
            if (entry == null || !isUsableSource(entry.source)) {
                continue;
            }
            if (builder.length() > 0) {
                builder.append('\n');
            }
            builder.append(entry.source)
                    .append('\t').append(entry.blockCount)
                    .append('\t').append(entry.firstBlockedAtMs)
                    .append('\t').append(entry.lastBlockedAtMs);
        }
        return builder.toString();
    }

    private static Entry parseLine(String line) {
        if (line == null || line.isEmpty()) {
            return null;
        }
        String[] fields = line.split("\t", -1);
        if (fields.length != 4 || !isUsableSource(fields[0])) {
            return null;
        }
        try {
            int blockCount = Integer.parseInt(fields[1]);
            long firstBlockedAtMs = Long.parseLong(fields[2]);
            long lastBlockedAtMs = Long.parseLong(fields[3]);
            if (blockCount < 1 || blockCount > MAX_BLOCK_COUNT
                    || firstBlockedAtMs <= 0L || lastBlockedAtMs < firstBlockedAtMs) {
                return null;
            }
            return new Entry(fields[0], blockCount, firstBlockedAtMs, lastBlockedAtMs);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private static boolean isRetained(Entry entry, long nowWallMs) {
        long ageMs = nowWallMs - entry.lastBlockedAtMs;
        return ageMs < RETENTION_MS && ageMs >= -MAX_CLOCK_SKEW_MS;
    }

    private static int indexOf(List<Entry> entries, String source) {
        for (int index = 0; index < entries.size(); index++) {
            if (entries.get(index).source.equals(source)) {
                return index;
            }
        }
        return -1;
    }

    private static boolean isUsableSource(String source) {
        if (source == null || source.isEmpty() || source.length() > MAX_SOURCE_LENGTH) {
            return false;
        }
        for (int index = 0; index < source.length(); index++) {
            char current = source.charAt(index);
            boolean allowed = (current >= '0' && current <= '9')
                    || (current >= 'a' && current <= 'z')
                    || (current >= 'A' && current <= 'Z')
                    || current == '.' || current == ':' || current == '/';
            if (!allowed) {
                return false;
            }
        }
        return true;
    }
}
