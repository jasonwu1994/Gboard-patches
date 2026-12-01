package dev.jason.gboardpatches.extension.advancedvoice;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/** Typed stock capability policy for the formal Gboard 18.0.3 release. */
public final class GboardAdvancedVoiceStockPolicy {
    public static final String ENABLE_NGA_FLAG = "enable_nga";
    public static final String ENABLE_ADVANCED_FEATURES_FLAG =
            "enable_advanced_features_in_consolidated_sd_stack";
    public static final String ENABLE_DICTATION_SPLIT_INSTALL_FLAG =
            "enable_dictation_feature_split_install";
    public static final String HANDLE_FALLBACK_INSIDE_SD_STACK_FLAG =
            "handle_fallback_inside_sd_stack";
    public static final String ENABLE_STICKY_MIC_BACKGROUND_FLAG =
            "enable_sticky_mic_background";
    public static final String ENABLE_SODA_LONGFORM_EXPERIMENT_FLAG =
            "enable_soda_longform_experiment";
    /** Lets Smart Dictation pick its own S3 recognizer instead of the system voice IME. */
    public static final String ENABLE_S3_AS_FALLBACK_FLAG =
            "enable_s3_as_fallback_in_smart_dictation";
    /**
     * Reuses the on-device recognizer availability result. Without it, every keyboard open
     * repeats the check when the language has no on-device model, which connects the speech
     * recognizer service each time.
     */
    public static final String CACHE_AND_COALESCE_SBG_AVAILABILITY_CHECKS_FLAG =
            "cache_and_coalesce_sbg_availability_checks";

    private static final Set<String> STOCK_FLAGS = Collections.unmodifiableSet(
            new HashSet<String>(Arrays.asList(
                    ENABLE_NGA_FLAG,
                    ENABLE_ADVANCED_FEATURES_FLAG,
                    ENABLE_DICTATION_SPLIT_INSTALL_FLAG,
                    HANDLE_FALLBACK_INSIDE_SD_STACK_FLAG,
                    ENABLE_STICKY_MIC_BACKGROUND_FLAG,
                    ENABLE_SODA_LONGFORM_EXPERIMENT_FLAG,
                    ENABLE_S3_AS_FALLBACK_FLAG,
                    CACHE_AND_COALESCE_SBG_AVAILABILITY_CHECKS_FLAG)));

    private GboardAdvancedVoiceStockPolicy() {
    }

    public static Object maybeForceStockFlag(String flagName, Object originalResult) {
        return maybeForceStockFlag(flagName, originalResult, false);
    }

    /**
     * Rambler records through its own recognizer. While it is the selected voice input, every
     * flag here keeps its stock value, so the Smart Dictation stack stays off and does not
     * connect the speech recognizer each time the keyboard opens.
     */
    public static Object maybeForceStockFlag(
            String flagName,
            Object originalResult,
            boolean ramblerSelected) {
        if (ramblerSelected
                || !STOCK_FLAGS.contains(flagName)
                || !(originalResult instanceof Boolean)) {
            return originalResult;
        }
        return Boolean.TRUE;
    }

    public static boolean isTargetFlagName(String flagName) {
        return STOCK_FLAGS.contains(flagName);
    }
}
