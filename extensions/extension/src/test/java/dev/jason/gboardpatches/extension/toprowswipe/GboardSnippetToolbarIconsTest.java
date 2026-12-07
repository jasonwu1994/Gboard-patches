package dev.jason.gboardpatches.extension.toprowswipe;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.res.Resources;
import android.graphics.Color;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public final class GboardSnippetToolbarIconsTest {

    @Test
    public void actionTokenRoundTripsActionId() {
        String token = GboardSnippetToolbarIcons.actionTokenForId("slot_01");
        assertEquals("custom_action_slot_01", token);
        assertTrue(GboardSnippetToolbarIcons.isActionToken(token));
        assertEquals("slot_01", GboardSnippetToolbarIcons.actionIdFromToken(token));
        assertFalse(GboardSnippetToolbarIcons.isActionToken("custom_top_row_panel"));
        assertNull(GboardSnippetToolbarIcons.actionIdFromToken("custom_top_row_panel"));
    }

    @Test
    public void derivesMultiScriptBadgesAndStripsColorEmoji() {
        assertEquals("Pr", GboardSnippetToolbarIcons.deriveBadgeText("", "Proofread"));
        assertEquals("GZ", GboardSnippetToolbarIcons.deriveBadgeText("", "Gen Z"));
        assertEquals("譯", GboardSnippetToolbarIcons.deriveBadgeText("", "譯"));
        assertEquals("漢化", GboardSnippetToolbarIcons.deriveBadgeText("", "✨ 漢化"));
        assertEquals("", GboardSnippetToolbarIcons.deriveBadgeText("", "🎉🔥"));
    }

    @Test
    public void customBadgeSupportsMultilineAndEscapedNewline() {
        assertEquals("翻譯\n英文",
                GboardSnippetToolbarIcons.sanitizeCustomBadgeLabel("翻譯\\n英文"));
        assertEquals("Line1\nLine2",
                GboardSnippetToolbarIcons.sanitizeCustomBadgeLabel("Line1\nLine2"));
        assertEquals("翻譯\n成英文",
                GboardSnippetToolbarIcons.deriveBadgeText("翻譯\\n成英文", "Translate"));
    }

    @Test
    public void presetSanitizationRecognizesAutoTextAndVectorPresets() {
        assertEquals(GboardSnippetToolbarIcons.ICON_AUTO,
                GboardSnippetToolbarIcons.sanitizeIconPreset(null));
        assertEquals(GboardSnippetToolbarIcons.ICON_AUTO,
                GboardSnippetToolbarIcons.sanitizeIconPreset("unknown"));
        assertEquals(GboardSnippetToolbarIcons.ICON_TEXT,
                GboardSnippetToolbarIcons.sanitizeIconPreset("TEXT"));
        assertEquals(GboardSnippetToolbarIcons.ICON_TRANSLATE,
                GboardSnippetToolbarIcons.sanitizeIconPreset("translate"));
        assertTrue(GboardSnippetToolbarIcons.isTextBadgePreset(GboardSnippetToolbarIcons.ICON_AUTO));
        assertTrue(GboardSnippetToolbarIcons.isTextBadgePreset(GboardSnippetToolbarIcons.ICON_TEXT));
        assertFalse(GboardSnippetToolbarIcons.isTextBadgePreset(GboardSnippetToolbarIcons.ICON_SPARKLE));
        assertNotNull(GboardSnippetToolbarIcons.allPresetIds());
        assertTrue(GboardSnippetToolbarIcons.allPresetIds().size() >= 17);
    }

    @Test
    public void preservesIndicZwjAndDegradesSafelyOnExtremeInputsAndThrowingContext() {
        String sinhalaConjunct = "\u0D9A\u0DCA\u200D\u0DC2";
        assertEquals(sinhalaConjunct,
                GboardSnippetToolbarIcons.sanitizeCustomBadgeLabel(sinhalaConjunct));
        assertEquals("30\u00B0C", GboardSnippetToolbarIcons.sanitizeCustomBadgeLabel("30\u00B0C"));
        assertFalse(GboardSnippetToolbarIcons.isActionToken("custom_action_   "));
        assertNull(GboardSnippetToolbarIcons.actionIdFromToken("custom_action_   "));

        Context throwingContext = new ContextWrapper(null) {
            @Override
            public Resources getResources() {
                throw new IllegalStateException("resources unavailable");
            }
        };
        assertNull(GboardSnippetToolbarIcons.createIcon(
                throwingContext, GboardSnippetToolbarIcons.ICON_AUTO, "", "AI", true));
        assertNull(GboardSnippetToolbarIcons.createPreviewDrawable(
                throwingContext, GboardSnippetToolbarIcons.ICON_AUTO, "", "AI", true, Color.WHITE));
        assertNull(GboardSnippetToolbarIcons.renderBitmap(
                GboardSnippetToolbarIcons.ICON_AUTO, "", "AI", true, 0, 1f, 160, Color.WHITE));
        assertNotNull(GboardSnippetToolbarIcons.renderBitmap(
                GboardSnippetToolbarIcons.ICON_AUTO, "", "AI", true, 4, Float.NaN, 0, Color.WHITE));
        assertNotNull(GboardSnippetToolbarIcons.renderBitmap(
                GboardSnippetToolbarIcons.ICON_AUTO, "", "AI", true,
                10_000, Float.POSITIVE_INFINITY, 0, Color.WHITE));

        GboardTopRowSwipeSettings.SlotText pinned = new GboardTopRowSwipeSettings.SlotText(
                "slot_01", "default", "Proofread", "Proofread",
                true, "return input;", 1500, true,
                true, GboardSnippetToolbarIcons.ICON_CHECK, "PR");
        List<GboardTopRowSwipeSettings.SlotText> updated =
                GboardTopRowSwipeSlotActions.applyExampleToAction(
                        List.of(pinned), "slot_01", "Format", "return input.trim();");
        assertTrue(updated.get(0).showInToolbar);
        assertEquals(GboardSnippetToolbarIcons.ICON_CHECK, updated.get(0).toolbarIcon);
        assertEquals("PR", updated.get(0).toolbarLabel);

        String generated = GboardTopRowSwipeSettingsPreviewData.nextActionId(List.of());
        assertNotEquals("slot_01", generated);
        assertTrue(generated.startsWith("act_"));
    }
}
