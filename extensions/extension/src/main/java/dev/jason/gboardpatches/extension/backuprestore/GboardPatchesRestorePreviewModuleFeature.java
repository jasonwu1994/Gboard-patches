package dev.jason.gboardpatches.extension.backuprestore;

import android.content.Context;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import dev.jason.gboardpatches.extension.R;
import dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract;
import dev.jason.gboardpatches.extension.settings.GboardSettingsText;

/**
 * One module's pending restore differences, shown as searchable, status-filterable
 * Material 3 diff cards (Current vs Backup).
 */
final class GboardPatchesRestorePreviewModuleFeature
        implements GboardPatchesSettingsContract.Feature {
    static final String CAT_CHANGED = "changed";
    static final String CAT_ADDED = "added";
    static final String CAT_REMOVED = "removed";

    private static final GboardPatchesBackupManager.ChangeStatus[] GROUP_ORDER = {
            GboardPatchesBackupManager.ChangeStatus.CHANGED,
            GboardPatchesBackupManager.ChangeStatus.ADDED,
            GboardPatchesBackupManager.ChangeStatus.REMOVED};

    private final Context context;
    private final GboardPatchesBackupManager.ModuleChange module;

    GboardPatchesRestorePreviewModuleFeature(Context context,
            GboardPatchesBackupManager.ModuleChange module) {
        this.context = context;
        this.module = module;
    }

    @Override
    public String getEntryTitle() {
        return GboardPatchesBackupModuleLabels.label(
                context, module.getModuleId(), module.getModuleName());
    }

    @Override
    public String getEntrySummary() {
        return null;
    }

    @Override
    public GboardPatchesSettingsContract.Screen buildScreen(
            GboardPatchesSettingsContract.FeatureHost host) {
        Context activeContext = host != null && host.getContext() != null
                ? host.getContext() : context;
        GboardPatchesRestorePreviewFeature.Counts counts =
                GboardPatchesRestorePreviewFeature.Counts.of(module);
        List<GboardInteractiveDiffView.DiffItem> items = buildDiffItems(activeContext, module);
        List<GboardInteractiveCardsUi.FilterTab> tabs = buildFilterTabs(activeContext, counts);

        List<GboardPatchesSettingsContract.Section> sections = Collections.singletonList(
                new GboardPatchesSettingsContract.Section(
                        null,
                        null,
                        GboardPatchesSettingsContract.SectionStyle.FULL_BLEED,
                        Collections.singletonList(new GboardPatchesSettingsContract.CustomViewRow(
                                viewHost -> GboardInteractiveDiffView.build(
                                        viewHost != null && viewHost.getContext() != null
                                                ? viewHost.getContext() : activeContext,
                                        items,
                                        tabs,
                                        text(R.string.gboard_patches_backup_restore_preview_no_changes),
                                        text(R.string.gboard_patches_backup_filter_no_match))))));

        List<GboardPatchesSettingsContract.StatusBlock> status = Collections.singletonList(
                new GboardPatchesSettingsContract.StatusBlock(
                        text(R.string.gboard_patches_backup_restore_preview_module_overall),
                        GboardPatchesRestorePreviewFeature.Counts.summary(context, counts),
                        GboardPatchesSettingsContract.StatusTone.INFO));
        return new GboardPatchesSettingsContract.Screen(
                getEntryTitle(),
                text(R.string.gboard_patches_backup_restore_preview_title),
                getEntryTitle(),
                null,
                status,
                sections,
                GboardPatchesSettingsContract.RefreshPolicy.none(),
                GboardPatchesSettingsContract.PanelStyle.FLAT);
    }

    static List<GboardInteractiveDiffView.DiffItem> buildDiffItems(
            Context ctx, GboardPatchesBackupManager.ModuleChange module) {
        if (module == null || module.getKeys().isEmpty()) {
            return Collections.emptyList();
        }
        String currentLabel = GboardSettingsText.get(ctx, R.string.gboard_patches_diff_current_label);
        String backupLabel = GboardSettingsText.get(ctx, R.string.gboard_patches_diff_backup_label);
        String absent = GboardSettingsText.get(ctx, R.string.gboard_patches_backup_restore_preview_absent);

        List<GboardInteractiveDiffView.DiffItem> items = new ArrayList<>();
        for (GboardPatchesBackupManager.ChangeStatus status : GROUP_ORDER) {
            String badgeLabel = statusLabel(ctx, status);
            for (GboardPatchesBackupManager.KeyChange key : module.getKeys()) {
                if (key.getStatus() != status) {
                    continue;
                }
                String oldVal = key.getCurrentValue();
                String newVal = key.getBackupValue();
                switch (status) {
                    case CHANGED -> items.add(new GboardInteractiveDiffView.DiffItem(
                            key.getKey(),
                            CAT_CHANGED,
                            badgeLabel,
                            GboardInteractiveDiffView.Tone.CHANGED,
                            currentLabel,
                            oldVal != null ? oldVal : absent,
                            backupLabel,
                            newVal != null ? newVal : absent,
                            null,
                            key.getKey() + ": " + (oldVal != null ? oldVal : absent)
                                    + " -> " + (newVal != null ? newVal : absent)));
                    case ADDED -> items.add(new GboardInteractiveDiffView.DiffItem(
                            key.getKey(),
                            CAT_ADDED,
                            badgeLabel,
                            GboardInteractiveDiffView.Tone.ADDED,
                            null,
                            null,
                            backupLabel,
                            newVal != null ? newVal : absent,
                            null,
                            key.getKey() + " = " + (newVal != null ? newVal : absent)));
                    case REMOVED -> items.add(new GboardInteractiveDiffView.DiffItem(
                            key.getKey(),
                            CAT_REMOVED,
                            badgeLabel,
                            GboardInteractiveDiffView.Tone.REMOVED,
                            currentLabel,
                            oldVal != null ? oldVal : absent,
                            null,
                            null,
                            null,
                            key.getKey() + " = " + (oldVal != null ? oldVal : absent)));
                    case UNCHANGED -> {
                    }
                }
            }
        }
        return items;
    }

    private static List<GboardInteractiveCardsUi.FilterTab> buildFilterTabs(
            Context ctx, GboardPatchesRestorePreviewFeature.Counts counts) {
        List<GboardInteractiveCardsUi.FilterTab> tabs = new ArrayList<>();
        tabs.add(new GboardInteractiveCardsUi.FilterTab(
                GboardInteractiveDiffView.CATEGORY_ALL,
                GboardSettingsText.get(ctx, R.string.gboard_patches_interactive_all)
                        + " (" + counts.differences() + ")"));
        if (counts.changed() > 0) {
            tabs.add(new GboardInteractiveCardsUi.FilterTab(
                    CAT_CHANGED,
                    statusLabel(ctx, GboardPatchesBackupManager.ChangeStatus.CHANGED)
                            + " (" + counts.changed() + ")"));
        }
        if (counts.added() > 0) {
            tabs.add(new GboardInteractiveCardsUi.FilterTab(
                    CAT_ADDED,
                    statusLabel(ctx, GboardPatchesBackupManager.ChangeStatus.ADDED)
                            + " (" + counts.added() + ")"));
        }
        if (counts.removed() > 0) {
            tabs.add(new GboardInteractiveCardsUi.FilterTab(
                    CAT_REMOVED,
                    statusLabel(ctx, GboardPatchesBackupManager.ChangeStatus.REMOVED)
                            + " (" + counts.removed() + ")"));
        }
        return tabs;
    }

    private static String statusLabel(Context ctx, GboardPatchesBackupManager.ChangeStatus status) {
        return GboardSettingsText.get(ctx, switch (status) {
            case ADDED -> R.string.gboard_patches_backup_restore_preview_added;
            case CHANGED -> R.string.gboard_patches_backup_restore_preview_changed;
            case REMOVED -> R.string.gboard_patches_backup_restore_preview_removed;
            case UNCHANGED -> R.string.gboard_patches_backup_restore_preview_unchanged;
        });
    }

    private String text(int resourceId, Object... args) {
        return args.length == 0
                ? GboardSettingsText.get(context, resourceId)
                : GboardSettingsText.format(context, resourceId, args);
    }
}
