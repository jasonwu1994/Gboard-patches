package dev.jason.gboardpatches.extension.backuprestore.flagstore;

import android.content.Context;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import dev.jason.gboardpatches.extension.R;
import dev.jason.gboardpatches.extension.backuprestore.GboardInteractiveDiffView;
import dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract;
import dev.jason.gboardpatches.extension.settings.GboardSettingsText;

/** Read-only complete semantic diff shown before a raw replacement is applied. */
final class GboardFlagStoreDiffSettingsFeature
        implements GboardPatchesSettingsContract.Feature {
    static final String CAT_CHANGED = "changed";
    static final String CAT_ADDED = "added";
    static final String CAT_REMOVED = "removed";

    private final Context context;
    private final String fileName;
    private final byte[] replacement;
    private final GboardFlagStoreDiff.Result diff;

    GboardFlagStoreDiffSettingsFeature(Context context, String fileName, byte[] replacement,
            GboardFlagStoreDiff.Result diff) {
        this.context = context;
        this.fileName = fileName;
        this.replacement = replacement.clone();
        this.diff = diff;
    }

    @Override
    public String getEntryTitle() {
        return text(R.string.gboard_patches_backup_restore_preview_title);
    }

    @Override
    public String getEntrySummary() {
        return "";
    }

    @Override
    public GboardPatchesSettingsContract.Screen buildScreen(
            GboardPatchesSettingsContract.FeatureHost host) {
        Context activeContext = host != null && host.getContext() != null
                ? host.getContext() : context;
        String summary = text(R.string.gboard_flag_store_diff_summary,
                diff.getCurrentValueCount(), diff.getReplacementValueCount(),
                diff.count(GboardFlagStoreDiff.Change.CHANGED),
                diff.count(GboardFlagStoreDiff.Change.ADDED),
                diff.count(GboardFlagStoreDiff.Change.REMOVED));

        List<GboardInteractiveDiffView.DiffItem> items = buildDiffItems(activeContext, diff);
        List<GboardInteractiveCardsUi.FilterTab> tabs = buildFilterTabs(activeContext, diff);
        List<GboardPatchesSettingsContract.Section> sections;
        if (items.isEmpty()) {
            sections = Collections.singletonList(new GboardPatchesSettingsContract.Section(
                    text(R.string.gboard_flag_store_diff_no_changes),
                    Collections.singletonList(new GboardPatchesSettingsContract.InfoRow(
                            fileName, text(R.string.gboard_flag_store_diff_identical), true))));
        } else {
            sections = Collections.singletonList(new GboardPatchesSettingsContract.Section(
                    null,
                    null,
                    GboardPatchesSettingsContract.SectionStyle.FULL_BLEED,
                    Collections.singletonList(new GboardPatchesSettingsContract.CustomViewRow(
                            viewHost -> GboardInteractiveDiffView.build(
                                    viewHost != null && viewHost.getContext() != null
                                            ? viewHost.getContext() : activeContext,
                                    items,
                                    tabs,
                                    text(R.string.gboard_flag_store_diff_identical),
                                    text(R.string.gboard_patches_backup_filter_no_match))))));
        }

        GboardPatchesSettingsContract.CommandRow action =
                new GboardPatchesSettingsContract.DangerRow(
                        text(R.string.gboard_flag_store_replacement_apply_title),
                        null,
                        true,
                        () -> applyAndRestart(host),
                        text(R.string.gboard_flag_store_replacement_apply_confirm_title),
                        text(R.string.gboard_flag_store_replacement_apply_confirm_message));
        return new GboardPatchesSettingsContract.Screen(
                getEntryTitle(), "Gboard Patches", getEntryTitle(), null,
                Collections.singletonList(new GboardPatchesSettingsContract.StatusBlock(
                        fileName, summary, GboardPatchesSettingsContract.StatusTone.INFO)),
                sections,
                GboardPatchesSettingsContract.RefreshPolicy.none(),
                GboardPatchesSettingsContract.PanelStyle.FLAT,
                action);
    }

    static List<GboardInteractiveDiffView.DiffItem> buildDiffItems(
            Context ctx, GboardFlagStoreDiff.Result diff) {
        if (diff == null || diff.getDifferences().isEmpty()) {
            return Collections.emptyList();
        }
        String changedBadge = GboardSettingsText.get(ctx, R.string.gboard_patches_backup_restore_preview_changed);
        String addedBadge = GboardSettingsText.get(ctx, R.string.gboard_patches_backup_restore_preview_added);
        String removedBadge = GboardSettingsText.get(ctx, R.string.gboard_patches_backup_restore_preview_removed);
        String currentLabel = GboardSettingsText.get(ctx, R.string.gboard_patches_diff_current_label);
        String replacementLabel = GboardSettingsText.get(ctx, R.string.gboard_patches_diff_replacement_label);

        List<GboardInteractiveDiffView.DiffItem> items = new ArrayList<>();
        for (GboardFlagStoreDiff.Change kind : new GboardFlagStoreDiff.Change[] {
                GboardFlagStoreDiff.Change.CHANGED,
                GboardFlagStoreDiff.Change.ADDED,
                GboardFlagStoreDiff.Change.REMOVED
        }) {
            for (GboardFlagStoreDiff.Difference difference : diff.getDifferences()) {
                if (difference.getChange() != kind) {
                    continue;
                }
                switch (kind) {
                    case CHANGED -> items.add(new GboardInteractiveDiffView.DiffItem(
                            difference.getKey(),
                            CAT_CHANGED,
                            changedBadge,
                            GboardInteractiveDiffView.Tone.CHANGED,
                            currentLabel,
                            difference.getOldValue(),
                            replacementLabel,
                            difference.getNewValue(),
                            null,
                            difference.getKey() + ": " + difference.getOldValue()
                                    + " -> " + difference.getNewValue()));
                    case ADDED -> items.add(new GboardInteractiveDiffView.DiffItem(
                            difference.getKey(),
                            CAT_ADDED,
                            addedBadge,
                            GboardInteractiveDiffView.Tone.ADDED,
                            null,
                            null,
                            replacementLabel,
                            difference.getNewValue(),
                            null,
                            difference.getKey() + " = " + difference.getNewValue()));
                    case REMOVED -> items.add(new GboardInteractiveDiffView.DiffItem(
                            difference.getKey(),
                            CAT_REMOVED,
                            removedBadge,
                            GboardInteractiveDiffView.Tone.REMOVED,
                            currentLabel,
                            difference.getOldValue(),
                            null,
                            null,
                            null,
                            difference.getKey() + " = " + difference.getOldValue()));
                }
            }
        }
        return items;
    }

    private static List<GboardInteractiveCardsUi.FilterTab> buildFilterTabs(
            Context ctx, GboardFlagStoreDiff.Result diff) {
        List<GboardInteractiveCardsUi.FilterTab> tabs = new ArrayList<>();
        int total = diff.getDifferences().size();
        tabs.add(new GboardInteractiveCardsUi.FilterTab(
                GboardInteractiveDiffView.CATEGORY_ALL,
                GboardSettingsText.get(ctx, R.string.gboard_patches_interactive_all)
                        + " (" + total + ")"));
        int changed = diff.count(GboardFlagStoreDiff.Change.CHANGED);
        if (changed > 0) {
            tabs.add(new GboardInteractiveCardsUi.FilterTab(
                    CAT_CHANGED,
                    GboardSettingsText.get(ctx, R.string.gboard_patches_backup_restore_preview_changed)
                            + " (" + changed + ")"));
        }
        int added = diff.count(GboardFlagStoreDiff.Change.ADDED);
        if (added > 0) {
            tabs.add(new GboardInteractiveCardsUi.FilterTab(
                    CAT_ADDED,
                    GboardSettingsText.get(ctx, R.string.gboard_patches_backup_restore_preview_added)
                            + " (" + added + ")"));
        }
        int removed = diff.count(GboardFlagStoreDiff.Change.REMOVED);
        if (removed > 0) {
            tabs.add(new GboardInteractiveCardsUi.FilterTab(
                    CAT_REMOVED,
                    GboardSettingsText.get(ctx, R.string.gboard_patches_backup_restore_preview_removed)
                            + " (" + removed + ")"));
        }
        return tabs;
    }

    private void applyAndRestart(GboardPatchesSettingsContract.FeatureHost host) {
        try {
            GboardFlagStoreManager.stage(host.getContext(), fileName, replacement);
            GboardPatchesSettingsContract.requestTargetRestart(host);
        } catch (Throwable failure) {
            String message = failure.getMessage();
            GboardPatchesSettingsContract.showMessage(host,
                    text(R.string.gboard_flag_store_replacement_stage_failed)
                            + (message == null || message.isBlank() ? "" : " · " + message));
        }
    }

    private String text(int resourceId, Object... args) {
        return args.length == 0
                ? GboardSettingsText.get(context, resourceId)
                : GboardSettingsText.format(context, resourceId, args);
    }
}
