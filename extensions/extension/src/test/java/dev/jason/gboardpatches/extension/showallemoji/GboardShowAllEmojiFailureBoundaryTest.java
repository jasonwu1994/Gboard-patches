package dev.jason.gboardpatches.extension.showallemoji;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Looper;
import android.view.ViewGroup;
import android.widget.TextView;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.ConscryptMode;

import java.lang.reflect.Proxy;
import java.util.List;

import dev.jason.gboardpatches.extension.R;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettings;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract;
import dev.jason.gboardpatches.extension.settings.GboardSettingsText;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, manifest = Config.NONE)
@ConscryptMode(ConscryptMode.Mode.OFF)
public final class GboardShowAllEmojiFailureBoundaryTest {
    private static final String NEW_EMOJI = "\uD83E\uDEEB";

    private Context context;

    @Before
    public void setUp() {
        context = RuntimeEnvironment.getApplication();
        GboardShowAllEmojiRuntime.resetForTest();
    }

    @After
    public void tearDown() {
        GboardPatchesSettings.setStorage(null);
        GboardShowAllEmojiRuntime.resetForTest();
    }

    @Test
    public void checkKeepsTheFontResultWhenSettingsFail() {
        GboardPatchesSettings.setStorage(ignored -> throwingPreferences());
        assertFalse(GboardShowAllEmojiRuntime.onRenderableChecked(NEW_EMOJI, false));
        GboardShowAllEmojiRuntime.resetForTest();
        assertTrue(GboardShowAllEmojiRuntime.onRenderableChecked(NEW_EMOJI, true));
        assertFalse(GboardShowAllEmojiRuntime.onRenderableChecked(null, false));
    }

    @Test
    public void pageOpensWithALockedSwitchWhenSettingsFail() {
        GboardPatchesSettings.setStorage(ignored -> throwingPreferences());
        assertLockedSwitch(host());
        GboardPatchesSettings.setStorage(ignored -> {
            throw new NoClassDefFoundError("storage");
        });
        assertLockedSwitch(host());
        assertLockedSwitch(null);
    }

    @Test
    public void unreadableListsLeaveAMessageOnTheCard() throws InterruptedException {
        ViewGroup card = (ViewGroup) GboardMissingEmojiView.create(context, () -> {
            throw new NoClassDefFoundError("lists");
        });
        String expected = GboardSettingsText.get(
                context, R.string.gboard_patches_show_all_emoji_unavailable);
        for (int attempt = 0; attempt < 100 && !expected.equals(message(card)); attempt++) {
            Thread.sleep(20L);
            Shadows.shadowOf(Looper.getMainLooper()).idle();
        }
        assertEquals(expected, message(card));
    }

    @Test
    public void cardCallbacksContainFailures() {
        GboardMissingEmojiView.safely(() -> {
            throw new OutOfMemoryError("picture");
        });
        GboardMissingEmojiView.safely(null);
    }

    private void assertLockedSwitch(GboardPatchesSettingsContract.FeatureHost host) {
        List<GboardPatchesSettingsContract.Row> rows =
                new GboardShowAllEmojiSettingsFeature(context).buildScreen(host).getRows();
        GboardPatchesSettingsContract.ToggleRow toggle =
                (GboardPatchesSettingsContract.ToggleRow) rows.get(0);
        assertFalse(toggle.isEnabled());
        assertFalse(toggle.isChecked());
    }

    private GboardPatchesSettingsContract.FeatureHost host() {
        return new GboardPatchesSettingsContract.FeatureHost() {
            @Override
            public Context getContext() {
                return context;
            }

            @Override
            public void submit(GboardPatchesSettingsContract.Intent intent) {
            }
        };
    }

    private static String message(ViewGroup card) {
        return ((TextView) card.getChildAt(0)).getText().toString();
    }

    private static SharedPreferences throwingPreferences() {
        return (SharedPreferences) Proxy.newProxyInstance(
                SharedPreferences.class.getClassLoader(),
                new Class<?>[] {SharedPreferences.class},
                (proxy, method, args) -> {
                    throw new IllegalStateException("storage failed");
                });
    }
}
