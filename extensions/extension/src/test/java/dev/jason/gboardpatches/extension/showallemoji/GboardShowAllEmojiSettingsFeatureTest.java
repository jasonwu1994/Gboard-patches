package dev.jason.gboardpatches.extension.showallemoji;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.view.ViewGroup;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.ConscryptMode;

import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, manifest = Config.NONE)
@ConscryptMode(ConscryptMode.Mode.OFF)
public class GboardShowAllEmojiSettingsFeatureTest {
    @Test
    public void switchIsOffByDefaultAndAsksForARestart() {
        Context context = RuntimeEnvironment.getApplication();
        GboardPatchesSettingsContract.FeatureHost host =
                new GboardPatchesSettingsContract.FeatureHost() {
                    @Override
                    public Context getContext() {
                        return context;
                    }

                    @Override
                    public void submit(GboardPatchesSettingsContract.Intent intent) {
                    }
                };

        GboardPatchesSettingsContract.Screen screen =
                new GboardShowAllEmojiSettingsFeature(context).buildScreen(host);

        GboardPatchesSettingsContract.ToggleRow toggle =
                (GboardPatchesSettingsContract.ToggleRow) screen.getRows().get(0);
        assertFalse(toggle.isChecked());
        assertEquals(GboardShowAllEmojiSettings.ENABLED, toggle.getRestartKey());

        GboardPatchesSettingsContract.CustomViewRow missing =
                (GboardPatchesSettingsContract.CustomViewRow) screen.getRows().get(1);
        ViewGroup card = (ViewGroup) missing.getViewFactory().create(host);
        assertTrue(card.getChildAt(0) instanceof TextView);
    }
}
