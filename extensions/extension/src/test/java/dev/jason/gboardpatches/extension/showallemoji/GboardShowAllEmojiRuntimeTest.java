package dev.jason.gboardpatches.extension.showallemoji;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.ConscryptMode;

import java.io.File;
import java.io.IOException;

import dev.jason.gboardpatches.extension.flagsettings.GboardFlagRuntimeContext;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettings;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, manifest = Config.NONE)
@ConscryptMode(ConscryptMode.Mode.OFF)
public class GboardShowAllEmojiRuntimeTest {
    private static final String NEW_EMOJI = "\uD83E\uDEEB";

    private Context context;
    private File storedList;
    private File otherCache;

    @Before
    public void setUp() throws IOException {
        context = GboardFlagRuntimeContext.resolveContext();
        GboardPatchesSettings.setStorage(null);
        GboardPatchesSettings.preferences(context).edit().clear().commit();
        GboardEmojiListCache.applyMode(context, false);
        GboardShowAllEmojiRuntime.resetForTest();
        File cache = new File(
                context.createDeviceProtectedStorageContext().getCacheDir(), "auto_clean");
        storedList = new File(cache, "BundledEmojiListLoader-app1-os1/emoji.v2.1.1.0.1");
        otherCache = new File(cache, "OtherLoader-app1/data");
        for (File file : new File[] {storedList, otherCache}) {
            file.getParentFile().mkdirs();
            file.createNewFile();
        }
    }

    @After
    public void tearDown() {
        GboardPatchesSettings.setStorage(null);
        GboardPatchesSettings.preferences(context).edit().clear().commit();
        GboardEmojiListCache.applyMode(context, false);
        GboardShowAllEmojiRuntime.resetForTest();
    }

    @Test
    public void disabledKeepsFontResultAndStoredLists() {
        assertFalse(GboardShowAllEmojiRuntime.onRenderableChecked(NEW_EMOJI, false));
        assertTrue(GboardShowAllEmojiRuntime.onRenderableChecked(NEW_EMOJI, true));
        assertTrue(storedList.isFile());
    }

    @Test
    public void enabledShowsEmojiOnlyAndDropsStoredListsOnTheFirstCheck() {
        setEnabled(true);

        // The first check Gboard makes is for an emoji the font can draw.
        assertTrue(GboardShowAllEmojiRuntime.onRenderableChecked("\uD83E\uDD71", true));
        assertFalse(storedList.exists());
        assertTrue(otherCache.isFile());

        assertTrue(GboardShowAllEmojiRuntime.onRenderableChecked(NEW_EMOJI, false));
        assertFalse(GboardShowAllEmojiRuntime.onRenderableChecked("\u2423", false));
    }

    @Test
    public void listsAreDroppedOnlyWhenTheModeChanges() throws IOException {
        setEnabled(true);
        GboardShowAllEmojiRuntime.onRenderableChecked(NEW_EMOJI, false);
        storedList.createNewFile();

        restartProcess();
        GboardShowAllEmojiRuntime.onRenderableChecked(NEW_EMOJI, false);
        assertTrue(storedList.isFile());

        setEnabled(false);
        assertTrue(GboardShowAllEmojiRuntime.onRenderableChecked(NEW_EMOJI, false));
        restartProcess();
        assertFalse(GboardShowAllEmojiRuntime.onRenderableChecked(NEW_EMOJI, false));
        assertFalse(storedList.exists());
    }

    @Test
    public void lockedSettingsKeepTheModeTheListsWereBuiltWith() {
        setEnabled(true);
        GboardShowAllEmojiRuntime.onRenderableChecked(NEW_EMOJI, false);
        restartProcess();
        GboardPatchesSettings.setStorage(ignored -> null);

        assertTrue(GboardShowAllEmojiRuntime.onRenderableChecked(NEW_EMOJI, false));
        assertTrue(GboardEmojiListCache.isMarkedShowAll(context));
    }

    @Test
    public void switchStoredAsTextIsUnderstood() {
        GboardPatchesSettings.preferences(context).edit()
                .putString(GboardShowAllEmojiSettings.ENABLED, "true").commit();
        assertTrue(GboardShowAllEmojiRuntime.onRenderableChecked(NEW_EMOJI, false));

        GboardPatchesSettings.preferences(context).edit()
                .putString(GboardShowAllEmojiSettings.ENABLED, "false").commit();
        restartProcess();
        assertFalse(GboardShowAllEmojiRuntime.onRenderableChecked(NEW_EMOJI, false));
    }

    @Test
    public void imageNamesFollowTheHostNaming() {
        assertEquals("1faeb", GboardEmojiImageLoader.imageName(NEW_EMOJI));
        assertEquals("0023_fe0f_20e3", GboardEmojiImageLoader.imageName("#\uFE0F\u20E3"));
        assertEquals("U+0023 20E3", GboardMissingEmojiView.codePointLabel("#\uFE0F\u20E3"));
    }

    private void setEnabled(boolean enabled) {
        GboardPatchesSettings.preferences(context).edit()
                .putBoolean(GboardShowAllEmojiSettings.ENABLED, enabled).commit();
    }

    private static void restartProcess() {
        GboardShowAllEmojiRuntime.resetForTest();
    }
}
