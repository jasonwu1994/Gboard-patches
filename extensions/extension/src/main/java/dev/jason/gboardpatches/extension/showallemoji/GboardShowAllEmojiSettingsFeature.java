package dev.jason.gboardpatches.extension.showallemoji;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;

import java.util.Collections;
import java.util.List;

import dev.jason.gboardpatches.extension.R;
import dev.jason.gboardpatches.extension.settings.GboardPatchesFeatureAvailability;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettings;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract;
import dev.jason.gboardpatches.extension.settings.GboardSettingsText;

public final class GboardShowAllEmojiSettingsFeature
        implements GboardPatchesSettingsContract.Feature {
    private final Context context;

    public GboardShowAllEmojiSettingsFeature(Context context) {
        this.context = context;
    }

    @Override
    public String getEntryTitle() {
        return text(R.string.gboard_patches_show_all_emoji_title);
    }

    @Override
    public String getEntrySummary() {
        return text(R.string.gboard_patches_show_all_emoji_summary);
    }

    @Override
    public boolean isAvailable(Context host) {
        return GboardPatchesFeatureAvailability.hasFeature(
                host, GboardPatchesFeatureAvailability.FEATURE_SHOW_ALL_EMOJI);
    }

    @Override
    public GboardPatchesSettingsContract.Screen buildScreen(
            GboardPatchesSettingsContract.FeatureHost host) {
        SharedPreferences preferences = null;
        boolean showAll = false;
        try {
            preferences = GboardPatchesSettings.preferencesOrNull(host.getContext());
            showAll = GboardShowAllEmojiSettings.enabled(preferences);
        } catch (Throwable unavailable) {
            // The page still opens; its switch stays off and cannot be changed.
            preferences = null;
        }
        SharedPreferences target = preferences;
        GboardPatchesSettingsContract.Row toggle = new GboardPatchesSettingsContract.ToggleRow(
                getEntryTitle(), "", target != null, showAll, enabled -> save(target, enabled))
                .setMasterToggle(true)
                .setRestartRequired(GboardShowAllEmojiSettings.ENABLED);
        GboardPatchesSettingsContract.Row missing =
                new GboardPatchesSettingsContract.CustomViewRow(viewHost -> {
                    Context viewContext = viewHost.getContext();
                    return GboardMissingEmojiView.create(viewContext, () ->
                            GboardBundledEmojiCatalog.load(viewContext.getResources()));
                });
        return new GboardPatchesSettingsContract.Screen(
                getEntryTitle(),
                text(R.string.gboard_patches_header_badge),
                getEntryTitle(),
                text(R.string.gboard_patches_show_all_emoji_help),
                Collections.emptyList(),
                List.of(
                        new GboardPatchesSettingsContract.Section(
                                "", Collections.singletonList(toggle)),
                        new GboardPatchesSettingsContract.Section(
                                text(R.string.gboard_patches_show_all_emoji_missing_title),
                                null,
                                GboardPatchesSettingsContract.SectionStyle.FULL_BLEED,
                                Collections.singletonList(missing))),
                GboardPatchesSettingsContract.RefreshPolicy.none(),
                GboardPatchesSettingsContract.PanelStyle.FLAT);
    }

    /** A failed write is reported by the settings page, which then shows the stored value. */
    @SuppressLint("ApplySharedPref")
    private static void save(SharedPreferences preferences, boolean enabled) {
        if (!preferences.edit().putBoolean(GboardShowAllEmojiSettings.ENABLED, enabled).commit()) {
            throw new IllegalStateException("Unable to save Show All Emoji");
        }
    }

    private String text(int id) {
        return GboardSettingsText.get(context, id);
    }
}
