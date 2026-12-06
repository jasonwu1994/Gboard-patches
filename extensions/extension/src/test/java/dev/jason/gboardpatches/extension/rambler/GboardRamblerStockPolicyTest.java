package dev.jason.gboardpatches.extension.rambler;

import org.junit.After;
import org.junit.Assert;
import org.junit.Test;

public final class GboardRamblerStockPolicyTest {
    @After
    public void tearDown() {
        GboardRamblerOfficialSelectionRuntime.resetForTests();
    }

    @Test
    public void formalBooleanAndLongFlagsRetainTheirTypes() {
        Assert.assertSame(Boolean.TRUE,
                GboardRamblerStockPolicy.maybeForceStockRouteValue(
                        GboardRamblerStockPolicy.SHOW_RAMBLER_DICT_SETTINGS_FLAG,
                        Boolean.FALSE));
        Assert.assertEquals(Long.valueOf(2L),
                GboardRamblerStockPolicy.maybeForceStockRouteValue(
                        GboardRamblerStockPolicy.AD_ACTIVATION_TYPE_FLAG,
                        Long.valueOf(0L)));
        Integer wrongType = Integer.valueOf(2);
        Assert.assertSame(wrongType,
                GboardRamblerStockPolicy.maybeForceStockRouteValue(
                        GboardRamblerStockPolicy.AD_ACTIVATION_TYPE_FLAG,
                        wrongType));
    }

    @Test
    public void userFeatureCacheModuleIsStartedSoAddedVoiceCorrectionsAreSaved() {
        String flag = "enable_user_feature_cache";
        Assert.assertTrue(GboardRamblerStockPolicy.isTargetFlagName(flag));
        Assert.assertEquals(Boolean.TRUE,
                GboardRamblerStockPolicy.maybeForceStockRouteValue(flag, Boolean.FALSE));
        Long wrongType = Long.valueOf(0L);
        Assert.assertSame(wrongType,
                GboardRamblerStockPolicy.maybeForceStockRouteValue(flag, wrongType));
    }

    @Test
    public void deactivationDelayIsRaisedToTheRotationGrace() {
        String flag = GboardRamblerStockPolicy.AGENTIC_DICTATION_DEACTIVATION_DELAY_MS_FLAG;
        Assert.assertTrue(GboardRamblerStockPolicy.isTargetFlagName(flag));
        Assert.assertEquals(Long.valueOf(250L),
                GboardRamblerStockPolicy.maybeForceStockRouteValue(flag, Long.valueOf(0L)));
        Assert.assertEquals(Long.valueOf(400L),
                GboardRamblerStockPolicy.maybeForceStockRouteValue(flag, Long.valueOf(400L)));
    }

    @Test
    public void ramblerSelectionIsKeptForTheProcessAndIgnoredInVoiceSettings() {
        GboardRamblerOfficialSelectionRuntime.updateOfficialSelection(true);
        GboardRamblerOfficialSelectionRuntime.enterVoiceSettingsScope();
        try {
            Assert.assertFalse(GboardRamblerOfficialSelectionRuntime.isRamblerSelectedForProcess());
        } finally {
            GboardRamblerOfficialSelectionRuntime.exitVoiceSettingsScope();
        }
        Assert.assertTrue(GboardRamblerOfficialSelectionRuntime.isRamblerSelectedForProcess());
        GboardRamblerOfficialSelectionRuntime.updateOfficialSelection(false);
        Assert.assertTrue(GboardRamblerOfficialSelectionRuntime.isRamblerSelectedForProcess());
    }

    @Test
    public void unknownSelectionIsKeptAsNotRambler() {
        Assert.assertFalse(GboardRamblerOfficialSelectionRuntime.isRamblerSelectedForProcess());
        GboardRamblerOfficialSelectionRuntime.updateOfficialSelection(true);
        Assert.assertFalse(GboardRamblerOfficialSelectionRuntime.isRamblerSelectedForProcess());
    }

    @Test
    public void agenticCapabilityFollowsOfficialSelectionAndScopes() {
        GboardRamblerOfficialSelectionRuntime.updateOfficialSelection(false);
        Assert.assertSame(Boolean.FALSE,
                GboardRamblerStockPolicy.maybeForceStockRouteValue(
                        GboardRamblerStockPolicy.ENABLE_AGENTIC_DICTATION_FLAG,
                        Boolean.FALSE));

        GboardRamblerOfficialSelectionRuntime.enterVoiceSettingsScope();
        Assert.assertSame(Boolean.TRUE,
                GboardRamblerStockPolicy.maybeForceStockRouteValue(
                        GboardRamblerStockPolicy.ENABLE_AGENTIC_DICTATION_FLAG,
                        Boolean.FALSE));
        GboardRamblerOfficialSelectionRuntime.exitVoiceSettingsScope();

        GboardRamblerOfficialSelectionRuntime.updateOfficialSelection(true);
        Assert.assertSame(Boolean.TRUE,
                GboardRamblerStockPolicy.maybeForceStockRouteValue(
                        GboardRamblerStockPolicy.ENABLE_AGENTIC_DICTATION_FLAG,
                        Boolean.FALSE));
        GboardRamblerOfficialSelectionRuntime.enterDefaultSelectionSuppression();
        Assert.assertSame(Boolean.FALSE,
                GboardRamblerStockPolicy.maybeForceStockRouteValue(
                        GboardRamblerStockPolicy.ENABLE_AGENTIC_DICTATION_FLAG,
                        Boolean.FALSE));
    }

    @Test
    public void voiceCorrectionsPageVisibilityFlagsAreForcedButUserChoicesAreNot() {
        String[] pageFlags = {
                "enable_rambler_voice_correction_list_setting",
                "show_personal_dict_biasing_settings_toggle",
                "show_clear_all_corrected_words_settings",
                "enable_rambler_voice_correction_list_import_export",
        };
        for (String flag : pageFlags) {
            Assert.assertTrue(GboardRamblerStockPolicy.isTargetFlagName(flag));
            Assert.assertEquals(Boolean.TRUE,
                    GboardRamblerStockPolicy.maybeForceStockRouteValue(flag, Boolean.FALSE));
        }
        // The page's own switch stays the user's choice.
        Assert.assertFalse(GboardRamblerStockPolicy.isTargetFlagName(
                "enable_user_contact_biasing"));
    }

    @Test
    public void userFeatureCacheGainsTheLocalVoiceCorrectionsStoreOnlyWhenMissing() {
        String flag = "enabled_user_feature_cache_features";
        Assert.assertTrue(GboardRamblerStockPolicy.isTargetFlagName(flag));
        // diting remote value: features 1, 2, 3 and 5.
        byte[] remote = java.util.Base64.getDecoder().decode("CgISAAoCGgAKAiIACgIyAA==");
        byte[] museStats = {0x0a, 0x03, (byte) 0xba, 0x01, 0x00};
        byte[] expected = java.util.Arrays.copyOf(remote, remote.length + museStats.length);
        System.arraycopy(museStats, 0, expected, remote.length, museStats.length);
        Assert.assertArrayEquals(expected,
                (byte[]) GboardRamblerStockPolicy.maybeForceStockRouteValue(flag, remote));
        // Already listed (field 23): unchanged. Field 24 is a different store.
        Assert.assertSame(expected,
                GboardRamblerStockPolicy.maybeForceStockRouteValue(flag, expected));
        byte[] apkDefault = java.util.Base64.getDecoder().decode(
                "CgISAAoCGgAKAiIACgIyAAoCUgAKAnIACgJ6AAoDggEACgOKAQAKA6oBAAoDwgEA");
        byte[] apkDefaultWithMuse = (byte[]) GboardRamblerStockPolicy
                .maybeForceStockRouteValue(flag, apkDefault);
        Assert.assertEquals(apkDefault.length + museStats.length, apkDefaultWithMuse.length);
        byte[] empty = new byte[0];
        Assert.assertSame(empty, GboardRamblerStockPolicy.maybeForceStockRouteValue(flag, empty));
        byte[] malformed = {0x12, 0x00};
        Assert.assertSame(malformed,
                GboardRamblerStockPolicy.maybeForceStockRouteValue(flag, malformed));
        Assert.assertEquals("other", GboardRamblerStockPolicy.maybeForceStockRouteValue(
                flag, "other"));
    }
}
