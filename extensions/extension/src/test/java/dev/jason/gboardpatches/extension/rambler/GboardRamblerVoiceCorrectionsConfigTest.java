package dev.jason.gboardpatches.extension.rambler;

import java.util.Arrays;
import java.util.Base64;

import org.junit.Assert;
import org.junit.Test;

public final class GboardRamblerVoiceCorrectionsConfigTest {
    private static final byte[] MUSE_STATS_ENTRY = {0x0a, 0x03, (byte) 0xba, 0x01, 0x00};

    @Test
    public void featureListGainsMuseStatsOnlyWhenMissing() {
        // diting remote list: features 1, 2, 3 and 5.
        byte[] remote = Base64.getDecoder().decode("CgISAAoCGgAKAiIACgIyAA==");
        byte[] patched = GboardRamblerVoiceCorrectionsConfig.withMuseStatsFeature(remote);
        Assert.assertArrayEquals(concat(remote, MUSE_STATS_ENTRY), patched);
        Assert.assertSame(patched, GboardRamblerVoiceCorrectionsConfig.withMuseStatsFeature(
                patched));
        // A Pixel list that already has it, as Google ships it to Rambler devices.
        byte[] pixel = Base64.getDecoder().decode(
                "CgISAAoCGgAKAiIACgIqAAoCMgAKAhIACgIaAAoCIgAKAjIACgO6AQA=");
        Assert.assertSame(pixel, GboardRamblerVoiceCorrectionsConfig.withMuseStatsFeature(
                pixel));
        byte[] empty = new byte[0];
        Assert.assertSame(empty, GboardRamblerVoiceCorrectionsConfig.withMuseStatsFeature(empty));
        byte[] malformed = {0x12, 0x00};
        Assert.assertSame(malformed,
                GboardRamblerVoiceCorrectionsConfig.withMuseStatsFeature(malformed));
    }

    @Test
    public void missingMuseStatsConfigIsAddedWithStockDefaultsAndAWordLimit() {
        // diting remote params: field 2 only.
        byte[] remote = Base64.getDecoder().decode("EgoNmpmZPhXNzAw/");
        byte[] patched = GboardRamblerVoiceCorrectionsConfig.withMuseStatsWordLimit(remote);
        // 8: {8: 3, 16: 20, 17: 500}
        byte[] config = {0x42, 0x09, 0x40, 0x03, (byte) 0x80, 0x01, 0x14, (byte) 0x88, 0x01,
                (byte) 0xf4, 0x03};
        Assert.assertArrayEquals(concat(remote, config), patched);
        Assert.assertSame(patched,
                GboardRamblerVoiceCorrectionsConfig.withMuseStatsWordLimit(patched));
    }

    @Test
    public void existingMuseStatsConfigOnlyGainsTheLimit() {
        // 8: {8: 5}: keep the remote minimum, add only the limit as a merged field.
        byte[] remote = {0x42, 0x02, 0x40, 0x05};
        byte[] patched = GboardRamblerVoiceCorrectionsConfig.withMuseStatsWordLimit(remote);
        Assert.assertArrayEquals(concat(remote,
                new byte[] {0x42, 0x04, (byte) 0x88, 0x01, (byte) 0xf4, 0x03}), patched);
        // A remote limit is kept.
        byte[] limited = {0x42, 0x03, (byte) 0x88, 0x01, 0x0a};
        Assert.assertSame(limited,
                GboardRamblerVoiceCorrectionsConfig.withMuseStatsWordLimit(limited));
        byte[] truncated = {0x42, 0x05, 0x40};
        Assert.assertSame(truncated,
                GboardRamblerVoiceCorrectionsConfig.withMuseStatsWordLimit(truncated));
    }

    @Test
    public void stockPolicyRoutesBothFlagsThroughTheConfig() {
        Assert.assertTrue(GboardRamblerStockPolicy.isTargetFlagName(
                "enabled_user_feature_cache_features"));
        Assert.assertTrue(GboardRamblerStockPolicy.isTargetFlagName(
                "input_actions_processor_params"));
        Assert.assertEquals("other", GboardRamblerStockPolicy.maybeForceStockRouteValue(
                "input_actions_processor_params", "other"));
    }

    private static byte[] concat(byte[] first, byte[] second) {
        byte[] result = Arrays.copyOf(first, first.length + second.length);
        System.arraycopy(second, 0, result, first.length, second.length);
        return result;
    }
}
