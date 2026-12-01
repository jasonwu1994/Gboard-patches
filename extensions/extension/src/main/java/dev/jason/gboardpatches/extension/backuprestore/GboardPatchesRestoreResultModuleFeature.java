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
 * One module's restored keys: those needing attention first, then removed, then matched,
 * presented with live keyword search, status filter chips, and Material 3 cards.
 */
final class GboardPatchesRestoreResultModuleFeature
        implements GboardPatchesSettingsContract.Feature {
    static final String CAT_ATTENTION = "attention";
    static final String CAT_REMOVED = "removed";
    static final String CAT_MATCHED = "matched";

    private enum Group { ATTENTION, REMOVED, MATCHED }

    private final Context context;
    private final GboardPatchesBackupManager.ModuleResult module;

    GboardPatchesRestoreResultModuleFeature(Context context,
            GboardPatchesBackupManager.ModuleResult module) {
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
        List<GboardInteractiveDiffView.DiffItem> items = buildResultItems(activeContext, module);
        List<GboardInteractiveCardsUi.FilterTab> tabs = buildFilterTabs(activeContext, items);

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
                                        text(R.string.gboard_patches_backup_restore_result_no_keys),
                                        text(R.string.gboard_patches_backup_filter_no_match))))));

        GboardPatchesRestoreResultFeature.Counts counts =
                GboardPatchesRestoreResultFeature.Counts.of(module);
        boolean success = module.getStatus() == GboardPatchesBackupManager.ModuleStatus.SUCCESS
                && counts.attention == 0;
        String statusText = GboardPatchesRestoreResultFeature.moduleStatus(
                context, module.getStatus());
        if (module.getMessage() != null) {
            statusText += " · " + module.getMessage();
        }
        String totals = counts.summary(context);
        List<GboardPatchesSettingsContract.StatusBlock> status = Collections.singletonList(
                new GboardPatchesSettingsContract.StatusBlock(
                        text(R.string.gboard_patches_backup_restore_result_module_overall),
                        totals.isEmpty() ? statusText : statusText + "\n" + totals,
                        success
                                ? GboardPatchesSettingsContract.StatusTone.INFO
                                : GboardPatchesSettingsContract.StatusTone.WARNING));
        return new GboardPatchesSettingsContract.Screen(
                getEntryTitle(),
                text(R.string.gboard_patches_backup_restore_result_title),
                getEntryTitle(),
                null,
                status,
                sections,
                GboardPatchesSettingsContract.RefreshPolicy.none(),
                GboardPatchesSettingsContract.PanelStyle.FLAT);
    }

    static List<GboardInteractiveDiffView.DiffItem> buildResultItems(
            Context ctx, GboardPatchesBackupManager.ModuleResult module) {
        if (module == null || module.getKeys().isEmpty()) {
            return Collections.emptyList();
        }
        List<GboardInteractiveDiffView.DiffItem> items = new ArrayList<>();
        for (Group group : Group.values()) {
            String badge = groupLabel(ctx, group);
            String categoryId = categoryFor(group);
            GboardInteractiveDiffView.Tone tone = toneFor(group);
            for (GboardPatchesBackupManager.KeyResult key : module.getKeys()) {
                if (groupOf(key.getStatus()) != group) {
                    continue;
                }
                String note = group == Group.ATTENTION
                        ? GboardPatchesRestoreResultFeature.keyStatus(ctx, key.getStatus())
                        : groupHint(ctx, group);
                items.add(new GboardInteractiveDiffView.DiffItem(
                        key.getKey(),
                        categoryId,
                        badge,
                        tone,
                        null,
                        null,
                        null,
                        null,
                        note,
                        note != null && !note.isEmpty()
                                ? key.getKey() + " (" + note + ")" : key.getKey()));
            }
        }
        return items;
    }

    private static List<GboardInteractiveCardsUi.FilterTab> buildFilterTabs(
            Context ctx, List<GboardInteractiveDiffView.DiffItem> items) {
        int attention = 0;
        int removed = 0;
        int matched = 0;
        for (GboardInteractiveDiffView.DiffItem item : items) {
            if (CAT_ATTENTION.equals(item.categoryId)) {
                attention++;
            } else if (CAT_REMOVED.equals(item.categoryId)) {
                removed++;
            } else if (CAT_MATCHED.equals(item.categoryId)) {
                matched++;
            }
        }
        List<GboardInteractiveCardsUi.FilterTab> tabs = new ArrayList<>();
        tabs.add(new GboardInteractiveCardsUi.FilterTab(
                GboardInteractiveDiffView.CATEGORY_ALL,
                GboardSettingsText.get(ctx, R.string.gboard_patches_interactive_all)
                        + " (" + items.size() + ")"));
        if (attention > 0) {
            tabs.add(new GboardInteractiveCardsUi.FilterTab(
                    CAT_ATTENTION, groupLabel(ctx, Group.ATTENTION) + " (" + attention + ")"));
        }
        if (removed > 0) {
            tabs.add(new GboardInteractiveCardsUi.FilterTab(
                    CAT_REMOVED, groupLabel(ctx, Group.REMOVED) + " (" + removed + ")"));
        }
        if (matched > 0) {
            tabs.add(new GboardInteractiveCardsUi.FilterTab(
                    CAT_MATCHED, groupLabel(ctx, Group.MATCHED) + " (" + matched + ")"));
        }
        return tabs;
    }

    private static Group groupOf(GboardPatchesBackupManager.KeyStatus status) {
        return switch (status) {
            case RESTORED -> Group.MATCHED;
            case REMOVED -> Group.REMOVED;
            case FAILED, PREVIOUS_VALUE_RESTORED -> Group.ATTENTION;
        };
    }

    private static String categoryFor(Group group) {
        return switch (group) {
            case ATTENTION -> CAT_ATTENTION;
            case REMOVED -> CAT_REMOVED;
            case MATCHED -> CAT_MATCHED;
        };
    }

    private static GboardInteractiveDiffView.Tone toneFor(Group group) {
        return switch (group) {
            case ATTENTION -> GboardInteractiveDiffView.Tone.ATTENTION;
            case REMOVED -> GboardInteractiveDiffView.Tone.REMOVED;
            case MATCHED -> GboardInteractiveDiffView.Tone.RESTORED;
        };
    }

    private static String groupLabel(Context ctx, Group group) {
        return GboardSettingsText.get(ctx, switch (group) {
            case ATTENTION -> R.string.gboard_patches_backup_restore_result_attention_title;
            case REMOVED -> R.string.gboard_patches_backup_restore_result_group_removed;
            case MATCHED -> R.string.gboard_patches_backup_restore_result_group_matched;
        });
    }

    private static String groupHint(Context ctx, Group group) {
        return switch (group) {
            case ATTENTION -> null;
            case REMOVED -> GboardSettingsText.get(ctx, R.string.gboard_patches_backup_key_removed);
            case MATCHED -> GboardSettingsText.get(ctx, R.string.gboard_patches_backup_key_restored);
        };
    }

    private String text(int resourceId, Object... args) {
        return args.length == 0
                ? GboardSettingsText.get(context, resourceId)
                : GboardSettingsText.format(context, resourceId, args);
    }
}
