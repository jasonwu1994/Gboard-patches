package dev.jason.gboardpatches.extension.featureflags;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Smart Compose needs both halves of the inline suggestion path: the keyboard surface that draws
 * the gray completion and the decoder routing that produces it. All of these flags default to
 * {@code false} in the APK and are normally turned on remotely.
 *
 * <p>The decoder also needs the next word threshold it receives with the remote values. With the
 * APK default of {@code -1.05} it drops every multiword completion before it reaches the keyboard,
 * so a keyboard without remote values never shows one even with all flags on. That threshold is
 * moved to the remote value {@code -1.25} only while it still holds the APK default.
 *
 * <p>The keyboard also applies its own runtime override to the decoder flag: it clears it for
 * apps outside its inline app list and for any language set other than a single supported
 * language. A value placed by that override is kept, so the decoder side only turns on where the
 * keyboard itself considers inline suggestions supported.
 */
public final class GboardInlineSuggestionsPolicy {
    public static final String CLIENT_SIDE_FLAG = "enable_inline_suggestions_on_client_side";
    public static final String DECODER_SIDE_FLAG = "enable_inline_suggestions_on_decoder_side";
    public static final String MULTIWORD_PREDICTIONS_FLAG =
            "enable_multiword_predictions_as_inline_from_crank_cifg";
    public static final String MULTIWORD_SUGGESTIONS_FLAG =
            "enable_multiword_suggestions_as_inline_from_crank_cifg";
    public static final String AUTOCORRECTION_FLAG =
            "enable_inline_suggestions_with_ac_from_crank_cifg";
    public static final String NEXT_WORD_THRESHOLD_FLAG = "nwp_local_one_step_threshold";
    public static final double STOCK_NEXT_WORD_THRESHOLD = -1.05d;
    public static final double REMOTE_NEXT_WORD_THRESHOLD = -1.25d;

    private static final Set<String> TARGET_FLAGS = Collections.unmodifiableSet(
            new LinkedHashSet<>(Arrays.asList(
                    CLIENT_SIDE_FLAG,
                    DECODER_SIDE_FLAG,
                    MULTIWORD_PREDICTIONS_FLAG,
                    MULTIWORD_SUGGESTIONS_FLAG,
                    AUTOCORRECTION_FLAG,
                    NEXT_WORD_THRESHOLD_FLAG)));

    private GboardInlineSuggestionsPolicy() {
    }

    public static boolean isTargetFlagName(String flagName) {
        return flagName != null && TARGET_FLAGS.contains(flagName);
    }

    /** Whether {@link #apply} would replace this read, before any override check. */
    public static boolean needsForce(String flagName, Object current) {
        if (NEXT_WORD_THRESHOLD_FLAG.equals(flagName)) {
            return current instanceof Double
                    && ((Double) current).doubleValue() == STOCK_NEXT_WORD_THRESHOLD;
        }
        return Boolean.FALSE.equals(current) && isTargetFlagName(flagName);
    }

    /**
     * @param runtimeOverride whether the keyboard placed the current value through its own runtime
     *     override layer rather than through the APK default or a remote value
     */
    public static Object apply(String flagName, Object current, boolean runtimeOverride) {
        if (!needsForce(flagName, current) || runtimeOverride) {
            return current;
        }
        if (NEXT_WORD_THRESHOLD_FLAG.equals(flagName)) {
            return Double.valueOf(REMOTE_NEXT_WORD_THRESHOLD);
        }
        return Boolean.TRUE;
    }
}
