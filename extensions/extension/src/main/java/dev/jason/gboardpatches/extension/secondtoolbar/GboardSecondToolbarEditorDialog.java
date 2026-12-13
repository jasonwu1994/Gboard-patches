package dev.jason.gboardpatches.extension.secondtoolbar;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Icon;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import dev.jason.gboardpatches.extension.R;
import dev.jason.gboardpatches.extension.editingaccesspoints.GboardEditingAccessPointIcons;
import dev.jason.gboardpatches.extension.secondtoolbar.GboardSecondToolbarConfig.CatalogEntry;
import dev.jason.gboardpatches.extension.settings.GboardPatchesIcons;
import dev.jason.gboardpatches.extension.settings.GboardSettingsText;
import dev.jason.gboardpatches.extension.symbolfooter.GboardSymbolFooterOrderDragOverlay;
import dev.jason.gboardpatches.extension.symbolfooter.GboardSymbolFooterOrderReorderAnimator;
import dev.jason.gboardpatches.extension.toprowswipe.GboardSnippetToolbarIcons;
import dev.jason.gboardpatches.extension.toprowswipe.GboardTopRowPanelIcon;
import dev.jason.gboardpatches.extension.toprowswipe.GboardTopRowSwipeSettings;

/**
 * Self-contained visual editor dialog displaying all Gboard toolbar buttons discovered from
 * Gboard's live AccessPoint registry, letting users add, remove, and drag-reorder buttons for the
 * persistent Second Toolbar Row.
 */
final class GboardSecondToolbarEditorDialog {
    private static final String GBOARD_PACKAGE = "com.google.android.inputmethod.latin";
    private static final String CUSTOM_TOP_ROW_PANEL_TOKEN = "custom_top_row_panel";

    interface SaveCallback {
        void onSave(List<String> selectedTokens);
    }

    private GboardSecondToolbarEditorDialog() {
    }

    static void show(
            Activity activity,
            List<String> initialSelectedTokens,
            List<CatalogEntry> discoveredCatalog,
            SaveCallback callback) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) {
            return;
        }
        EditorController controller = new EditorController(
                activity, initialSelectedTokens, discoveredCatalog);

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(GboardSettingsText.get(
                        activity, R.string.gboard_patches_second_toolbar_edit_buttons_title))
                .setView(controller.buildRootView())
                .setPositiveButton(
                        GboardSettingsText.get(activity, R.string.gboard_patches_dialog_save),
                        GboardSecondToolbarUiSafety.dialogClick("GboardSecondToolbarEditorDialog setPositiveButton", (d, which) -> {
                            if (callback != null) {
                                callback.onSave(controller.currentSelectedTokens());
                            }
                        }))
                .setNeutralButton(
                        GboardSettingsText.get(
                                activity, R.string.gboard_patches_second_toolbar_editor_reset),
                        null)
                .setNegativeButton(
                        GboardSettingsText.get(activity, R.string.gboard_patches_dialog_cancel),
                        null)
                .create();
        dialog.setOnShowListener(GboardSecondToolbarUiSafety.show("GboardSecondToolbarEditorDialog setOnShowListener", ignored -> {
            View resetButton = dialog.getButton(AlertDialog.BUTTON_NEUTRAL);
            if (resetButton != null) {
                resetButton.setOnClickListener(GboardSecondToolbarUiSafety.click("GboardSecondToolbarEditorDialog setOnClickListener", v -> controller.resetToDefault()));
            }
        }));
        dialog.setOnDismissListener(GboardSecondToolbarUiSafety.dismiss("GboardSecondToolbarEditorDialog setOnDismissListener", ignored -> controller.release()));
        dialog.show();
    }

    static Drawable resolveIcon(
            Context context,
            Resources gboardResources,
            CatalogEntry entry,
            String token,
            int tintColor) {
        return resolveIcon(context, gboardResources, entry, token, tintColor, null);
    }

    static Drawable resolveIcon(
            Context context,
            Resources gboardResources,
            CatalogEntry entry,
            String token,
            int tintColor,
            Map<String, GboardTopRowSwipeSettings.SlotText> customActionsById) {
        if (token != null && GboardEditingAccessPointIcons.hasIcon(token)) {
            try {
                Icon customIcon = GboardEditingAccessPointIcons.createIcon(context, token);
                if (customIcon != null) {
                    Drawable loaded = customIcon.loadDrawable(context);
                    if (loaded != null) {
                        return loaded.mutate();
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        if (CUSTOM_TOP_ROW_PANEL_TOKEN.equals(token)) {
            try {
                Icon panelIcon = GboardTopRowPanelIcon.createIcon(context);
                if (panelIcon != null) {
                    Drawable loaded = panelIcon.loadDrawable(context);
                    if (loaded != null) {
                        return loaded.mutate();
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        if (GboardSnippetToolbarIcons.isActionToken(token)) {
            try {
                String actionId = GboardSnippetToolbarIcons.actionIdFromToken(token);
                String iconPreset = GboardSnippetToolbarIcons.ICON_AUTO;
                String customBadge = "";
                String displayText = entry != null && entry.label != null ? entry.label : "";
                boolean isJs = false;
                if (actionId != null) {
                    GboardTopRowSwipeSettings.SlotText action = customActionsById != null
                            ? customActionsById.get(actionId)
                            : findCustomAction(context, actionId);
                    if (action != null) {
                        iconPreset = action.toolbarIcon;
                        customBadge = action.toolbarLabel;
                        displayText = action.displayText;
                        isJs = action.isJavaScript;
                    }
                }
                Icon actionIcon = GboardSnippetToolbarIcons.createIcon(
                        context, iconPreset, customBadge, displayText, isJs);
                if (actionIcon != null) {
                    Drawable loaded = actionIcon.loadDrawable(context);
                    if (loaded != null) {
                        return loaded.mutate();
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        if (GboardSecondToolbarConfig.TOOLBAR_TOGGLE_TOKEN.equals(token)) {
            try {
                Icon toggleIcon = GboardSecondToolbarToggleIcon.createIcon(context);
                if (toggleIcon != null) {
                    Drawable loaded = toggleIcon.loadDrawable(context);
                    if (loaded != null) {
                        return loaded.mutate();
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        if (entry != null && gboardResources != null) {
            if (!entry.iconResName.isEmpty()
                    && !"0_resource_name_obfuscated".equals(entry.iconResName)) {
                try {
                    int resolvedId = gboardResources.getIdentifier(
                            entry.iconResName, "drawable", context.getPackageName());
                    if (resolvedId == 0) {
                        resolvedId = gboardResources.getIdentifier(
                                entry.iconResName, "drawable", GBOARD_PACKAGE);
                    }
                    if (resolvedId != 0) {
                        Drawable loaded = gboardResources.getDrawable(resolvedId, null);
                        if (loaded != null) {
                            return loaded.mutate();
                        }
                    }
                } catch (Throwable ignored) {
                }
            }
            if (entry.iconResId != 0) {
                try {
                    Drawable loaded = gboardResources.getDrawable(entry.iconResId, null);
                    if (loaded != null) {
                        return loaded.mutate();
                    }
                } catch (Throwable ignored) {
                }
            }
        }
        int fallbackIcon = fallbackIconIdForToken(token);
        float density = context.getResources().getDisplayMetrics().density;
        return GboardPatchesIcons.create(fallbackIcon, tintColor, density);
    }

    private static int fallbackIconIdForToken(String token) {
        if (token == null) {
            return GboardPatchesIcons.KEYBOARD_FILLED;
        }
        return switch (token) {
            case CUSTOM_TOP_ROW_PANEL_TOKEN -> GboardPatchesIcons.BOLT;
            case GboardSecondToolbarConfig.PIN_TOKEN -> GboardPatchesIcons.PIN_FILLED;
            case "clipboard" -> GboardPatchesIcons.CLIPBOARD;
            case "translate" -> GboardPatchesIcons.TRANSLATE;
            case "settings" -> GboardPatchesIcons.SETTINGS;
            case "theme_setting" -> GboardPatchesIcons.PALETTE;
            case "web_search" -> GboardPatchesIcons.SEARCH;
            case "manual_incognito" -> GboardPatchesIcons.PERSON;
            default -> GboardPatchesIcons.KEYBOARD_FILLED;
        };
    }

    static String resolveLabel(
            Context context,
            Resources localizedGboardResources,
            CatalogEntry entry,
            String token) {
        return resolveLabel(context, localizedGboardResources, entry, token, null);
    }

    static String resolveLabel(
            Context context,
            Resources localizedGboardResources,
            CatalogEntry entry,
            String token,
            Map<String, GboardTopRowSwipeSettings.SlotText> customActionsById) {
        if (GboardSnippetToolbarIcons.isActionToken(token)) {
            try {
                String actionId = GboardSnippetToolbarIcons.actionIdFromToken(token);
                if (actionId != null) {
                    GboardTopRowSwipeSettings.SlotText action = customActionsById != null
                            ? customActionsById.get(actionId)
                            : findCustomAction(context, actionId);
                    if (action != null && action.displayText != null
                            && !action.displayText.trim().isEmpty()) {
                        return action.displayText.trim();
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        int patchesLabelResId = patchesLabelResIdForToken(token);
        if (patchesLabelResId != 0 && context != null) {
            try {
                String localized = GboardSettingsText.get(context, patchesLabelResId);
                if (localized != null && !localized.trim().isEmpty()) {
                    return localized.trim();
                }
            } catch (Throwable ignored) {
            }
        }
        if (entry != null && entry.labelResId != 0 && localizedGboardResources != null) {
            try {
                String localized = localizedGboardResources.getString(entry.labelResId);
                if (localized != null && !localized.trim().isEmpty()) {
                    return localized.trim();
                }
            } catch (Throwable ignored) {
            }
        }
        if (entry != null && !entry.label.isEmpty()) {
            return entry.label;
        }
        return token != null ? token : "";
    }

    private static int patchesLabelResIdForToken(String token) {
        if (token == null) {
            return 0;
        }
        return switch (token) {
            case CUSTOM_TOP_ROW_PANEL_TOKEN -> R.string.gboard_patches_top_row_ap_label;
            case GboardSecondToolbarConfig.TOOLBAR_TOGGLE_TOKEN ->
                    R.string.gboard_patches_second_toolbar_title;
            case GboardSecondToolbarConfig.PIN_TOKEN ->
                    R.string.gboard_patches_second_toolbar_pin_label;
            case "web_search" -> R.string.gboard_patches_floating_web_search_ap_label;
            case "manual_incognito" -> R.string.gboard_patches_manual_incognito_ap_label;
            case "text_edit_select_all" -> R.string.gboard_edit_ap_label_select_all;
            case "text_edit_copy" -> R.string.gboard_edit_ap_label_copy;
            case "text_edit_cut" -> R.string.gboard_edit_ap_label_cut;
            case "text_edit_paste" -> R.string.gboard_edit_ap_label_paste;
            case "text_edit_paste_plain_text" -> R.string.gboard_edit_ap_label_paste_plain_text;
            case "text_edit_forward_delete" -> R.string.gboard_edit_ap_label_forward_delete;
            case "text_edit_home" -> R.string.gboard_edit_ap_label_home;
            case "text_edit_end" -> R.string.gboard_edit_ap_label_end;
            case "text_edit_tab" -> R.string.gboard_edit_ap_label_tab;
            case "text_edit_arrow_left" -> R.string.gboard_edit_ap_label_arrow_left;
            case "text_edit_arrow_right" -> R.string.gboard_edit_ap_label_arrow_right;
            case "text_edit_arrow_up" -> R.string.gboard_edit_ap_label_arrow_up;
            case "text_edit_arrow_down" -> R.string.gboard_edit_ap_label_arrow_down;
            default -> 0;
        };
    }

    static Resources resolveGboardResources(Context context) {
        if (context == null) {
            return null;
        }
        try {
            String languageTag = GboardSettingsText.languageTag(context);
            if (languageTag != null && !languageTag.isEmpty()) {
                Configuration config = new Configuration(
                        context.getResources().getConfiguration());
                config.setLocale(Locale.forLanguageTag(languageTag));
                return context.createConfigurationContext(config).getResources();
            }
            return context.getResources();
        } catch (Throwable ignored) {
            try {
                return context.getResources();
            } catch (Throwable ignoredAgain) {
                return null;
            }
        }
    }

    private static GboardTopRowSwipeSettings.SlotText findCustomAction(
            Context context,
            String actionId) {
        if (context == null || actionId == null) {
            return null;
        }
        try {
            List<GboardTopRowSwipeSettings.SlotText> actions =
                    GboardTopRowSwipeSettings.readActions(
                            GboardTopRowSwipeSettings.preferences(context));
            if (actions != null) {
                for (GboardTopRowSwipeSettings.SlotText action : actions) {
                    if (action != null && actionId.equals(action.id)) {
                        return action;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static Map<String, GboardTopRowSwipeSettings.SlotText> loadCustomActionsById(
            Context context) {
        Map<String, GboardTopRowSwipeSettings.SlotText> map = new LinkedHashMap<>();
        if (context == null) {
            return map;
        }
        try {
            List<GboardTopRowSwipeSettings.SlotText> actions =
                    GboardTopRowSwipeSettings.readActions(
                            GboardTopRowSwipeSettings.preferences(context));
            if (actions != null) {
                for (GboardTopRowSwipeSettings.SlotText action : actions) {
                    if (action != null && action.id != null && !action.id.isEmpty()) {
                        map.put(action.id, action);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return map;
    }

    private static final class EditorController {
        private final Activity activity;
        private final Palette palette;
        private final Resources gboardResources;
        private final Map<String, GboardTopRowSwipeSettings.SlotText> customActionsById;
        private final Map<String, CatalogEntry> catalogByToken = new LinkedHashMap<>();
        private final Map<String, Drawable> iconCache = new LinkedHashMap<>();
        private final List<String> workingTokens = new ArrayList<>();
        private final GboardSymbolFooterOrderReorderAnimator reorderAnimator =
                new GboardSymbolFooterOrderReorderAnimator();
        private final int[] scratchLocation = new int[2];
        private final int touchSlop;

        private ScrollView scrollView;
        private TextView selectedHeaderView;
        private TextView selectedEmptyHintView;
        private LinearLayout selectedListContainer;
        private LinearLayout availableListContainer;
        private GboardSymbolFooterOrderDragOverlay dragOverlay;
        private GboardSymbolFooterOrderDragOverlay snappingOverlay;
        private View draggingRow;

        EditorController(
                Activity activity,
                List<String> initialSelectedTokens,
                List<CatalogEntry> discoveredCatalog) {
            this.activity = activity;
            this.palette = Palette.from(activity);
            this.gboardResources = resolveGboardResources(activity);
            this.customActionsById = loadCustomActionsById(activity);
            this.touchSlop = ViewConfiguration.get(activity).getScaledTouchSlop();

            if (discoveredCatalog != null) {
                for (CatalogEntry entry : discoveredCatalog) {
                    if (entry != null
                            && !entry.token.isEmpty()
                            && !GboardSecondToolbarConfig.TOOLBAR_TOGGLE_TOKEN.equals(entry.token)) {
                        catalogByToken.put(entry.token, entry);
                    }
                }
            }
            if (!catalogByToken.isEmpty()) {
                // Row-only pin button: not a Gboard toolbar button, so the catalog never lists it.
                catalogByToken.put(
                        GboardSecondToolbarConfig.PIN_TOKEN,
                        new CatalogEntry(GboardSecondToolbarConfig.PIN_TOKEN, "", 0, ""));
            }
            if (initialSelectedTokens != null) {
                for (String token : initialSelectedTokens) {
                    if (token != null && !token.trim().isEmpty()
                            && !workingTokens.contains(token.trim())) {
                        workingTokens.add(token.trim());
                    }
                }
            }
        }

        View buildRootView() {
            LinearLayout root = new LinearLayout(activity);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setPadding(dp(16), dp(8), dp(16), dp(8));

            scrollView = new ScrollView(activity);
            scrollView.setClipToPadding(false);
            LinearLayout content = new LinearLayout(activity);
            content.setOrientation(LinearLayout.VERTICAL);
            content.setClipChildren(false);
            content.setClipToPadding(false);

            selectedHeaderView = sectionHeader("");
            content.addView(selectedHeaderView);

            selectedEmptyHintView = hintText(GboardSettingsText.get(
                    activity, R.string.gboard_patches_second_toolbar_editor_selected_empty));
            content.addView(selectedEmptyHintView);

            selectedListContainer = new LinearLayout(activity);
            selectedListContainer.setOrientation(LinearLayout.VERTICAL);
            selectedListContainer.setClipChildren(false);
            selectedListContainer.setClipToPadding(false);
            content.addView(
                    selectedListContainer,
                    new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT));

            content.addView(sectionHeader(GboardSettingsText.get(
                    activity, R.string.gboard_patches_second_toolbar_editor_available_header)));

            availableListContainer = new LinearLayout(activity);
            availableListContainer.setOrientation(LinearLayout.VERTICAL);
            content.addView(
                    availableListContainer,
                    new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT));

            scrollView.addView(
                    content,
                    new ScrollView.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT));
            root.addView(
                    scrollView,
                    new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT));

            renderAll();
            return root;
        }

        List<String> currentSelectedTokens() {
            return new ArrayList<>(workingTokens);
        }

        void resetToDefault() {
            finishDrag(false);
            reorderAnimator.cancel(selectedListContainer);
            workingTokens.clear();
            workingTokens.addAll(GboardSecondToolbarConfig.defaultTokens());
            renderAll();
        }

        void release() {
            cancelSnappingOverlay();
            finishDrag(false);
            reorderAnimator.cancel(selectedListContainer);
            iconCache.clear();
        }

        private Drawable cachedIcon(CatalogEntry entry, String token) {
            Drawable cached = iconCache.get(token);
            if (cached == null) {
                cached = resolveIcon(
                        activity, gboardResources, entry, token, palette.iconTint,
                        customActionsById);
                if (cached != null) {
                    iconCache.put(token, cached);
                }
            }
            if (cached == null) {
                return null;
            }
            Drawable.ConstantState state = cached.getConstantState();
            return state != null ? state.newDrawable(activity.getResources()).mutate() : cached;
        }

        private void cancelSnappingOverlay() {
            GboardSymbolFooterOrderDragOverlay activeSnap = snappingOverlay;
            snappingOverlay = null;
            if (activeSnap != null) {
                activeSnap.remove();
            }
        }

        private void renderAll() {
            cancelSnappingOverlay();
            finishDrag(false);
            reorderAnimator.cancel(selectedListContainer);

            selectedHeaderView.setText(GboardSettingsText.get(
                    activity, R.string.gboard_patches_second_toolbar_editor_selected_header)
                    + " (" + workingTokens.size() + ")");

            selectedListContainer.removeAllViews();
            if (workingTokens.isEmpty()) {
                selectedEmptyHintView.setVisibility(View.VISIBLE);
                selectedListContainer.setVisibility(View.GONE);
            } else {
                selectedEmptyHintView.setVisibility(View.GONE);
                selectedListContainer.setVisibility(View.VISIBLE);
                boolean draggable = workingTokens.size() > 1;
                for (String token : workingTokens) {
                    CatalogEntry entry = catalogByToken.get(token);
                    String label = resolveLabel(
                            activity, gboardResources, entry, token, customActionsById);
                    Drawable icon = cachedIcon(entry, token);
                    selectedListContainer.addView(
                            buildSelectedRow(icon, label, token, draggable));
                }
            }

            availableListContainer.removeAllViews();
            if (catalogByToken.isEmpty()) {
                availableListContainer.addView(hintText(GboardSettingsText.get(
                        activity, R.string.gboard_patches_second_toolbar_editor_catalog_empty)));
            } else {
                List<CatalogEntry> availableEntries = new ArrayList<>();
                for (CatalogEntry entry : catalogByToken.values()) {
                    if (!workingTokens.contains(entry.token)) {
                        availableEntries.add(entry);
                    }
                }
                availableEntries.sort(Comparator.comparing(
                        entry -> resolveLabel(
                                activity, gboardResources, entry, entry.token, customActionsById),
                        String.CASE_INSENSITIVE_ORDER));
                boolean canAddMore =
                        workingTokens.size() < GboardSecondToolbarConfig.MAX_SELECTED_TOKENS;
                for (CatalogEntry entry : availableEntries) {
                    String label = resolveLabel(
                            activity, gboardResources, entry, entry.token, customActionsById);
                    Drawable icon = cachedIcon(entry, entry.token);
                    availableListContainer.addView(buildAvailableRow(
                            icon,
                            label,
                            entry.token,
                            canAddMore,
                            () -> {
                                if (workingTokens.size()
                                        < GboardSecondToolbarConfig.MAX_SELECTED_TOKENS
                                        && !workingTokens.contains(entry.token)) {
                                    workingTokens.add(entry.token);
                                    renderAll();
                                }
                            }));
                }
                if (availableEntries.isEmpty()) {
                    availableListContainer.addView(hintText(GboardSettingsText.get(
                            activity, R.string.gboard_patches_second_toolbar_editor_all_added)));
                }
            }
        }

        private View buildSelectedRow(
                Drawable icon,
                String label,
                String token,
                boolean draggable) {
            LinearLayout row = baseRowContainer(true);
            row.setPadding(dp(6), dp(8), dp(8), dp(8));

            TextView handleView = new TextView(activity);
            handleView.setText("\u2630");
            handleView.setGravity(Gravity.CENTER);
            handleView.setTextColor(palette.secondaryText);
            handleView.setAlpha(draggable ? 1f : 0.35f);
            handleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f);
            handleView.setTypeface(Typeface.DEFAULT_BOLD);
            handleView.setMinWidth(dp(36));
            handleView.setMinHeight(dp(36));
            LinearLayout.LayoutParams handleParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            handleParams.setMarginEnd(dp(4));
            row.addView(handleView, handleParams);

            row.addView(buildIconView(icon));
            row.addView(
                    buildTextColumn(label, token),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(buildActionChip("✕", true, () -> {
                if (workingTokens.remove(token)) {
                    renderAll();
                }
            }));

            if (draggable) {
                handleView.setOnTouchListener(GboardSecondToolbarUiSafety.touch("GboardSecondToolbarEditorDialog setOnTouchListener", new HandleTouchListener(row)));
            }
            return row;
        }

        private View buildAvailableRow(
                Drawable icon,
                String label,
                String token,
                boolean canAdd,
                Runnable onAdd) {
            LinearLayout row = baseRowContainer(false);
            row.setClickable(canAdd);
            if (canAdd) {
                row.setOnClickListener(GboardSecondToolbarUiSafety.click("GboardSecondToolbarEditorDialog setOnClickListener", v -> onAdd.run()));
            }
            row.addView(buildIconView(icon));
            row.addView(
                    buildTextColumn(label, token),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(buildActionChip("＋", canAdd, onAdd));
            return row;
        }

        private LinearLayout baseRowContainer(boolean selected) {
            LinearLayout row = new LinearLayout(activity);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(10), dp(8), dp(8), dp(8));
            row.setBackground(rippleBox(
                    selected ? palette.selectedRowBg : palette.availableRowBg,
                    palette.rowStroke,
                    dp(1),
                    dp(12),
                    palette.ripple));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            params.bottomMargin = dp(6);
            row.setLayoutParams(params);
            return row;
        }

        private View buildIconView(Drawable icon) {
            ImageView view = new ImageView(activity);
            view.setScaleType(ImageView.ScaleType.FIT_CENTER);
            if (icon != null) {
                Drawable copy = icon.mutate();
                copy.setColorFilter(palette.iconTint, PorterDuff.Mode.SRC_IN);
                view.setImageDrawable(copy);
            }
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(22), dp(22));
            params.setMarginEnd(dp(10));
            view.setLayoutParams(params);
            return view;
        }

        private View buildTextColumn(String label, String token) {
            LinearLayout col = new LinearLayout(activity);
            col.setOrientation(LinearLayout.VERTICAL);

            TextView title = new TextView(activity);
            title.setText(label);
            title.setSingleLine(true);
            title.setEllipsize(TextUtils.TruncateAt.END);
            title.setTextColor(palette.primaryText);
            title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
            title.setTypeface(Typeface.DEFAULT_BOLD);
            col.addView(title);

            if (!label.equals(token)) {
                TextView sub = new TextView(activity);
                sub.setText(token);
                sub.setSingleLine(true);
                sub.setEllipsize(TextUtils.TruncateAt.END);
                sub.setTextColor(palette.secondaryText);
                sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
                col.addView(sub);
            }
            return col;
        }

        private View buildActionChip(String symbol, boolean enabled, Runnable action) {
            TextView btn = new TextView(activity);
            btn.setText(symbol);
            btn.setGravity(Gravity.CENTER);
            btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
            btn.setTypeface(Typeface.DEFAULT_BOLD);
            btn.setTextColor(enabled ? palette.accent : palette.disabledText);
            btn.setEnabled(enabled);
            btn.setClickable(enabled);
            btn.setBackground(rippleBox(
                    Color.TRANSPARENT, Color.TRANSPARENT, 0, dp(8), palette.ripple));
            if (enabled && action != null) {
                btn.setOnClickListener(GboardSecondToolbarUiSafety.click("GboardSecondToolbarEditorDialog setOnClickListener", v -> action.run()));
            }
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(32), dp(32));
            params.setMarginStart(dp(2));
            btn.setLayoutParams(params);
            return btn;
        }

        private TextView sectionHeader(String text) {
            TextView view = new TextView(activity);
            view.setText(text);
            view.setTextColor(palette.accent);
            view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
            view.setTypeface(Typeface.DEFAULT_BOLD);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            params.topMargin = dp(10);
            params.bottomMargin = dp(6);
            view.setLayoutParams(params);
            return view;
        }

        private TextView hintText(String text) {
            TextView view = new TextView(activity);
            view.setText(text);
            view.setTextColor(palette.secondaryText);
            view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
            view.setPadding(dp(4), dp(4), dp(4), dp(8));
            return view;
        }

        private void startDrag(View rowView, float rawY) {
            if (rowView == null || selectedListContainer == null
                    || rowView.getParent() != selectedListContainer) {
                return;
            }
            cancelSnappingOverlay();
            GboardSymbolFooterOrderDragOverlay overlay =
                    GboardSymbolFooterOrderDragOverlay.attach(
                            selectedListContainer,
                            rowView,
                            rawY);
            if (overlay == null) {
                return;
            }
            draggingRow = rowView;
            dragOverlay = overlay;
            rowView.setAlpha(0f);
            selectedListContainer.requestDisallowInterceptTouchEvent(true);
            if (scrollView != null) {
                scrollView.requestDisallowInterceptTouchEvent(true);
            }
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
            View finishedRow = draggingRow;
            GboardSymbolFooterOrderDragOverlay finishedOverlay = dragOverlay;
            draggingRow = null;
            dragOverlay = null;
            if (selectedListContainer != null) {
                selectedListContainer.requestDisallowInterceptTouchEvent(false);
            }
            if (scrollView != null) {
                scrollView.requestDisallowInterceptTouchEvent(false);
            }
            Runnable endAction = () -> {
                if (snappingOverlay == finishedOverlay) {
                    snappingOverlay = null;
                }
                if (finishedRow != draggingRow) {
                    finishedRow.setAlpha(1f);
                }
            };
            if (!animateOverlay || finishedOverlay == null) {
                if (finishedOverlay != null) {
                    finishedOverlay.remove();
                }
                endAction.run();
                return;
            }
            snappingOverlay = finishedOverlay;
            finishedOverlay.animateTo(finishedRow, endAction);
        }

        private void maybeMoveDraggedRow() {
            if (draggingRow == null || dragOverlay == null || selectedListContainer == null) {
                return;
            }
            int currentIndex = selectedListContainer.indexOfChild(draggingRow);
            if (currentIndex < 0) {
                return;
            }
            float dragTop = dragOverlay.topInHost();
            float dragBottom = dragOverlay.bottomInHost();
            View next = currentIndex < selectedListContainer.getChildCount() - 1
                    ? selectedListContainer.getChildAt(currentIndex + 1)
                    : null;
            if (next != null && dragBottom > next.getTop() + next.getHeight() * 0.6f) {
                moveRowAcross(currentIndex, currentIndex + 1);
                return;
            }
            View previous = currentIndex > 0
                    ? selectedListContainer.getChildAt(currentIndex - 1)
                    : null;
            if (previous != null && dragTop < previous.getTop() + previous.getHeight() * 0.4f) {
                moveRowAcross(currentIndex, currentIndex - 1);
            }
        }

        private void moveRowAcross(int currentIndex, int siblingIndex) {
            if (selectedListContainer == null
                    || currentIndex < 0
                    || siblingIndex < 0
                    || currentIndex >= selectedListContainer.getChildCount()
                    || siblingIndex >= selectedListContainer.getChildCount()
                    || currentIndex >= workingTokens.size()
                    || siblingIndex >= workingTokens.size()) {
                return;
            }
            View sibling = selectedListContainer.getChildAt(siblingIndex);
            if (sibling == null) {
                return;
            }
            List<GboardSymbolFooterOrderReorderAnimator.RowPosition> previousPositions =
                    reorderAnimator.capture(selectedListContainer, draggingRow);
            selectedListContainer.removeViewAt(siblingIndex);
            selectedListContainer.addView(sibling, currentIndex);
            Collections.swap(workingTokens, currentIndex, siblingIndex);
            reorderAnimator.animateToNewLayout(
                    selectedListContainer, previousPositions, draggingRow);
        }

        private void maybeAutoScroll(float rawY) {
            if (scrollView == null) {
                return;
            }
            scrollView.getLocationOnScreen(scratchLocation);
            int top = scratchLocation[1];
            int bottom = top + scrollView.getHeight();
            int threshold = dp(56);
            int step = dp(16);
            if (rawY < top + threshold) {
                scrollView.smoothScrollBy(0, -step);
            } else if (rawY > bottom - threshold) {
                scrollView.smoothScrollBy(0, step);
            }
        }

        private int dp(int value) {
            return Math.round(TypedValue.applyDimension(
                    TypedValue.COMPLEX_UNIT_DIP,
                    value,
                    activity.getResources().getDisplayMetrics()));
        }

        private final class HandleTouchListener implements View.OnTouchListener {
            private final View rowView;
            private float downRawX;
            private float downRawY;

            HandleTouchListener(View rowView) {
                this.rowView = rowView;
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
                        startDrag(rowView, downRawY);
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        if (draggingRow == rowView) {
                            updateDrag(event.getRawY());
                            return true;
                        }
                        return Math.abs(event.getRawX() - downRawX) <= touchSlop
                                && Math.abs(event.getRawY() - downRawY) <= touchSlop;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        if (draggingRow == rowView) {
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

    private static Drawable rippleBox(
            int fillColor, int strokeColor, int strokeWidthPx, int radiusPx, int rippleColor) {
        GradientDrawable content = new GradientDrawable();
        content.setShape(GradientDrawable.RECTANGLE);
        content.setColor(fillColor);
        content.setCornerRadius(radiusPx);
        if (strokeWidthPx > 0 && strokeColor != Color.TRANSPARENT) {
            content.setStroke(strokeWidthPx, strokeColor);
        }
        GradientDrawable mask = new GradientDrawable();
        mask.setShape(GradientDrawable.RECTANGLE);
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(radiusPx);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask);
    }

    private static final class Palette {
        final int selectedRowBg;
        final int availableRowBg;
        final int rowStroke;
        final int primaryText;
        final int secondaryText;
        final int disabledText;
        final int iconTint;
        final int accent;
        final int ripple;

        private Palette(
                int selectedRowBg,
                int availableRowBg,
                int rowStroke,
                int primaryText,
                int secondaryText,
                int disabledText,
                int iconTint,
                int accent,
                int ripple) {
            this.selectedRowBg = selectedRowBg;
            this.availableRowBg = availableRowBg;
            this.rowStroke = rowStroke;
            this.primaryText = primaryText;
            this.secondaryText = secondaryText;
            this.disabledText = disabledText;
            this.iconTint = iconTint;
            this.accent = accent;
            this.ripple = ripple;
        }

        static Palette from(Context context) {
            boolean night = (context.getResources().getConfiguration().uiMode
                    & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
            if (night) {
                return new Palette(
                        0xFF253040,
                        0xFF23262B,
                        0xFF393E46,
                        0xFFF5F7FA,
                        0xFFAEB5BF,
                        0xFF5A616B,
                        0xFFE3E3E3,
                        0xFF8AB4F8,
                        0x33FFFFFF);
            }
            return new Palette(
                    0xFFEEF4FD,
                    0xFFFFFFFF,
                    0xFFDADCE0,
                    0xFF202124,
                    0xFF5F6368,
                    0xFFBDC1C6,
                    0xFF444746,
                    0xFF1A73E8,
                    0x22000000);
        }
    }
}
