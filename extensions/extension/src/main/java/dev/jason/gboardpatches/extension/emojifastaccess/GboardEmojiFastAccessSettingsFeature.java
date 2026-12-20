package dev.jason.gboardpatches.extension.emojifastaccess;

import android.content.Context;
import android.util.Log;
import java.util.Collections;

import dev.jason.gboardpatches.extension.R;
import dev.jason.gboardpatches.extension.settings.GboardPatchesFeatureAvailability;
import dev.jason.gboardpatches.extension.settings.GboardPatchesIcons;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract;
import dev.jason.gboardpatches.extension.settings.GboardSettingsText;

public final class GboardEmojiFastAccessSettingsFeature
        implements GboardPatchesSettingsContract.Feature {
    private final String title;
    private final String summary;
    private final String entrySummary;
    private final String toggleSummary;
    private final String badge;
    private final String section;
    private final String errorTitle;
    private final String errorSummary;

    public GboardEmojiFastAccessSettingsFeature(Context context) {
        title = text(context, R.string.gboard_patches_emoji_fast_access_title);
        summary = text(context, R.string.gboard_patches_emoji_fast_access_summary);
        entrySummary = text(context, R.string.gboard_patches_emoji_fast_access_entry_summary);
        toggleSummary = text(context, R.string.gboard_patches_emoji_fast_access_toggle_summary);
        badge = text(context, R.string.gboard_patches_header_badge);
        section = text(context, R.string.gboard_patches_flag_patch_section_feature);
        errorTitle = text(context, R.string.gboard_patches_flag_patch_error_title);
        errorSummary = text(context, R.string.gboard_patches_flag_patch_error_summary);
    }

    @Override public String getEntryTitle() { return title; }
    @Override public String getEntrySummary() { return entrySummary; }
    @Override public int getEntryIcon() { return GboardPatchesIcons.BOLT; }
    @Override public String getEntryTone() { return "amber"; }

    @Override public boolean isAvailable(Context context) {
        return GboardPatchesFeatureAvailability.hasFeature(context,
                GboardPatchesFeatureAvailability.FEATURE_EMOJI_FAST_ACCESS_ALL_APPS);
    }

    @Override public GboardPatchesSettingsContract.Screen buildScreen(
            GboardPatchesSettingsContract.FeatureHost host) {
        try {
            Context context = host == null ? null : host.getContext();
            if (context == null) return unavailableScreen();
            Boolean setting = GboardEmojiFastAccessSettings.read(context);
            return new GboardPatchesSettingsContract.Screen(title, badge, title, summary,
                    Collections.emptyList(),
                    Collections.singletonList(new GboardPatchesSettingsContract.Section(section,
                            Collections.singletonList(new GboardPatchesSettingsContract.ToggleRow(
                                    title, toggleSummary, setting != null,
                                    Boolean.TRUE.equals(setting),
                                    value -> {
                                        if (!GboardEmojiFastAccessSettings.write(context, value)) {
                                            GboardPatchesSettingsContract.refresh(host);
                                        }
                                    }).setRestartRequired(
                                            GboardEmojiFastAccessSettings.PREF_KEY_ENABLED)))),
                    GboardPatchesSettingsContract.RefreshPolicy.none(),
                    GboardPatchesSettingsContract.PanelStyle.FLAT);
        } catch (Throwable unavailable) {
            try { Log.w("GboardPatches", "Failed to render emoji fast access settings", unavailable); }
            catch (Throwable ignored) { /* The unavailable screen remains the fallback. */ }
            return unavailableScreen();
        }
    }

    private GboardPatchesSettingsContract.Screen unavailableScreen() {
        return new GboardPatchesSettingsContract.Screen(title, badge, title, summary,
                Collections.singletonList(new GboardPatchesSettingsContract.StatusBlock(
                        errorTitle, errorSummary, GboardPatchesSettingsContract.StatusTone.WARNING)),
                Collections.emptyList());
    }

    private static String text(Context context, int id) {
        return GboardSettingsText.get(context, id);
    }
}
