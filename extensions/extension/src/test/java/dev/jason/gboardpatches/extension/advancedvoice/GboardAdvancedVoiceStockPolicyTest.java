package dev.jason.gboardpatches.extension.advancedvoice;

import org.junit.Assert;
import org.junit.Test;

public final class GboardAdvancedVoiceStockPolicyTest {
    private static final String[] FLAGS = new String[] {
            GboardAdvancedVoiceStockPolicy.ENABLE_NGA_FLAG,
            GboardAdvancedVoiceStockPolicy.ENABLE_ADVANCED_FEATURES_FLAG,
            GboardAdvancedVoiceStockPolicy.ENABLE_DICTATION_SPLIT_INSTALL_FLAG,
            GboardAdvancedVoiceStockPolicy.HANDLE_FALLBACK_INSIDE_SD_STACK_FLAG,
            GboardAdvancedVoiceStockPolicy.ENABLE_STICKY_MIC_BACKGROUND_FLAG,
            GboardAdvancedVoiceStockPolicy.ENABLE_SODA_LONGFORM_EXPERIMENT_FLAG,
            GboardAdvancedVoiceStockPolicy.ENABLE_S3_AS_FALLBACK_FLAG,
            GboardAdvancedVoiceStockPolicy.CACHE_AND_COALESCE_SBG_AVAILABILITY_CHECKS_FLAG
    };

    @Test
    public void eightFormalBooleanFlagsAreEnabledWithStrictTyping() {
        for (String flag : FLAGS) {
            Assert.assertSame(Boolean.TRUE,
                    GboardAdvancedVoiceStockPolicy.maybeForceStockFlag(
                            flag, Boolean.FALSE));
        }
        Object wrongType = "false";
        Assert.assertSame(wrongType,
                GboardAdvancedVoiceStockPolicy.maybeForceStockFlag(
                        FLAGS[0], wrongType));
        Assert.assertFalse(GboardAdvancedVoiceStockPolicy.isTargetFlagName(
                "immediately_end_dictation_on_keyboard_hidden"));
    }

    @Test
    public void ramblerSelectionKeepsEveryStockValue() {
        for (String flag : FLAGS) {
            Assert.assertSame(Boolean.FALSE,
                    GboardAdvancedVoiceStockPolicy.maybeForceStockFlag(
                            flag, Boolean.FALSE, true));
        }
    }
}
