package dev.jason.gboardpatches.extension.toprowswipe;

import android.content.Context;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract;
import dev.jason.gboardpatches.extension.settings.GboardPatchesFeatureAvailability;

public class GboardTopRowSwipeSettingsFeature
        implements GboardPatchesSettingsContract.Feature {
    private final GboardTopRowSwipeStrings entryStrings;
    private final GboardTopRowSwipeActionsFeature actionsFeature;
    private final GboardTopRowHostApiDocsFeature hostApiDocsFeature;
    private final GboardTopRowExamplesFeature examplesFeature;

    public GboardTopRowSwipeSettingsFeature() {
        this(null);
    }

    public GboardTopRowSwipeSettingsFeature(Context context) {
        entryStrings = GboardTopRowSwipeStrings.from(context);
        actionsFeature = new GboardTopRowSwipeActionsFeature(context);
        hostApiDocsFeature = new GboardTopRowHostApiDocsFeature(context);
        examplesFeature = new GboardTopRowExamplesFeature(context);
    }

    @Override
    public String getEntryTitle() {
        return entryStrings.entryTitle;
    }

    @Override
    public String getEntrySummary() {
        return entryStrings.entrySummary;
    }

    @Override
    public boolean isAvailable(Context context) {
        return GboardPatchesFeatureAvailability.hasFeature(
                context,
                GboardPatchesFeatureAvailability.FEATURE_TOP_ROW_SWIPE);
    }

    @Override
    public List<GboardPatchesSettingsContract.Feature> getNavigationChildren() {
        return Collections.unmodifiableList(
                Arrays.asList(actionsFeature, hostApiDocsFeature, examplesFeature));
    }

    @Override
    public GboardPatchesSettingsContract.Screen buildScreen(
            GboardPatchesSettingsContract.FeatureHost host) {
        return GboardTopRowSwipeScreenBuilder.buildScreen(
                host, actionsFeature, hostApiDocsFeature, examplesFeature);
    }

    public static String slotSummary(GboardTopRowSwipeSettings.SlotText slot) {
        return GboardTopRowSwipeSlotRows.slotSummary(slot);
    }

    static String globalJavaScriptSummary(String globalJavaScript) {
        return GboardTopRowSwipeSlotActions.globalJavaScriptSummary(globalJavaScript);
    }
}
