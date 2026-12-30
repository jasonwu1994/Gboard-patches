package dev.jason.gboardpatches.extension.toprowswipe;

import android.app.Activity;
import android.content.Context;
import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import dev.jason.gboardpatches.extension.R;
import dev.jason.gboardpatches.extension.settings.GboardSettingsText;

import dev.jason.gboardpatches.extension.symbolfooter.GboardSymbolFooterOrderDragOverlay;
import dev.jason.gboardpatches.extension.symbolfooter.GboardSymbolFooterOrderReorderAnimator;

/**
 * Drag-handle reorder dialog sharing the same overlay, hit-test, auto-scroll, and overshoot
 * animation algorithm as Gboard's Emojis, stickers & GIFs tab order editor.
 * Supports both single-list reordering (groups) and per-group reordering with a group chip bar
 * (actions).
 */
public final class GboardTopRowSwipeReorderDialog {
    static final class Item {
        final String id;
        final String title;
        final String subtitle;

        Item(String id, String title, String subtitle) {
            this.id = id != null ? id : "";
            this.title = title != null ? title : "";
            this.subtitle = subtitle != null ? subtitle : "";
        }
    }

    static final class GroupSection {
        final String id;
        final String label;
        final List<Item> items;

        GroupSection(String id, String label, List<Item> items) {
            this.id = id != null ? id : "";
            this.label = label != null ? label : "";
            this.items = items != null
                    ? Collections.unmodifiableList(new ArrayList<Item>(items))
                    : Collections.emptyList();
        }
    }

    interface SaveCallback {
        void onSave(List<String> reorderedIds);
    }

    interface GroupedSaveCallback {
        void onSave(Map<String, List<String>> reorderedIdsByGroup);
    }

    private GboardTopRowSwipeReorderDialog() {
    }

    /** A named group is its own stable identifier for the duration of this dialog. */
    public static void showNamedGroups(Context context, List<String> names,
            Consumer<List<String>> onSave) {
        if (!(context instanceof Activity activity)) return;
        List<Item> items = new ArrayList<>();
        for (String name : names) items.add(new Item(name, name, ""));
        show(activity,
                GboardSettingsText.get(context, R.string.gboard_patches_top_row_group_reorder_button),
                GboardSettingsText.get(context, R.string.gboard_patches_top_row_group_reorder_message),
                GboardSettingsText.get(context, R.string.gboard_patches_dialog_save),
                GboardSettingsText.get(context, R.string.gboard_patches_dialog_cancel),
                items, onSave::accept);
    }

    static void show(
            Activity activity,
            String dialogTitle,
            String dialogMessage,
            String saveLabel,
            String cancelLabel,
            List<Item> items,
            SaveCallback saveCallback) {
        if (activity == null || activity.isFinishing() || items == null || items.isEmpty()) {
            return;
        }
        List<GroupSection> singleSection = Collections.singletonList(
                new GroupSection("__single__", "", items));
        Controller controller = new Controller(
                activity, dialogMessage, "", singleSection, "__single__");
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(dialogTitle)
                .setView(controller.buildContentView())
                .setPositiveButton(saveLabel, GboardTopRowSwipeUiSafety.dialogClick("GboardTopRowSwipeReorderDialog setPositiveButton", (dialogInterface, which) -> {
                    if (saveCallback != null) {
                        saveCallback.onSave(controller.currentIds());
                    }
                }))
                .setNegativeButton(cancelLabel, null)
                .create();
        dialog.setOnDismissListener(GboardTopRowSwipeUiSafety.dismiss("GboardTopRowSwipeReorderDialog setOnDismissListener", ignored -> controller.release()));
        dialog.show();
    }

    static void showGrouped(
            Activity activity,
            String dialogTitle,
            String dialogMessage,
            String emptyGroupMessage,
            String saveLabel,
            String cancelLabel,
            List<GroupSection> sections,
            String initialGroupId,
            GroupedSaveCallback saveCallback) {
        if (activity == null || activity.isFinishing() || sections == null || sections.isEmpty()) {
            return;
        }
        Controller controller = new Controller(
                activity, dialogMessage, emptyGroupMessage, sections, initialGroupId);
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(dialogTitle)
                .setView(controller.buildContentView())
                .setPositiveButton(saveLabel, GboardTopRowSwipeUiSafety.dialogClick("GboardTopRowSwipeReorderDialog setPositiveButton", (dialogInterface, which) -> {
                    if (saveCallback != null) {
                        saveCallback.onSave(controller.allReorderedIdsByGroup());
                    }
                }))
                .setNegativeButton(cancelLabel, null)
                .create();
        dialog.setOnDismissListener(GboardTopRowSwipeUiSafety.dismiss("GboardTopRowSwipeReorderDialog setOnDismissListener", ignored -> controller.release()));
        dialog.show();
    }

    private static final class Controller {
        private final Activity activity;
        private final String dialogMessage;
        private final String emptyGroupMessage;
        private final List<GroupSection> groupSections;
        private final LinkedHashMap<String, ArrayList<Item>> itemsByGroup =
                new LinkedHashMap<String, ArrayList<Item>>();
        private final ArrayList<RowBinding> rowBindings = new ArrayList<RowBinding>();
        private final GboardSymbolFooterOrderReorderAnimator reorderAnimator;
        private final int touchSlop;

        private String selectedGroupId;
        private LinearLayout groupChipsContainer;
        private ScrollView scrollView;
        private LinearLayout listContainer;
        private GboardSymbolFooterOrderDragOverlay dragOverlay;
        private RowBinding draggingRow;

        Controller(Activity activity, String dialogMessage, String emptyGroupMessage,
                List<GroupSection> sections, String initialGroupId) {
            this.activity = activity;
            this.dialogMessage = dialogMessage != null ? dialogMessage : "";
            this.emptyGroupMessage = emptyGroupMessage != null ? emptyGroupMessage : "";
            this.groupSections = sections;
            for (GroupSection section : sections) {
                itemsByGroup.put(section.id, new ArrayList<Item>(section.items));
            }
            String resolvedInitial = sections.get(0).id;
            if (initialGroupId != null && itemsByGroup.containsKey(initialGroupId)) {
                resolvedInitial = initialGroupId;
            }
            this.selectedGroupId = resolvedInitial;
            this.reorderAnimator = new GboardSymbolFooterOrderReorderAnimator();
            this.touchSlop = ViewConfiguration.get(activity).getScaledTouchSlop();
        }

        private ArrayList<Item> activeItems() {
            ArrayList<Item> list = itemsByGroup.get(selectedGroupId);
            return list != null ? list : new ArrayList<Item>();
        }

        View buildContentView() {
            LinearLayout wrapper = new LinearLayout(activity);
            wrapper.setOrientation(LinearLayout.VERTICAL);

            if (groupSections.size() > 1) {
                HorizontalScrollView chipsScroll = new HorizontalScrollView(activity);
                chipsScroll.setHorizontalScrollBarEnabled(false);
                chipsScroll.setHorizontalFadingEdgeEnabled(true);
                chipsScroll.setFadingEdgeLength(dp(16));
                chipsScroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
                chipsScroll.setClipToPadding(true);
                chipsScroll.setClipChildren(true);
                chipsScroll.setPadding(0, dp(8), 0, dp(4));

                groupChipsContainer = new LinearLayout(activity);
                groupChipsContainer.setOrientation(LinearLayout.HORIZONTAL);
                groupChipsContainer.setGravity(Gravity.CENTER_VERTICAL);
                chipsScroll.addView(groupChipsContainer, new HorizontalScrollView.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT));
                LinearLayout.LayoutParams chipsParams = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                chipsParams.setMarginStart(dp(24));
                chipsParams.setMarginEnd(dp(24));
                wrapper.addView(chipsScroll, chipsParams);
                renderGroupChips();
            }

            scrollView = new ScrollView(activity);
            scrollView.setFillViewport(true);
            scrollView.setClipToPadding(false);

            LinearLayout content = new LinearLayout(activity);
            content.setOrientation(LinearLayout.VERTICAL);
            content.setPadding(dp(24), dp(8), dp(24), dp(12));

            if (!dialogMessage.isEmpty()) {
                TextView messageView = new TextView(activity);
                messageView.setText(dialogMessage);
                messageView.setTextColor(resolveColor(android.R.attr.textColorSecondary, 0xFF5F6B7A));
                messageView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
                content.addView(messageView);
            }

            listContainer = new LinearLayout(activity);
            listContainer.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams listParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            listParams.topMargin = dp(12);
            content.addView(listContainer, listParams);

            renderRows();
            scrollView.addView(content);
            wrapper.addView(scrollView, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    0,
                    1f));
            return wrapper;
        }

        List<String> currentIds() {
            ArrayList<Item> items = activeItems();
            List<String> ids = new ArrayList<String>(items.size());
            for (Item item : items) {
                ids.add(item.id);
            }
            return ids;
        }

        Map<String, List<String>> allReorderedIdsByGroup() {
            Map<String, List<String>> result = new LinkedHashMap<String, List<String>>();
            for (Map.Entry<String, ArrayList<Item>> entry : itemsByGroup.entrySet()) {
                List<String> ids = new ArrayList<String>(entry.getValue().size());
                for (Item item : entry.getValue()) {
                    ids.add(item.id);
                }
                result.put(entry.getKey(), ids);
            }
            return result;
        }

        void release() {
            finishDrag(false);
            reorderAnimator.cancel(listContainer);
        }

        private void renderGroupChips() {
            if (groupChipsContainer == null) {
                return;
            }
            groupChipsContainer.removeAllViews();
            boolean night = isNightMode();
            int activeBg = night ? 0xFF435174 : 0xFFB6CCFE;
            int activeText = night ? 0xFFD6E2FF : 0xFF132A56;
            int inactiveBg = night ? 0xFF2A2E34 : 0xFFE3E7EE;
            int inactiveStroke = night ? 0x1FE2E2E6 : 0x1F44474E;
            int inactiveText = night ? 0xFFC4C6D0 : 0xFF44474E;
            int ripple = night ? 0x26A8C7FA : 0x1F0B57D0;

            for (int index = 0; index < groupSections.size(); index++) {
                GroupSection section = groupSections.get(index);
                boolean active = section.id.equals(selectedGroupId);
                ArrayList<Item> groupItems = itemsByGroup.get(section.id);
                int count = groupItems != null ? groupItems.size() : 0;

                TextView chip = new TextView(activity);
                chip.setText(section.label + " (" + count + ")");
                chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
                chip.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
                chip.setSingleLine(true);
                chip.setGravity(Gravity.CENTER);
                chip.setTextColor(active ? activeText : inactiveText);
                chip.setPadding(dp(14), dp(8), dp(14), dp(8));
                chip.setBackground(buildPillRipple(
                        active ? activeBg : inactiveBg,
                        active ? Color.TRANSPARENT : inactiveStroke,
                        active ? 0 : dp(1),
                        dp(999),
                        ripple));
                chip.setOnClickListener(GboardTopRowSwipeUiSafety.click("GboardTopRowSwipeReorderDialog setOnClickListener", view -> {
                    if (!section.id.equals(selectedGroupId)) {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                        finishDrag(false);
                        reorderAnimator.cancel(listContainer);
                        selectedGroupId = section.id;
                        renderGroupChips();
                        renderRows();
                        if (scrollView != null) {
                            scrollView.scrollTo(0, 0);
                        }
                    }
                }));
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                if (index > 0) {
                    params.setMarginStart(dp(8));
                }
                groupChipsContainer.addView(chip, params);
            }
        }

        private void renderRows() {
            if (listContainer == null) {
                return;
            }
            listContainer.removeAllViews();
            rowBindings.clear();
            ArrayList<Item> currentItems = activeItems();
            if (currentItems.isEmpty()) {
                TextView emptyView = new TextView(activity);
                emptyView.setText(emptyGroupMessage.isEmpty()
                        ? "No actions in this group" : emptyGroupMessage);
                emptyView.setTextColor(resolveColor(android.R.attr.textColorSecondary, 0xFF5F6B7A));
                emptyView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
                emptyView.setGravity(Gravity.CENTER);
                emptyView.setPadding(dp(12), dp(24), dp(12), dp(24));
                listContainer.addView(emptyView, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT));
                return;
            }
            boolean draggable = currentItems.size() > 1;
            for (int index = 0; index < currentItems.size(); index++) {
                Item item = currentItems.get(index);
                RowBinding binding = buildRow(index + 1, item, draggable);
                rowBindings.add(binding);
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                if (index > 0) {
                    params.topMargin = dp(8);
                }
                listContainer.addView(binding.root, params);
            }
        }

        private RowBinding buildRow(int oneBasedPosition, Item item, boolean draggable) {
            LinearLayout root = new LinearLayout(activity);
            root.setOrientation(LinearLayout.HORIZONTAL);
            root.setGravity(Gravity.CENTER_VERTICAL);
            root.setPadding(dp(14), dp(12), dp(12), dp(12));
            root.setBackground(buildCardBackground());

            TextView indexView = new TextView(activity);
            indexView.setText("#" + oneBasedPosition);
            indexView.setTextColor(resolveColor(android.R.attr.textColorSecondary, 0xFF5F6B7A));
            indexView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
            indexView.setTypeface(Typeface.DEFAULT_BOLD);
            indexView.setMinWidth(dp(28));
            root.addView(indexView, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));

            LinearLayout textColumn = new LinearLayout(activity);
            textColumn.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            textParams.setMarginStart(dp(8));
            root.addView(textColumn, textParams);

            TextView titleView = new TextView(activity);
            titleView.setText(item.title);
            titleView.setTextColor(resolveColor(android.R.attr.textColorPrimary, 0xFF101828));
            titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
            titleView.setTypeface(Typeface.DEFAULT_BOLD);
            titleView.setSingleLine(true);
            titleView.setEllipsize(TextUtils.TruncateAt.END);
            textColumn.addView(titleView);

            if (!item.subtitle.isEmpty()) {
                TextView subtitleView = new TextView(activity);
                subtitleView.setText(item.subtitle);
                subtitleView.setTextColor(resolveColor(
                        android.R.attr.textColorSecondary, 0xFF5F6B7A));
                subtitleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
                subtitleView.setSingleLine(true);
                subtitleView.setEllipsize(TextUtils.TruncateAt.END);
                textColumn.addView(subtitleView);
            }

            TextView handleView = new TextView(activity);
            handleView.setText("\u2630");
            handleView.setGravity(Gravity.CENTER);
            handleView.setTextColor(resolveColor(android.R.attr.textColorSecondary, 0xFF5F6B7A));
            handleView.setAlpha(draggable ? 1f : 0.35f);
            handleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f);
            handleView.setTypeface(Typeface.DEFAULT_BOLD);
            handleView.setMinWidth(dp(36));
            handleView.setMinHeight(dp(36));
            LinearLayout.LayoutParams handleParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            handleParams.setMarginStart(dp(8));
            root.addView(handleView, handleParams);

            RowBinding binding = new RowBinding(root, indexView, item);
            if (draggable) {
                handleView.setOnTouchListener(GboardTopRowSwipeUiSafety.touch("GboardTopRowSwipeReorderDialog setOnTouchListener", new HandleTouchListener(binding)));
            }
            return binding;
        }

        private void startDrag(RowBinding rowBinding, float rawY) {
            if (rowBinding == null || listContainer == null
                    || rowBinding.root.getParent() != listContainer) {
                return;
            }
            GboardSymbolFooterOrderDragOverlay overlay =
                    GboardSymbolFooterOrderDragOverlay.attach(
                            listContainer,
                            rowBinding.root,
                            rawY);
            if (overlay == null) {
                return;
            }
            draggingRow = rowBinding;
            dragOverlay = overlay;
            rowBinding.root.setAlpha(0f);
            listContainer.requestDisallowInterceptTouchEvent(true);
        }

        private void updateDrag(float rawY) {
            if (draggingRow == null || dragOverlay == null) {
                return;
            }
            dragOverlay.updateRawY(rawY);
            maybeMoveDraggedRow();
            maybeAutoScroll(rawY);
        }

        private void finishDrag(boolean animateOverlay) {
            if (draggingRow == null) {
                return;
            }
            RowBinding finishedRow = draggingRow;
            GboardSymbolFooterOrderDragOverlay finishedOverlay = dragOverlay;
            draggingRow = null;
            dragOverlay = null;
            if (listContainer != null) {
                listContainer.requestDisallowInterceptTouchEvent(false);
            }
            Runnable endAction = () -> finishedRow.root.setAlpha(1f);
            if (!animateOverlay || finishedOverlay == null) {
                if (finishedOverlay != null) {
                    finishedOverlay.remove();
                }
                endAction.run();
                return;
            }
            finishedOverlay.animateTo(finishedRow.root, endAction);
        }

        private void maybeMoveDraggedRow() {
            if (draggingRow == null || dragOverlay == null || listContainer == null) {
                return;
            }
            int currentIndex = listContainer.indexOfChild(draggingRow.root);
            if (currentIndex < 0) {
                return;
            }
            float dragTop = dragOverlay.topInHost();
            float dragBottom = dragOverlay.bottomInHost();
            View next = currentIndex < listContainer.getChildCount() - 1
                    ? listContainer.getChildAt(currentIndex + 1)
                    : null;
            if (next != null && dragBottom > next.getTop() + next.getHeight() * 0.6f) {
                moveRowAcross(currentIndex, currentIndex + 1);
                return;
            }
            View previous = currentIndex > 0
                    ? listContainer.getChildAt(currentIndex - 1)
                    : null;
            if (previous != null && dragTop < previous.getTop() + previous.getHeight() * 0.4f) {
                moveRowAcross(currentIndex, currentIndex - 1);
            }
        }

        private void moveRowAcross(int currentIndex, int siblingIndex) {
            ArrayList<Item> currentItems = activeItems();
            if (listContainer == null
                    || currentIndex < 0
                    || siblingIndex < 0
                    || currentIndex >= listContainer.getChildCount()
                    || siblingIndex >= listContainer.getChildCount()
                    || currentIndex >= currentItems.size()
                    || siblingIndex >= currentItems.size()) {
                return;
            }
            View sibling = listContainer.getChildAt(siblingIndex);
            if (sibling == null) {
                return;
            }
            List<GboardSymbolFooterOrderReorderAnimator.RowPosition> previousPositions =
                    reorderAnimator.capture(
                            listContainer,
                            draggingRow != null ? draggingRow.root : null);
            listContainer.removeViewAt(siblingIndex);
            listContainer.addView(sibling, currentIndex);
            Collections.swap(currentItems, currentIndex, siblingIndex);
            Collections.swap(rowBindings, currentIndex, siblingIndex);
            updateRowIndicesAndSpacing();
            reorderAnimator.animateToNewLayout(
                    listContainer,
                    previousPositions,
                    draggingRow != null ? draggingRow.root : null);
        }

        private void updateRowIndicesAndSpacing() {
            if (listContainer == null) {
                return;
            }
            for (int index = 0; index < listContainer.getChildCount(); index++) {
                View child = listContainer.getChildAt(index);
                ViewGroup.LayoutParams rawParams = child != null ? child.getLayoutParams() : null;
                if (rawParams instanceof LinearLayout.LayoutParams params) {
                    params.topMargin = index > 0 ? dp(8) : 0;
                    child.setLayoutParams(params);
                }
                if (index < rowBindings.size()) {
                    rowBindings.get(index).indexView.setText("#" + (index + 1));
                }
            }
        }

        private void maybeAutoScroll(float rawY) {
            if (scrollView == null) {
                return;
            }
            int[] location = new int[2];
            scrollView.getLocationOnScreen(location);
            int top = location[1];
            int bottom = top + scrollView.getHeight();
            int threshold = dp(56);
            int step = dp(16);
            if (rawY < top + threshold) {
                scrollView.smoothScrollBy(0, -step);
            } else if (rawY > bottom - threshold) {
                scrollView.smoothScrollBy(0, step);
            }
        }

        private GradientDrawable buildCardBackground() {
            GradientDrawable drawable = new GradientDrawable();
            drawable.setColor(isNightMode() ? Color.parseColor("#FF1D2126") : Color.WHITE);
            drawable.setCornerRadius(dp(16));
            drawable.setStroke(dp(1), isNightMode() ? 0x26E2E2E6 : 0x1F44474E);
            return drawable;
        }

        private Drawable buildPillRipple(int fillColor, int strokeColor, int strokeWidthPx,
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

        private int resolveColor(int attr, int fallback) {
            TypedValue typedValue = new TypedValue();
            if (activity.getTheme().resolveAttribute(attr, typedValue, true)) {
                if (typedValue.type >= TypedValue.TYPE_FIRST_COLOR_INT
                        && typedValue.type <= TypedValue.TYPE_LAST_COLOR_INT) {
                    return typedValue.data;
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    try {
                        return activity.getColor(typedValue.resourceId);
                    } catch (Throwable ignored) {
                        return fallback;
                    }
                }
            }
            return fallback;
        }

        private boolean isNightMode() {
            int nightModeFlags = activity.getResources().getConfiguration().uiMode
                    & android.content.res.Configuration.UI_MODE_NIGHT_MASK;
            return nightModeFlags == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        }

        private int dp(int value) {
            return Math.round(value * activity.getResources().getDisplayMetrics().density);
        }

        private final class HandleTouchListener implements View.OnTouchListener {
            private final RowBinding rowBinding;
            private float downRawX;
            private float downRawY;

            HandleTouchListener(RowBinding rowBinding) {
                this.rowBinding = rowBinding;
            }

            @Override
            public boolean onTouch(View view, MotionEvent event) {
                if (view == null || event == null) {
                    return false;
                }
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downRawX = event.getRawX();
                        downRawY = event.getRawY();
                        if (draggingRow != null) {
                            return false;
                        }
                        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                        startDrag(rowBinding, downRawY);
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        if (draggingRow == rowBinding) {
                            updateDrag(event.getRawY());
                            return true;
                        }
                        return Math.abs(event.getRawX() - downRawX) <= touchSlop
                                && Math.abs(event.getRawY() - downRawY) <= touchSlop;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        if (draggingRow == rowBinding) {
                            finishDrag(true);
                            return true;
                        }
                        return false;
                    default:
                        return false;
                }
            }
        }
    }

    private static final class RowBinding {
        final LinearLayout root;
        final TextView indexView;
        final Item item;

        RowBinding(LinearLayout root, TextView indexView, Item item) {
            this.root = root;
            this.indexView = indexView;
            this.item = item;
        }
    }
}
