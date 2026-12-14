package dev.jason.gboardpatches.extension.edgetoedgekeyboard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public final class GboardEdgeToEdgeKeyboardPolicyTest {
    @Test
    public void autoFlagTurnsOnAndKeepsOtherTypes() {
        assertEquals(Boolean.TRUE, GboardEdgeToEdgeKeyboardPolicy.applyFlagValue(
                GboardEdgeToEdgeKeyboardPolicy.AUTO_EDGE_TO_EDGE_FLAG, Boolean.FALSE));
        assertSame(Boolean.TRUE, GboardEdgeToEdgeKeyboardPolicy.applyFlagValue(
                GboardEdgeToEdgeKeyboardPolicy.AUTO_EDGE_TO_EDGE_FLAG, Boolean.TRUE));
        assertNull(GboardEdgeToEdgeKeyboardPolicy.applyFlagValue(
                GboardEdgeToEdgeKeyboardPolicy.AUTO_EDGE_TO_EDGE_FLAG, null));
        assertEquals("false", GboardEdgeToEdgeKeyboardPolicy.applyFlagValue(
                GboardEdgeToEdgeKeyboardPolicy.AUTO_EDGE_TO_EDGE_FLAG, "false"));
    }

    @Test
    public void appListReplacesOnlyTheBakedDefault() {
        assertEquals("-com.android.chrome", GboardEdgeToEdgeKeyboardPolicy.applyFlagValue(
                GboardEdgeToEdgeKeyboardPolicy.APP_LIST_FLAG, "*"));
        assertEquals("-com.android.chrome,-com.example",
                GboardEdgeToEdgeKeyboardPolicy.applyFlagValue(
                        GboardEdgeToEdgeKeyboardPolicy.APP_LIST_FLAG,
                        "-com.android.chrome,-com.example"));
        assertEquals("", GboardEdgeToEdgeKeyboardPolicy.applyFlagValue(
                GboardEdgeToEdgeKeyboardPolicy.APP_LIST_FLAG, ""));
        assertEquals(Boolean.FALSE, GboardEdgeToEdgeKeyboardPolicy.applyFlagValue(
                GboardEdgeToEdgeKeyboardPolicy.APP_LIST_FLAG, Boolean.FALSE));
    }

    @Test
    public void otherFlagsAndMissingNamesAreUntouched() {
        assertEquals(Boolean.FALSE, GboardEdgeToEdgeKeyboardPolicy.applyFlagValue(
                "config_ignore_display_cutout_area", Boolean.FALSE));
        assertEquals(Boolean.FALSE, GboardEdgeToEdgeKeyboardPolicy.applyFlagValue(
                "enable_display_cutout_customization", Boolean.FALSE));
        assertEquals(Boolean.FALSE, GboardEdgeToEdgeKeyboardPolicy.applyFlagValue(
                null, Boolean.FALSE));
        assertFalse(GboardEdgeToEdgeKeyboardPolicy.isTargetFlagName(null));
        assertFalse(GboardEdgeToEdgeKeyboardPolicy.isTargetFlagName(
                "config_ignore_display_cutout_area"));
        assertTrue(GboardEdgeToEdgeKeyboardPolicy.isTargetFlagName(
                GboardEdgeToEdgeKeyboardPolicy.AUTO_EDGE_TO_EDGE_FLAG));
        assertTrue(GboardEdgeToEdgeKeyboardPolicy.isTargetFlagName(
                GboardEdgeToEdgeKeyboardPolicy.APP_LIST_FLAG));
    }
}
