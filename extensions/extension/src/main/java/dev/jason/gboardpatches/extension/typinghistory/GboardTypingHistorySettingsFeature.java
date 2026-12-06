package dev.jason.gboardpatches.extension.typinghistory;

import android.content.Context;
import android.content.Intent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import dev.jason.gboardpatches.extension.settings.GboardPatchesFeatureAvailability;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract;

/**
 * Wiring for the Typing History screen inside the existing
 * GboardPatchesSettingsActivity — the same SettingsFeature pattern as
 * GboardManualIncognitoSettingsFeature (a Feature object whose buildScreen()
 * returns Rows; the Activity itself is NOT edited).
 *
 * <p>Registered in {@code GboardKeyboardToolsSettingsGroupFeature}, next to
 * {@code GboardManualIncognitoSettingsFeature} — the top-level
 * {@code GboardPatchesSettingsFeatureRegistry} only lists the groups, so it
 * needs no change. Navigation path (EXTRA_NAVIGATION_PATH) for deep-linking /
 * restart is the fully-qualified class name of this feature, exactly like
 * the other features.
 */
public final class GboardTypingHistorySettingsFeature
        implements GboardPatchesSettingsContract.Feature {

    /** Context constructor, like GboardManualIncognitoSettingsFeature (the group passes it). */
    public GboardTypingHistorySettingsFeature(Context context) {
    }

    /** Kept for callers that construct the feature without a Context. */
    public GboardTypingHistorySettingsFeature() {
    }

    @Override
    public String getEntryTitle() {
        return "Typing History";
    }

    @Override
    public String getEntrySummary() {
        return "Ja likhcho, seta mone rakho — PIN diye lock kora list e.";
    }

    @Override
    public boolean isAvailable(Context context) {
        return GboardPatchesFeatureAvailability.hasFeature(
                context, GboardPatchesFeatureAvailability.FEATURE_TYPING_HISTORY);
    }

    @Override
    public GboardPatchesSettingsContract.Screen buildScreen(
            GboardPatchesSettingsContract.FeatureHost host) {
        Context context = host == null ? null : host.getContext();
        if (context == null) return errorScreen();
        List<GboardPatchesSettingsContract.Row> rows = new ArrayList<>();

        rows.add(new GboardPatchesSettingsContract.ToggleRow(
                "Typing History",
                "ON korle sob input box er lekha save hobe.",
                true,
                TypingHistoryPreferences.isMasterEnabled(context),
                value -> {
                    TypingHistoryPreferences.setMasterEnabled(context, value);
                    GboardPatchesSettingsContract.refresh(host);
                })
                .setMasterToggle(true));

        rows.add(new GboardPatchesSettingsContract.ToggleRow(
                "Password save koro",
                "Alada switch. OFF thakle password kokhono save hobe na.",
                TypingHistoryPreferences.isMasterEnabled(context),
                TypingHistoryPreferences.isSavePasswordsEnabled(context),
                value -> TypingHistoryPreferences.setSavePasswordsEnabled(context, value)));

        rows.add(new GboardPatchesSettingsContract.ToggleRow(
                "Website tracking",
                "ON korle site er naam o mone thakbe. Accessibility permission lagbe.",
                TypingHistoryPreferences.isMasterEnabled(context),
                TypingHistoryPreferences.isWebsiteTrackingEnabled(context),
                value -> {
                    TypingHistoryPreferences.setWebsiteTrackingEnabled(context, value);
                    GboardPatchesSettingsContract.refresh(host);
                }));

        // "Open list" row: a NavigationRow, not a toggle — tapping it opens
        // the PIN-protected Activity. (The skeleton used a ToggleRow here; the
        // contract's NavigationRow is the right row type for an open action.)
        rows.add(new GboardPatchesSettingsContract.NavigationRow(
                "Amar Lekha khulo",
                "PIN diye list khulbe.",
                true,
                () -> {
                    Intent intent = new Intent(context, GboardTypingHistoryActivity.class);
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    context.startActivity(intent);
                }));

        return new GboardPatchesSettingsContract.Screen(
                getEntryTitle(),
                "",
                getEntryTitle(),
                "",
                Collections.emptyList(),
                Collections.singletonList(new GboardPatchesSettingsContract.Section(
                        "Typing History", rows)),
                GboardPatchesSettingsContract.RefreshPolicy.none(),
                GboardPatchesSettingsContract.PanelStyle.FLAT);
    }

    private GboardPatchesSettingsContract.Screen errorScreen() {
        return new GboardPatchesSettingsContract.Screen(
                getEntryTitle(), "", getEntryTitle(), "",
                Collections.singletonList(new GboardPatchesSettingsContract.StatusBlock(
                        "Kichu ekta vul hoyeche",
                        "Typing History khola jacche na.",
                        GboardPatchesSettingsContract.StatusTone.WARNING)),
                Collections.emptyList());
    }
}
