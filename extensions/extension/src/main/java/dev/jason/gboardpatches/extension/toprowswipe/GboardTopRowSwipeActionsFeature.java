package dev.jason.gboardpatches.extension.toprowswipe;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import dev.jason.gboardpatches.extension.settings.GboardPatchesFeatureAvailability;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract;
import dev.jason.gboardpatches.extension.toprowswipe.GboardTopRowSwipeSlotActions.ResetSlotsAction;
import dev.jason.gboardpatches.extension.toprowswipe.GboardTopRowSwipeSlotActions.ShowAddActionDialogAction;
import dev.jason.gboardpatches.extension.toprowswipe.GboardTopRowSwipeSlotActions.ShowManageGroupsAction;
import dev.jason.gboardpatches.extension.toprowswipe.GboardTopRowSwipeSlotActions.ShowReorderActionsDialogAction;
import dev.jason.gboardpatches.extension.toprowswipe.GboardTopRowSwipeSlotActions.ShowSlotEditorAction;

/**
 * Dedicated second-level settings screen for managing Custom Top Row groups and actions.
 * Keeps the main Custom Top Row settings screen compact while letting users filter actions
 * by group, add/edit/delete actions inside a group, and reorder groups or per-group actions.
 */
public final class GboardTopRowSwipeActionsFeature
        implements GboardPatchesSettingsContract.Feature {
    private static final String TAG = "GboardPatches";
    private final GboardTopRowSwipeStrings entryStrings;
    private String selectedGroupId = GboardTopRowSwipeSettings.DEFAULT_GROUP_ID;

    public GboardTopRowSwipeActionsFeature() {
        this(null);
    }

    public GboardTopRowSwipeActionsFeature(Context context) {
        this.entryStrings = GboardTopRowSwipeStrings.from(context);
    }

    @Override
    public String getEntryTitle() {
        return entryStrings.manageActionsTitle;
    }

    @Override
    public String getEntrySummary() {
        return entryStrings.actionsHeaderSummary;
    }

    @Override
    public boolean isAvailable(Context context) {
        return GboardPatchesFeatureAvailability.hasFeature(
                context,
                GboardPatchesFeatureAvailability.FEATURE_TOP_ROW_SWIPE);
    }

    public String getSelectedGroupId() {
        return selectedGroupId;
    }

    public void setSelectedGroupId(String groupId) {
        if (groupId != null && !groupId.trim().isEmpty()) {
            this.selectedGroupId = groupId.trim();
        }
    }

    @Override
    public GboardPatchesSettingsContract.Screen buildScreen(
            GboardPatchesSettingsContract.FeatureHost host) {
        Context context = host != null ? host.getContext() : null;
        GboardTopRowSwipeStrings strings = GboardTopRowSwipeStrings.from(context);
        try {
            if (context == null) {
                return GboardTopRowSwipeScreenBuilder.buildErrorScreen(strings);
            }
            GboardTopRowSwipeSettings.ensureDefaults(context);
            SharedPreferences preferences = GboardTopRowSwipeSettings.preferences(context);

            List<GboardTopRowSwipeSettings.ActionGroup> groups =
                    GboardTopRowSwipeSettings.readGroups(preferences);
            List<GboardTopRowSwipeSettings.SlotText> allActions =
                    GboardTopRowSwipeSettings.readActions(preferences);

            GboardTopRowSwipeSettings.ActionGroup activeGroup = resolveActiveGroup(groups);
            selectedGroupId = activeGroup.id;

            List<IndexedAction> groupActions = new ArrayList<IndexedAction>();
            for (int globalIndex = 0; globalIndex < allActions.size(); globalIndex++) {
                GboardTopRowSwipeSettings.SlotText action = allActions.get(globalIndex);
                if (action != null && activeGroup.id.equals(action.groupId)) {
                    groupActions.add(new IndexedAction(globalIndex, action));
                }
            }

            List<GboardPatchesSettingsContract.Row> chipBarRows = Collections.singletonList(
                    new GboardPatchesSettingsContract.CustomViewRow(
                            viewHost -> buildGroupChipBar(
                                    viewHost,
                                    strings,
                                    groups,
                                    allActions,
                                    activeGroup.id)));

            List<GboardPatchesSettingsContract.Row> manageRows =
                    new ArrayList<GboardPatchesSettingsContract.Row>();
            manageRows.add(new GboardPatchesSettingsContract.CommandRow(
                    strings.addActionTitle,
                    strings.addActionSummary,
                    allActions.size() < GboardTopRowSwipeSettings.MAX_ACTION_COUNT,
                    new ShowAddActionDialogAction(host, strings, activeGroup.id)));
            manageRows.add(new GboardPatchesSettingsContract.CommandRow(
                    strings.reorderActionsTitle,
                    strings.reorderActionsSummary,
                    groupActions.size() > 1 || hasAnyReorderableGroup(groups, allActions),
                    new ShowReorderActionsDialogAction(host, strings, activeGroup.id)));
            manageRows.add(new GboardPatchesSettingsContract.CommandRow(
                    strings.manageGroupsTitle,
                    strings.manageGroupsSummary,
                    true,
                    new ShowManageGroupsAction(host, strings)));
            manageRows.add(new GboardPatchesSettingsContract.CommandRow(
                    strings.resetTitle,
                    strings.resetSummary,
                    true,
                    new ResetSlotsAction(host, strings)));

            List<GboardPatchesSettingsContract.Row> actionRows =
                    new ArrayList<GboardPatchesSettingsContract.Row>();
            if (groupActions.isEmpty()) {
                actionRows.add(new GboardPatchesSettingsContract.DetailRow(
                        strings.groupEmptyMessage,
                        strings.groupEmptyHint,
                        false));
            } else {
                for (int localIndex = 0; localIndex < groupActions.size(); localIndex++) {
                    IndexedAction entry = groupActions.get(localIndex);
                    String title = strings.actionRowTitle(
                            localIndex,
                            entry.slot.displayText,
                            entry.globalIndex);
                    actionRows.add(new GboardPatchesSettingsContract.CommandRow(
                            title,
                            strings.slotSummary(entry.slot),
                            true,
                            new ShowSlotEditorAction(host, entry.globalIndex, entry.slot)));
                }
            }

            String activeGroupSectionTitle = strings.groupDisplayName(activeGroup)
                    + " (" + groupActions.size() + ")";

            return new GboardPatchesSettingsContract.Screen(
                    strings.manageActionsTitle,
                    strings.headerBadge,
                    strings.manageActionsTitle,
                    strings.actionsHeaderSummary,
                    Collections.emptyList(),
                    Arrays.asList(
                            new GboardPatchesSettingsContract.Section(
                                    null,
                                    null,
                                    GboardPatchesSettingsContract.SectionStyle.FULL_BLEED,
                                    chipBarRows),
                            new GboardPatchesSettingsContract.Section(
                                    strings.sectionManage,
                                    manageRows),
                            new GboardPatchesSettingsContract.Section(
                                    activeGroupSectionTitle,
                                    actionRows)),
                    GboardPatchesSettingsContract.RefreshPolicy.none(),
                    GboardPatchesSettingsContract.PanelStyle.FLAT);
        } catch (Throwable throwable) {
            Log.w(TAG, "Failed to render Top Row Swipe actions screen", throwable);
            return GboardTopRowSwipeScreenBuilder.buildErrorScreen(strings);
        }
    }

    private GboardTopRowSwipeSettings.ActionGroup resolveActiveGroup(
            List<GboardTopRowSwipeSettings.ActionGroup> groups) {
        if (groups == null || groups.isEmpty()) {
            return new GboardTopRowSwipeSettings.ActionGroup(
                    GboardTopRowSwipeSettings.DEFAULT_GROUP_ID, "");
        }
        for (GboardTopRowSwipeSettings.ActionGroup group : groups) {
            if (group != null && group.id.equals(selectedGroupId)) {
                return group;
            }
        }
        return groups.get(0);
    }

    private static boolean hasAnyReorderableGroup(
            List<GboardTopRowSwipeSettings.ActionGroup> groups,
            List<GboardTopRowSwipeSettings.SlotText> actions) {
        if (groups == null || actions == null) {
            return false;
        }
        for (GboardTopRowSwipeSettings.ActionGroup group : groups) {
            if (group == null) {
                continue;
            }
            int count = 0;
            for (GboardTopRowSwipeSettings.SlotText action : actions) {
                if (action != null && group.id.equals(action.groupId)) {
                    count++;
                    if (count > 1) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private View buildGroupChipBar(
            GboardPatchesSettingsContract.FeatureHost host,
            GboardTopRowSwipeStrings strings,
            List<GboardTopRowSwipeSettings.ActionGroup> groups,
            List<GboardTopRowSwipeSettings.SlotText> allActions,
            String activeGroupId) {
        Context context = host != null ? host.getContext() : null;
        if (context == null) {
            return new View(null);
        }
        boolean night = (context.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        int activeBg = night ? 0xFF435174 : 0xFFB6CCFE;
        int activeText = night ? 0xFFD6E2FF : 0xFF132A56;
        int inactiveBg = night ? 0xFF1D2126 : 0xFFFFFFFF;
        int inactiveStroke = night ? 0x26E2E2E6 : 0x1F44474E;
        int inactiveText = night ? 0xFFC4C6D0 : 0xFF44474E;
        int addBg = night ? 0xFF2A2E34 : 0xFFE3E7EE;
        int addText = night ? 0xFFA8C7FA : 0xFF0B57D0;
        int ripple = night ? 0x26A8C7FA : 0x170B57D0;

        HorizontalScrollView scrollView = new HorizontalScrollView(context);
        scrollView.setHorizontalScrollBarEnabled(false);
        scrollView.setHorizontalFadingEdgeEnabled(true);
        scrollView.setFadingEdgeLength(dp(context, 16));
        scrollView.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        scrollView.setClipToPadding(true);
        scrollView.setClipChildren(true);
        scrollView.setPadding(0, dp(context, 4), 0, dp(context, 4));

        LinearLayout chipRow = new LinearLayout(context);
        chipRow.setOrientation(LinearLayout.HORIZONTAL);
        chipRow.setGravity(Gravity.CENTER_VERTICAL);

        for (int index = 0; index < groups.size(); index++) {
            GboardTopRowSwipeSettings.ActionGroup group = groups.get(index);
            int count = countActionsInGroup(allActions, group.id);
            boolean active = group.id.equals(activeGroupId);

            TextView chip = new TextView(context);
            chip.setText(strings.groupDisplayName(group) + " (" + count + ")");
            chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
            chip.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            chip.setSingleLine(true);
            chip.setGravity(Gravity.CENTER);
            chip.setTextColor(active ? activeText : inactiveText);
            chip.setPadding(dp(context, 16), dp(context, 9), dp(context, 16), dp(context, 9));
            chip.setBackground(buildPillRipple(
                    active ? activeBg : inactiveBg,
                    active ? Color.TRANSPARENT : inactiveStroke,
                    active ? 0 : dp(context, 1),
                    dp(context, 999),
                    ripple));
            chip.setOnClickListener(GboardTopRowSwipeUiSafety.click("GboardTopRowSwipeActionsFeature setOnClickListener", view -> {
                if (!group.id.equals(selectedGroupId)) {
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                    selectedGroupId = group.id;
                    GboardPatchesSettingsContract.refresh(host);
                }
            }));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            if (index > 0) {
                params.setMarginStart(dp(context, 8));
            }
            chipRow.addView(chip, params);
        }

        if (groups.size() < GboardTopRowSwipeSettings.MAX_GROUP_COUNT) {
            TextView addChip = new TextView(context);
            addChip.setText("+ " + strings.groupAddButton);
            addChip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
            addChip.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            addChip.setSingleLine(true);
            addChip.setGravity(Gravity.CENTER);
            addChip.setTextColor(addText);
            addChip.setPadding(dp(context, 14), dp(context, 9), dp(context, 14), dp(context, 9));
            addChip.setBackground(buildPillRipple(
                    addBg,
                    Color.TRANSPARENT,
                    0,
                    dp(context, 999),
                    ripple));
            addChip.setOnClickListener(GboardTopRowSwipeUiSafety.click("GboardTopRowSwipeActionsFeature setOnClickListener", view -> {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                if (context instanceof Activity activity && !activity.isFinishing()) {
                    GboardTopRowSwipeSlotActions.showAddGroupDialogWithCallback(
                            activity,
                            context,
                            host,
                            strings,
                            newGroupId -> {
                                if (newGroupId != null && !newGroupId.isEmpty()) {
                                    selectedGroupId = newGroupId;
                                }
                            });
                }
            }));
            LinearLayout.LayoutParams addParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            if (chipRow.getChildCount() > 0) {
                addParams.setMarginStart(dp(context, 8));
            }
            chipRow.addView(addChip, addParams);
        }

        scrollView.addView(chipRow, new HorizontalScrollView.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return scrollView;
    }

    private static int countActionsInGroup(
            List<GboardTopRowSwipeSettings.SlotText> actions,
            String groupId) {
        if (actions == null || groupId == null) {
            return 0;
        }
        int count = 0;
        for (GboardTopRowSwipeSettings.SlotText action : actions) {
            if (action != null && groupId.equals(action.groupId)) {
                count++;
            }
        }
        return count;
    }

    private static Drawable buildPillRipple(int fillColor, int strokeColor, int strokeWidthPx,
            int radiusPx, int rippleColor) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(fillColor);
        shape.setCornerRadius(radiusPx);
        if (strokeWidthPx > 0 && strokeColor != Color.TRANSPARENT) {
            shape.setStroke(strokeWidthPx, strokeColor);
        }
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(radiusPx);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), shape, mask);
    }

    private static int dp(Context context, int value) {
        float density = context != null && context.getResources() != null
                ? context.getResources().getDisplayMetrics().density : 1f;
        return Math.round(value * density);
    }

    private static final class IndexedAction {
        final int globalIndex;
        final GboardTopRowSwipeSettings.SlotText slot;

        IndexedAction(int globalIndex, GboardTopRowSwipeSettings.SlotText slot) {
            this.globalIndex = globalIndex;
            this.slot = slot;
        }
    }
}
