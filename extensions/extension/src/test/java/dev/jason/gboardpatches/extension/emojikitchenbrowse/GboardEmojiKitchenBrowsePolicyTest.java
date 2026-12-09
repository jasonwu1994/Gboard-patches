package dev.jason.gboardpatches.extension.emojikitchenbrowse;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.junit.Test;

public final class GboardEmojiKitchenBrowsePolicyTest {
    private static final String EXPECTED_SHA256 =
            "e9725ecdd8c834051fb337f4ef9882fff385732c129c93690efb8159b151c520";

    @Test
    public void defaultDescriptorMatchesReviewedPayloadAndIsDefensivelyCopied() throws Exception {
        byte[] first = GboardEmojiKitchenBrowsePolicy.defaultDataFileGroup();
        assertEquals(852, first.length);
        assertEquals(EXPECTED_SHA256, sha256Hex(first));
        String ascii = new String(first, StandardCharsets.ISO_8859_1);
        assertTrue(ascii.contains("emoji_kitchen_data"));
        assertTrue(ascii.contains("emoji_kitchen.db"));
        assertTrue(ascii.contains("ek_db_info.pb"));
        assertTrue(ascii.contains("ek_mapping.pb"));
        assertTrue(ascii.contains("keyword_allowlists.pb"));

        byte originalFirstByte = first[0];
        first[0] = (byte) (originalFirstByte ^ 0xFF);
        byte[] second = GboardEmojiKitchenBrowsePolicy.defaultDataFileGroup();
        assertEquals(originalFirstByte, second[0]);
    }

    @Test
    public void enforcesDescriptorDirectlyWhenPatched() {
        Object fromEmpty = GboardEmojiKitchenBrowsePolicy.applyFlagValue(
                GboardEmojiKitchenBrowsePolicy.DATA_FILE_GROUP_FLAG, new byte[0]);
        assertTrue(fromEmpty instanceof byte[]);
        assertArrayEquals(
                GboardEmojiKitchenBrowsePolicy.defaultDataFileGroup(), (byte[]) fromEmpty);

        Object fromOtherBytes = GboardEmojiKitchenBrowsePolicy.applyFlagValue(
                GboardEmojiKitchenBrowsePolicy.DATA_FILE_GROUP_FLAG, new byte[] { 1, 2, 3 });
        assertTrue(fromOtherBytes instanceof byte[]);
        assertArrayEquals(
                GboardEmojiKitchenBrowsePolicy.defaultDataFileGroup(), (byte[]) fromOtherBytes);

        byte[] alreadyMatching = GboardEmojiKitchenBrowsePolicy.defaultDataFileGroup();
        assertSame(alreadyMatching, GboardEmojiKitchenBrowsePolicy.applyFlagValue(
                GboardEmojiKitchenBrowsePolicy.DATA_FILE_GROUP_FLAG, alreadyMatching));
    }

    @Test
    public void targetFlagMatchingAndHexDecodingValidateBoundaries() {
        assertTrue(GboardEmojiKitchenBrowsePolicy.isTargetFlagName(
                GboardEmojiKitchenBrowsePolicy.DATA_FILE_GROUP_FLAG));
        assertTrue(GboardEmojiKitchenBrowsePolicy.isTargetFlagName(
                GboardEmojiKitchenBrowsePolicy.TRANSITION_FLAG));
        assertTrue(GboardEmojiKitchenBrowsePolicy.isTargetFlagName(
                GboardEmojiKitchenBrowsePolicy.SHARE_CONFIRMATION_FLAG));
        assertTrue(GboardEmojiKitchenBrowsePolicy.isTargetFlagName(
                GboardEmojiKitchenBrowsePolicy.MIX_ANIMATION_FLAG));
        assertTrue(GboardEmojiKitchenBrowsePolicy.isTargetFlagName(
                GboardEmojiKitchenBrowsePolicy.SEARCH_IN_BROWSE_LANGUAGES_FLAG));
        assertFalse(GboardEmojiKitchenBrowsePolicy.isTargetFlagName(null));
        assertFalse(GboardEmojiKitchenBrowsePolicy.isTargetFlagName(""));
        assertFalse(GboardEmojiKitchenBrowsePolicy.isTargetFlagName(
                "enable_emoji_kitchen_browse_entry_point_v2"));

        assertArrayEquals(
                new byte[] { 0x00, (byte) 0xAB, (byte) 0xFF },
                GboardEmojiKitchenBrowsePolicy.decodeHex("00aBfF"));
        assertThrows(IllegalArgumentException.class,
                () -> GboardEmojiKitchenBrowsePolicy.decodeHex(null));
        assertThrows(IllegalArgumentException.class,
                () -> GboardEmojiKitchenBrowsePolicy.decodeHex("abc"));
        assertThrows(IllegalArgumentException.class,
                () -> GboardEmojiKitchenBrowsePolicy.decodeHex("zz"));
    }

    @Test
    public void forcesBrowseUiFlagsAndPreservesFailureBoundaries() {
        assertEquals(Boolean.TRUE, GboardEmojiKitchenBrowsePolicy.applyFlagValue(
                GboardEmojiKitchenBrowsePolicy.TRANSITION_FLAG, Boolean.FALSE));
        assertEquals(Boolean.TRUE, GboardEmojiKitchenBrowsePolicy.applyFlagValue(
                GboardEmojiKitchenBrowsePolicy.TRANSITION_FLAG, Boolean.TRUE));
        assertEquals(Boolean.TRUE, GboardEmojiKitchenBrowsePolicy.applyFlagValue(
                GboardEmojiKitchenBrowsePolicy.MIX_ANIMATION_FLAG, Boolean.FALSE));
        assertEquals(Boolean.TRUE, GboardEmojiKitchenBrowsePolicy.applyFlagValue(
                GboardEmojiKitchenBrowsePolicy.MIX_ANIMATION_FLAG, Boolean.TRUE));
        assertEquals("*", GboardEmojiKitchenBrowsePolicy.applyFlagValue(
                GboardEmojiKitchenBrowsePolicy.SHARE_CONFIRMATION_FLAG, "-"));
        assertEquals("*", GboardEmojiKitchenBrowsePolicy.applyFlagValue(
                GboardEmojiKitchenBrowsePolicy.SHARE_CONFIRMATION_FLAG, "*"));
        assertEquals("*", GboardEmojiKitchenBrowsePolicy.applyFlagValue(
                GboardEmojiKitchenBrowsePolicy.SEARCH_IN_BROWSE_LANGUAGES_FLAG, "en"));
        assertEquals("*", GboardEmojiKitchenBrowsePolicy.applyFlagValue(
                GboardEmojiKitchenBrowsePolicy.SEARCH_IN_BROWSE_LANGUAGES_FLAG, "*"));

        // Failure boundary: null/wrong-type/unrelated values never throw and return original value.
        assertNull(GboardEmojiKitchenBrowsePolicy.applyFlagValue(
                GboardEmojiKitchenBrowsePolicy.DATA_FILE_GROUP_FLAG, null));
        assertNull(GboardEmojiKitchenBrowsePolicy.applyFlagValue(
                GboardEmojiKitchenBrowsePolicy.TRANSITION_FLAG, null));
        assertNull(GboardEmojiKitchenBrowsePolicy.applyFlagValue(
                GboardEmojiKitchenBrowsePolicy.MIX_ANIMATION_FLAG, null));
        assertNull(GboardEmojiKitchenBrowsePolicy.applyFlagValue(
                GboardEmojiKitchenBrowsePolicy.SHARE_CONFIRMATION_FLAG, null));
        assertNull(GboardEmojiKitchenBrowsePolicy.applyFlagValue(
                GboardEmojiKitchenBrowsePolicy.SEARCH_IN_BROWSE_LANGUAGES_FLAG, null));
        assertEquals("wrong-type", GboardEmojiKitchenBrowsePolicy.applyFlagValue(
                GboardEmojiKitchenBrowsePolicy.DATA_FILE_GROUP_FLAG, "wrong-type"));
        assertEquals("not-bool", GboardEmojiKitchenBrowsePolicy.applyFlagValue(
                GboardEmojiKitchenBrowsePolicy.TRANSITION_FLAG, "not-bool"));
        assertEquals("not-bool", GboardEmojiKitchenBrowsePolicy.applyFlagValue(
                GboardEmojiKitchenBrowsePolicy.MIX_ANIMATION_FLAG, "not-bool"));
        assertEquals(Boolean.FALSE, GboardEmojiKitchenBrowsePolicy.applyFlagValue(
                GboardEmojiKitchenBrowsePolicy.SHARE_CONFIRMATION_FLAG, Boolean.FALSE));
        assertEquals(Boolean.FALSE, GboardEmojiKitchenBrowsePolicy.applyFlagValue(
                GboardEmojiKitchenBrowsePolicy.SEARCH_IN_BROWSE_LANGUAGES_FLAG, Boolean.FALSE));
        assertEquals(Boolean.FALSE, GboardEmojiKitchenBrowsePolicy.applyFlagValue(
                null, Boolean.FALSE));
        assertEquals(Boolean.FALSE, GboardEmojiKitchenBrowsePolicy.applyFlagValue(
                "unrelated_flag", Boolean.FALSE));
    }

    private static String sha256Hex(byte[] bytes) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
        StringBuilder sb = new StringBuilder(digest.length * 2);
        for (byte b : digest) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }
}
