package dev.jason.gboardpatches.extension.toprowswipe;

import dev.jason.gboardpatches.extension.floatingpanel.GboardFloatingPanelHost;
import dev.jason.gboardpatches.extension.floatingpanel.GboardFloatingPanelHost.Palette;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.inputmethodservice.InputMethodService;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import dev.jason.gboardpatches.extension.settings.GboardPatchesIcons;

/**
 * Floating custom-actions panel mounted inside the active IME window's inputArea.
 * Supports unlimited actions, group tabs, configurable column count (1..10),
 * synchronized pin/keep-open state, and direct shortcut to feature settings.
 */
public final class GboardTopRowFloatingPanelRuntime {
    static final String PANEL_TAG = "gboard-custom-actions-panel";
    static final String CARD_TAG = "gboard-custom-actions-card";
    static final String TITLE_VIEW_TAG = "gboard-custom-actions-title";
    static final String GROUP_TABS_SCROLL_TAG = "gboard-custom-actions-group-scroll";
    static final String UNDO_BUTTON_TAG = "gboard-custom-actions-undo";
    static final String PIN_BUTTON_TAG = "gboard-custom-actions-pin";
    static final String SETTINGS_BUTTON_TAG = "gboard-custom-actions-settings";
    static final String CLOSE_BUTTON_TAG = "gboard-custom-actions-close";
    static final String GROUP_TAB_TAG_PREFIX = "gboard-custom-actions-group:";
    static final int COLUMNS_PER_ROW = 5;
    static final String DEFAULT_GROUP_ID = "default";
    private static final int CARD_CORNER_RADIUS_DP = 18;
    private static final int TILE_CORNER_RADIUS_DP = 12;
    private static final int TILE_MIN_HEIGHT_DP = 46;
    private static final int CARD_ELEVATION_DP = 16;

    private static final Object LOCK = new Object();
    private static volatile PanelHost panelHost;
    private static volatile String lastSelectedGroupId = DEFAULT_GROUP_ID;
    private static WeakReference<PanelController> activePanel = new WeakReference<>(null);

    public interface PanelHost {
        PanelState loadPanelState(Context context);

        void executeJavaScriptSlot(
                InputMethodService service,
                Context context,
                int slotIndex,
                SlotEntry slot);

        default void setPanelAutoClose(Context context, boolean autoClose) {
        }

        default void openSettings(Context context) {
        }
    }

    public static final class GroupEntry {
        public final String id;
        public final String label;

        public final int columns;

        public GroupEntry(String id, String label) {
            this(id, label, 0);
        }

        public GroupEntry(String id, String label, int columns) {
            this.columns = columns;
            this.id = id != null && !id.trim().isEmpty() ? id.trim() : DEFAULT_GROUP_ID;
            this.label = label != null ? label.trim() : "";
        }
    }

    public static final class SlotEntry {
        public final int index;
        public final String groupId;
        public final String displayText;
        public final String commitText;
        public final boolean isJavaScript;
        public final String scriptText;
        public final int timeoutMs;
        public final boolean autoUseAllInput;

        public SlotEntry(int index, String displayText, String commitText,
                boolean isJavaScript, String scriptText, int timeoutMs) {
            this(index, DEFAULT_GROUP_ID, displayText, commitText, isJavaScript,
                    scriptText, timeoutMs, false);
        }

        public SlotEntry(int index, String groupId, String displayText, String commitText,
                boolean isJavaScript, String scriptText, int timeoutMs) {
            this(index, groupId, displayText, commitText, isJavaScript, scriptText, timeoutMs,
                    false);
        }

        public SlotEntry(int index, String groupId, String displayText, String commitText,
                boolean isJavaScript, String scriptText, int timeoutMs, boolean autoUseAllInput) {
            this.index = index;
            this.groupId = groupId != null && !groupId.trim().isEmpty()
                    ? groupId.trim() : DEFAULT_GROUP_ID;
            this.displayText = displayText != null ? displayText : "";
            this.commitText = commitText != null ? commitText : "";
            this.isJavaScript = isJavaScript;
            this.scriptText = scriptText != null ? scriptText : "";
            this.timeoutMs = timeoutMs;
            this.autoUseAllInput = isJavaScript && autoUseAllInput;
        }
    }

    public static final class PanelState {
        public final boolean enabled;
        public final boolean autoClose;
        public final int columnsPerRow;
        public final List<GroupEntry> groups;
        public final List<SlotEntry> slots;
        public final String emptyGroupMessage;

        public PanelState(boolean enabled, boolean autoClose, List<SlotEntry> slots) {
            this(enabled, autoClose, COLUMNS_PER_ROW, Collections.emptyList(), slots, "");
        }

        public PanelState(boolean enabled, boolean autoClose, int columnsPerRow,
                List<GroupEntry> groups, List<SlotEntry> slots, String emptyGroupMessage) {
            this.enabled = enabled;
            this.autoClose = autoClose;
            this.columnsPerRow = Math.max(1, Math.min(10, columnsPerRow));
            this.groups = groups == null
                    ? Collections.emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(groups));
            this.slots = slots == null
                    ? Collections.emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(slots));
            this.emptyGroupMessage = emptyGroupMessage != null ? emptyGroupMessage : "";
        }

        public int columnsForGroup(String id) {
            for (GroupEntry group : groups) {
                if (group.id.equals(id) && group.columns >= 1 && group.columns <= 10) {
                    return group.columns;
                }
            }
            return columnsPerRow;
        }
    }

    private GboardTopRowFloatingPanelRuntime() {
    }

    private static volatile Handler mainHandler;

    public static void setPanelHost(PanelHost host) {
        panelHost = host;
    }

    public static InputMethodService activeInputMethodService() {
        return GboardFloatingPanelHost.current().service();
    }

    public static void refreshUndoButton() {
        runSafely(() -> {
            if (Looper.myLooper() == Looper.getMainLooper()) {
                refreshUndoButtonNow();
            } else {
                postToMain(GboardTopRowFloatingPanelRuntime::refreshUndoButtonNow);
            }
        });
    }

    private static void refreshUndoButtonNow() {
        PanelController current;
        synchronized (LOCK) {
            current = activePanel.get();
        }
        if (current != null && current.isAttached()) {
            current.updateUndoButtonVisibility();
        }
    }

    static long currentGeneration() {
        return GboardFloatingPanelHost.current().generation();
    }

    public static void onInputViewStarted(Object receiver) {
        runSafely(() -> GboardFloatingPanelHost.changeSession(receiver));
    }

    public static void onInputWindowHidden() {
        onSessionEnded();
    }

    public static void onSessionEnded() {
        onInputViewStarted(null);
    }

    public static boolean isShowing() {
        PanelController current;
        synchronized (LOCK) {
            current = activePanel.get();
        }
        return current != null && current.isAttached();
    }

    public static boolean toggle(Context context, String panelTitle,
            String closeContentDescription) {
        return toggle(context, panelTitle, closeContentDescription, "Pin", "Settings");
    }

    public static boolean toggle(Context context, String panelTitle,
            String closeContentDescription,
            String pinContentDescription,
            String settingsContentDescription) {
        return toggle(context, panelTitle, closeContentDescription, pinContentDescription,
                settingsContentDescription, "Undo");
    }

    public static boolean toggle(Context context, String panelTitle,
            String closeContentDescription,
            String pinContentDescription,
            String settingsContentDescription,
            String undoContentDescription) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            postToMain(() -> toggleNow(context, panelTitle, closeContentDescription,
                    pinContentDescription, settingsContentDescription, undoContentDescription));
            return true;
        }
        return toggleNow(context, panelTitle, closeContentDescription,
                pinContentDescription, settingsContentDescription, undoContentDescription);
    }

    public static void dismiss() {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            dismissNow();
        } else {
            postToMain(GboardTopRowFloatingPanelRuntime::dismissNow);
        }
    }

    static boolean toggleNow(Context context, String panelTitle,
            String closeContentDescription,
            String pinContentDescription,
            String settingsContentDescription) {
        return toggleNow(context, panelTitle, closeContentDescription, pinContentDescription,
                settingsContentDescription, "Undo");
    }

    static boolean toggleNow(Context context, String panelTitle,
            String closeContentDescription,
            String pinContentDescription,
            String settingsContentDescription,
            String undoContentDescription) {
        try {
            if (isShowing()) {
                dismissNow();
                return true;
            }
            GboardFloatingPanelHost.Session session = GboardFloatingPanelHost.current();
            InputMethodService service = session.service();
            if (!session.valid()) {
                dismissNow();
                return false;
            }
            PanelHost hostBridge = panelHost;
            if (hostBridge == null) {
                return false;
            }
            Context effectiveContext = context != null ? context : service;
            PanelState state = hostBridge.loadPanelState(effectiveContext);
            if (state == null || !state.enabled || state.slots.isEmpty()) {
                return false;
            }
            FrameLayout hostView = GboardFloatingPanelHost.resolveInputAreaHost(service);
            if (hostView == null) {
                return false;
            }
            dismissNow();
            removeTaggedChildren(hostView);

            String safeTitle = panelTitle != null && !panelTitle.isBlank()
                    ? panelTitle : "Snippets & Scripts";
            String safeCloseCd = closeContentDescription != null
                    && !closeContentDescription.isBlank()
                    ? closeContentDescription : "Close";
            String safePinCd = pinContentDescription != null
                    && !pinContentDescription.isBlank()
                    ? pinContentDescription : "Keep open";
            String safeSettingsCd = settingsContentDescription != null
                    && !settingsContentDescription.isBlank()
                    ? settingsContentDescription : "Settings";
            String safeUndoCd = undoContentDescription != null
                    && !undoContentDescription.isBlank()
                    ? undoContentDescription : "Undo";

            PanelController controller = new PanelController(
                    hostView,
                    service,
                    session.editor(),
                    session.generation(),
                    state,
                    safeTitle,
                    safeCloseCd,
                    safePinCd,
                    safeSettingsCd,
                    safeUndoCd,
                    hostBridge);
            controller.show();
            synchronized (LOCK) {
                activePanel = new WeakReference<>(controller);
            }
            return true;
        } catch (Throwable ignored) {
            dismissNow();
            return false;
        }
    }

    private static void dismissNow() {
        PanelController current;
        synchronized (LOCK) {
            current = activePanel.get();
            activePanel.clear();
        }
        if (current != null) current.close();
    }

    private static void removeTaggedChildren(ViewGroup container) {
        if (container == null) {
            return;
        }
        for (int index = container.getChildCount() - 1; index >= 0; index--) {
            View child = container.getChildAt(index);
            if (PANEL_TAG.equals(child.getTag())) {
                container.removeViewAt(index);
            }
        }
    }

    private static void handleSlotClick(
            View clickedView,
            InputMethodService service,
            EditorInfo expectedEditor,
            long expectedGeneration,
            boolean autoCloseNow,
            SlotEntry slot,
            PanelHost hostBridge) {
        try {
            if (!GboardFloatingPanelHost.isCurrent(service, expectedEditor, expectedGeneration)) {
                dismissNow();
                return;
            }
            if (clickedView != null) {
                clickedView.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            }
            if (autoCloseNow) {
                dismissNow();
            }
            if (slot.isJavaScript) {
                Context context = clickedView != null ? clickedView.getContext() : service;
                hostBridge.executeJavaScriptSlot(service, context, slot.index, slot);
                return;
            }
            InputConnection connection = service.getCurrentInputConnection();
            if (connection != null && !slot.commitText.isEmpty()) {
                connection.commitText(slot.commitText, 1);
            }
        } catch (Throwable ignored) {
            dismissNow();
        }
    }

    static boolean isShortLabel(String label) {
        if (label == null || label.isEmpty()) {
            return true;
        }
        return label.codePointCount(0, label.length()) <= 2;
    }

    static int computeCenteredScrollX(int chipLeft, int chipWidth,
            int viewportWidth, int contentWidth) {
        if (viewportWidth <= 0 || contentWidth <= viewportWidth) {
            return 0;
        }
        int chipCenter = chipLeft + Math.max(0, chipWidth) / 2;
        int desired = chipCenter - viewportWidth / 2;
        int maxScroll = contentWidth - viewportWidth;
        return Math.max(0, Math.min(maxScroll, desired));
    }

    static void resetForTests() {
        dismissNow();
        synchronized (LOCK) {
            GboardFloatingPanelHost.changeSession(null);
            activePanel.clear();
        }
        lastSelectedGroupId = DEFAULT_GROUP_ID;
        panelHost = null;
    }

    private static void postToMain(Runnable action) {
        if (action == null) {
            return;
        }
        try {
            Handler handler = mainHandler;
            if (handler == null) {
                Looper looper = Looper.getMainLooper();
                if (looper == null) {
                    return;
                }
                handler = new Handler(looper);
                mainHandler = handler;
            }
            handler.post(() -> runSafely(action));
        } catch (Throwable ignored) {
            // Never execute View mutations on a background thread on fallback.
        }
    }

    static void runSafely(Runnable action) {
        try {
            action.run();
        } catch (Throwable ignored) {
            // Runtime callbacks must never escape into the IME process.
        }
    }

    private static int dp(Context context, int value) {
        if (context == null) {
            return value;
        }
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                value,
                context.getResources().getDisplayMetrics()));
    }

    private static final class PanelController {
        private final FrameLayout host;
        private final FrameLayout root;
        private final Context context;
        private final Palette palette;
        private final InputMethodService service;
        private final EditorInfo expectedEditor;
        private final long expectedGeneration;
        private final PanelState state;
        private final PanelHost hostBridge;
        private final LinearLayout groupTabsContainer;
        private final FrameLayout gridContainer;
        private final ImageView undoButton;
        private final ImageView pinButton;
        private HorizontalScrollView groupTabsScroll;
        private AdaptiveHeaderLayout headerLayout;
        private boolean autoClose;
        private String selectedGroupId;

        private PanelController(
                FrameLayout host,
                InputMethodService service,
                EditorInfo expectedEditor,
                long expectedGeneration,
                PanelState state,
                String panelTitle,
                String closeContentDescription,
                String pinContentDescription,
                String settingsContentDescription,
                String undoContentDescription,
                PanelHost hostBridge) {
            this.host = host;
            this.context = host.getContext();
            this.palette = Palette.from(context);
            this.service = service;
            this.expectedEditor = expectedEditor;
            this.expectedGeneration = expectedGeneration;
            this.state = state;
            this.hostBridge = hostBridge;
            this.autoClose = state.autoClose;
            this.selectedGroupId = resolveInitialGroupId(state);

            root = new FrameLayout(context);
            root.setTag(PANEL_TAG);
            root.setBackgroundColor(palette.scrim);
            root.setClickable(true);
            root.setFocusable(false);
            root.setElevation(dp(context, CARD_ELEVATION_DP));
            root.setOnClickListener(v -> runSafely(GboardTopRowFloatingPanelRuntime::dismissNow));

            LinearLayout card = new LinearLayout(context);
            card.setTag(CARD_TAG);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setClickable(true);
            card.setBackground(roundedBox(
                    palette.cardBackground,
                    palette.cardStroke,
                    dp(context, 1),
                    dp(context, CARD_CORNER_RADIUS_DP)));
            card.setPadding(
                    dp(context, 10),
                    dp(context, 8),
                    dp(context, 10),
                    dp(context, 10));
            card.setElevation(dp(context, CARD_ELEVATION_DP));

            groupTabsContainer = new LinearLayout(context);
            groupTabsContainer.setOrientation(LinearLayout.HORIZONTAL);
            groupTabsContainer.setGravity(Gravity.CENTER_VERTICAL);

            undoButton = buildHeaderIconButton(context, palette, undoContentDescription);
            undoButton.setTag(UNDO_BUTTON_TAG);
            Drawable undoDrawable = GboardPatchesIcons.create(
                    GboardPatchesIcons.UNDO, palette.accent,
                    context.getResources().getDisplayMetrics().density);
            if (undoDrawable != null) {
                undoButton.setImageDrawable(undoDrawable);
            }
            undoButton.setOnClickListener(v -> runSafely(() -> handleUndoClick(v)));
            updateUndoButtonVisibility();

            pinButton = buildHeaderIconButton(context, palette, pinContentDescription);
            pinButton.setTag(PIN_BUTTON_TAG);
            pinButton.setOnClickListener(v -> runSafely(() -> togglePin(v)));
            updatePinButtonVisual();

            card.addView(
                    buildHeader(
                            panelTitle,
                            closeContentDescription,
                            settingsContentDescription),
                    new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT));

            ScrollView scrollView = new ScrollView(context);
            scrollView.setVerticalScrollBarEnabled(false);
            scrollView.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
            gridContainer = new FrameLayout(context);
            scrollView.addView(
                    gridContainer,
                    new FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT));

            LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    0,
                    1f);
            scrollParams.topMargin = dp(context, 6);
            card.addView(scrollView, scrollParams);

            renderGroupTabs();
            renderActiveGroupGrid();

            FrameLayout.LayoutParams cardParams = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP | Gravity.CENTER_HORIZONTAL);
            int horizontalMargin = dp(context, 10);
            int verticalMargin = dp(context, 8);
            cardParams.setMargins(horizontalMargin, verticalMargin,
                    horizontalMargin, verticalMargin);
            root.addView(card, cardParams);
        }

        private String resolveInitialGroupId(PanelState panelState) {
            if (panelState.groups.isEmpty()) {
                return null;
            }
            String preferred = lastSelectedGroupId;
            for (GroupEntry group : panelState.groups) {
                if (group.id.equals(preferred)) {
                    return group.id;
                }
            }
            return panelState.groups.get(0).id;
        }

        private LinearLayout buildHeader(
                String panelTitle,
                String closeContentDescription,
                String settingsContentDescription) {
            AdaptiveHeaderLayout header = new AdaptiveHeaderLayout(context);
            header.setOrientation(LinearLayout.HORIZONTAL);
            header.setGravity(Gravity.CENTER_VERTICAL);
            header.setPadding(dp(context, 2), 0, 0, 0);
            this.headerLayout = header;

            float density = context.getResources().getDisplayMetrics().density;
            Drawable boltDrawable = GboardPatchesIcons.create(
                    GboardPatchesIcons.BOLT, palette.accent, density);
            if (boltDrawable != null) {
                ImageView iconView = new ImageView(context);
                iconView.setImageDrawable(boltDrawable);
                iconView.setScaleType(ImageView.ScaleType.FIT_CENTER);
                LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(
                        dp(context, 15), dp(context, 15));
                iconParams.setMarginEnd(dp(context, 4));
                header.addView(iconView, iconParams);
            }

            TextView titleView = new TextView(context);
            titleView.setTag(TITLE_VIEW_TAG);
            titleView.setText(panelTitle);
            titleView.setTextColor(palette.headerText);
            titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
            titleView.setTypeface(Typeface.DEFAULT_BOLD);
            titleView.setSingleLine(true);
            titleView.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            header.addView(titleView, titleParams);

            HorizontalScrollView tabsScroll = new HorizontalScrollView(context);
            tabsScroll.setTag(GROUP_TABS_SCROLL_TAG);
            tabsScroll.setHorizontalScrollBarEnabled(false);
            tabsScroll.setHorizontalFadingEdgeEnabled(true);
            tabsScroll.setFadingEdgeLength(dp(context, 14));
            tabsScroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
            tabsScroll.addView(groupTabsContainer, new HorizontalScrollView.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout.LayoutParams tabsParams = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            tabsParams.setMarginStart(dp(context, 6));
            tabsParams.setMarginEnd(dp(context, 4));
            header.addView(tabsScroll, tabsParams);
            this.groupTabsScroll = tabsScroll;

            // Undo button (left of Settings, visible only when a script edit can be undone)
            LinearLayout.LayoutParams undoParams = new LinearLayout.LayoutParams(
                    dp(context, 30), dp(context, 30));
            undoParams.setMarginEnd(dp(context, 2));
            header.addView(undoButton, undoParams);

            // Settings button (left of Pin, fixed outside HorizontalScrollView)
            ImageView settingsButton = buildHeaderIconButton(
                    context, palette, settingsContentDescription);
            settingsButton.setTag(SETTINGS_BUTTON_TAG);
            Drawable settingsDrawable = GboardPatchesIcons.create(
                    GboardPatchesIcons.SETTINGS, palette.secondaryText, density);
            if (settingsDrawable != null) {
                settingsButton.setImageDrawable(settingsDrawable);
            }
            settingsButton.setOnClickListener(v -> runSafely(() -> {
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                dismissNow();
                runSafely(() -> hostBridge.openSettings(context));
            }));
            header.addView(settingsButton, new LinearLayout.LayoutParams(
                    dp(context, 30), dp(context, 30)));

            // Pin button (directly left of Close X, fixed outside HorizontalScrollView)
            LinearLayout.LayoutParams pinParams = new LinearLayout.LayoutParams(
                    dp(context, 30), dp(context, 30));
            pinParams.setMarginStart(dp(context, 2));
            header.addView(pinButton, pinParams);

            // Close X button (far right, fixed outside HorizontalScrollView)
            ImageView closeButton = buildHeaderIconButton(
                    context, palette, closeContentDescription);
            closeButton.setTag(CLOSE_BUTTON_TAG);
            Drawable closeDrawable = GboardPatchesIcons.create(
                    GboardPatchesIcons.CLOSE, palette.secondaryText, density);
            if (closeDrawable != null) {
                closeButton.setImageDrawable(closeDrawable);
            }
            closeButton.setOnClickListener(v -> runSafely(GboardTopRowFloatingPanelRuntime::dismissNow));
            LinearLayout.LayoutParams closeParams = new LinearLayout.LayoutParams(
                    dp(context, 30), dp(context, 30));
            closeParams.setMarginStart(dp(context, 2));
            header.addView(closeButton, closeParams);

            header.bindAdaptiveTargets(titleView, tabsScroll, groupTabsContainer);
            return header;
        }

        private ImageView buildHeaderIconButton(Context ctx, Palette pal, String contentDesc) {
            ImageView button = new ImageView(ctx);
            button.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            button.setContentDescription(contentDesc);
            int pad = dp(ctx, 6);
            button.setPadding(pad, pad, pad, pad);
            button.setBackground(rippleBox(
                    Color.TRANSPARENT,
                    Color.TRANSPARENT,
                    0,
                    dp(ctx, 15),
                    pal.ripple));
            return button;
        }

        private void handleUndoClick(View view) {
            if (view != null) {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            }
            if (!GboardFloatingPanelHost.isCurrent(service, expectedEditor, expectedGeneration)) {
                updateUndoButtonVisibility();
                return;
            }
            GboardScriptUndoStack.tryUndo(service);
            updateUndoButtonVisibility();
        }

        void updateUndoButtonVisibility() {
            boolean visible = GboardFloatingPanelHost.isCurrent(service, expectedEditor, expectedGeneration)
                    && GboardScriptUndoStack.canUndo(service);
            undoButton.setVisibility(visible ? View.VISIBLE : View.GONE);
        }

        private void togglePin(View view) {
            if (view != null) {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            }
            autoClose = !autoClose;
            updatePinButtonVisual();
            boolean newAutoClose = autoClose;
            runSafely(() -> hostBridge.setPanelAutoClose(context, newAutoClose));
        }

        private void updatePinButtonVisual() {
            boolean pinned = !autoClose;
            float density = context.getResources().getDisplayMetrics().density;
            int pinIcon;
            if (pinned) {
                pinIcon = GboardPatchesIcons.PIN_FILLED;
            } else {
                pinIcon = GboardPatchesIcons.PIN_OUTLINED;
            }
            Drawable pinDrawable = GboardPatchesIcons.create(
                    pinIcon,
                    pinned ? palette.accent : palette.secondaryText,
                    density);
            if (pinDrawable != null) {
                pinButton.setImageDrawable(pinDrawable);
            }
            pinButton.setBackground(rippleBox(
                    pinned ? palette.jsBadgeBackground : Color.TRANSPARENT,
                    Color.TRANSPARENT,
                    0,
                    dp(context, 15),
                    palette.ripple));
        }

        private void renderGroupTabs() {
            groupTabsContainer.removeAllViews();
            if (state.groups.isEmpty()) {
                return;
            }
            // Show group tabs whenever there are multiple groups or the single group has a custom name.
            if (state.groups.size() == 1 && state.groups.get(0).label.isEmpty()) {
                return;
            }
            for (int index = 0; index < state.groups.size(); index++) {
                GroupEntry group = state.groups.get(index);
                boolean active = group.id.equals(selectedGroupId);
                TextView chip = new TextView(context);
                chip.setTag(GROUP_TAB_TAG_PREFIX + group.id);
                chip.setText(group.label.isEmpty() ? group.id : group.label);
                chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
                chip.setTypeface(Typeface.DEFAULT_BOLD);
                chip.setSingleLine(true);
                chip.setGravity(Gravity.CENTER);
                chip.setTextColor(active ? palette.jsBadgeText : palette.secondaryText);
                chip.setPadding(dp(context, 9), dp(context, 4), dp(context, 9), dp(context, 4));
                chip.setBackground(rippleBox(
                        active ? palette.jsBadgeBackground : palette.tileBackground,
                        active ? palette.jsTileStroke : palette.tileStroke,
                        dp(context, 1),
                        dp(context, 12),
                        palette.ripple));
                chip.setOnClickListener(v -> runSafely(() -> {
                    if (!group.id.equals(selectedGroupId)) {
                        v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                        selectedGroupId = group.id;
                        lastSelectedGroupId = group.id;
                        renderGroupTabs();
                        renderActiveGroupGrid();
                    }
                }));
                LinearLayout.LayoutParams chipParams = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                if (index > 0) {
                    chipParams.setMarginStart(dp(context, 5));
                }
                groupTabsContainer.addView(chip, chipParams);
            }
            if (headerLayout != null) {
                headerLayout.requestLayout();
            }
            scrollSelectedTabIntoView();
        }

        private Runnable pendingTabScroll;

        private void scrollSelectedTabIntoView() {
            if (groupTabsScroll == null || selectedGroupId == null) {
                return;
            }
            if (pendingTabScroll != null) {
                groupTabsScroll.removeCallbacks(pendingTabScroll);
                pendingTabScroll = null;
            }
            View activeChip = groupTabsContainer.findViewWithTag(
                    GROUP_TAB_TAG_PREFIX + selectedGroupId);
            if (activeChip == null) {
                return;
            }
            Runnable task = () -> runSafely(() -> {
                pendingTabScroll = null;
                if (activeChip.getParent() != groupTabsContainer) {
                    return;
                }
                int viewportWidth = groupTabsScroll.getWidth();
                int contentWidth = groupTabsContainer.getWidth();
                if (viewportWidth <= 0) {
                    return;
                }
                int targetX = computeCenteredScrollX(
                        activeChip.getLeft(),
                        activeChip.getWidth(),
                        viewportWidth,
                        contentWidth);
                groupTabsScroll.smoothScrollTo(targetX, 0);
            });
            pendingTabScroll = task;
            groupTabsScroll.post(task);
        }

        private void renderActiveGroupGrid() {
            gridContainer.removeAllViews();
            List<SlotEntry> visibleSlots = slotsForSelectedGroup();
            if (visibleSlots.isEmpty()) {
                TextView empty = new TextView(context);
                empty.setText(state.emptyGroupMessage.isEmpty()
                        ? "No actions in this group" : state.emptyGroupMessage);
                empty.setTextColor(palette.secondaryText);
                empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
                empty.setGravity(Gravity.CENTER);
                empty.setPadding(dp(context, 12), dp(context, 20), dp(context, 12), dp(context, 20));
                gridContainer.addView(empty, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT));
                return;
            }
            gridContainer.addView(
                    buildSlotGrid(visibleSlots),
                    new FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        private List<SlotEntry> slotsForSelectedGroup() {
            if (selectedGroupId == null || state.groups.size() <= 1) {
                return state.slots;
            }
            List<SlotEntry> filtered = new ArrayList<>();
            for (SlotEntry slot : state.slots) {
                if (selectedGroupId.equals(slot.groupId)) {
                    filtered.add(slot);
                }
            }
            return filtered;
        }

        private LinearLayout buildSlotGrid(List<SlotEntry> visibleSlots) {
            LinearLayout grid = new LinearLayout(context);
            grid.setOrientation(LinearLayout.VERTICAL);
            int count = visibleSlots.size();
            int columns = state.columnsForGroup(selectedGroupId);
            int gap = dp(context, columns >= 7 ? 4 : 6);

            for (int rowStart = 0; rowStart < count; rowStart += columns) {
                LinearLayout row = new LinearLayout(context);
                row.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                if (rowStart > 0) {
                    rowParams.topMargin = gap;
                }

                for (int col = 0; col < columns; col++) {
                    int index = rowStart + col;
                    LinearLayout.LayoutParams cellParams = new LinearLayout.LayoutParams(
                            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                    if (col > 0) {
                        cellParams.setMarginStart(gap);
                    }
                    if (index < count) {
                        SlotEntry slot = visibleSlots.get(index);
                        row.addView(buildSlotTile(slot, columns), cellParams);
                    } else {
                        View spacer = new View(context);
                        spacer.setVisibility(View.INVISIBLE);
                        row.addView(spacer, cellParams);
                    }
                }
                grid.addView(row, rowParams);
            }
            return grid;
        }

        private FrameLayout buildSlotTile(SlotEntry slot, int columns) {
            FrameLayout tile = new FrameLayout(context);
            tile.setMinimumHeight(dp(context, TILE_MIN_HEIGHT_DP));
            tile.setClickable(true);
            tile.setFocusable(false);
            int bg = slot.isJavaScript ? palette.jsTileBackground : palette.tileBackground;
            int stroke = slot.isJavaScript ? palette.jsTileStroke : palette.tileStroke;
            tile.setBackground(rippleBox(
                    bg,
                    stroke,
                    dp(context, 1),
                    dp(context, TILE_CORNER_RADIUS_DP),
                    palette.ripple));
            int tilePadH = dp(context, columns >= 7 ? 3 : 6);
            tile.setPadding(tilePadH, dp(context, 4), tilePadH, dp(context, 4));
            tile.setContentDescription(slot.displayText);

            TextView label = new TextView(context);
            label.setText(slot.displayText);
            label.setTextColor(palette.primaryText);
            label.setGravity(Gravity.CENTER);
            if (isShortLabel(slot.displayText)) {
                label.setTextSize(TypedValue.COMPLEX_UNIT_SP, columns >= 8 ? 15f : 18f);
                label.setSingleLine(true);
            } else {
                float textSp = columns <= 2 ? 13.5f : (columns >= 7 ? 10f : 11.5f);
                label.setTextSize(TypedValue.COMPLEX_UNIT_SP, textSp);
                label.setMaxLines(2);
                label.setEllipsize(TextUtils.TruncateAt.END);
            }
            tile.addView(label, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    Gravity.CENTER));

            if (slot.isJavaScript) {
                TextView jsBadge = new TextView(context);
                jsBadge.setText("JS");
                jsBadge.setTextColor(palette.jsBadgeText);
                jsBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 7.5f);
                jsBadge.setTypeface(Typeface.DEFAULT_BOLD);
                jsBadge.setIncludeFontPadding(false);
                jsBadge.setPadding(dp(context, 3), dp(context, 1),
                        dp(context, 3), dp(context, 1));
                jsBadge.setBackground(roundedBox(
                        palette.jsBadgeBackground,
                        Color.TRANSPARENT,
                        0,
                        dp(context, 4)));
                FrameLayout.LayoutParams badgeParams = new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        Gravity.TOP | Gravity.END);
                tile.addView(jsBadge, badgeParams);
            }

            tile.setOnClickListener(view -> handleSlotClick(
                    view,
                    service,
                    expectedEditor,
                    expectedGeneration,
                    autoClose,
                    slot,
                    hostBridge));
            return tile;
        }

        private void show() {
            GboardFloatingPanelHost.mount(host, root);
        }

        private boolean isAttached() {
            return root.getParent() != null;
        }

        private void close() {
            if (groupTabsScroll != null && pendingTabScroll != null) {
                groupTabsScroll.removeCallbacks(pendingTabScroll);
                pendingTabScroll = null;
            }
            ViewGroup parent = root.getParent() instanceof ViewGroup group ? group : host;
            if (parent != null) {
                parent.removeView(root);
            }
        }
    }

    private static final class AdaptiveHeaderLayout extends LinearLayout {
        private View titleView;
        private HorizontalScrollView tabsScroll;
        private LinearLayout tabsContainer;

        AdaptiveHeaderLayout(Context context) {
            super(context);
        }

        void bindAdaptiveTargets(View titleView, HorizontalScrollView tabsScroll,
                LinearLayout tabsContainer) {
            this.titleView = titleView;
            this.tabsScroll = tabsScroll;
            this.tabsContainer = tabsContainer;
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int widthMode = MeasureSpec.getMode(widthMeasureSpec);
            int totalWidth = MeasureSpec.getSize(widthMeasureSpec);
            if (titleView != null && tabsScroll != null && tabsContainer != null
                    && widthMode != MeasureSpec.UNSPECIFIED && totalWidth > 0) {
                if (tabsContainer.getChildCount() == 0) {
                    if (titleView.getVisibility() != View.VISIBLE) {
                        titleView.setVisibility(View.VISIBLE);
                    }
                    int desiredMargin = dp(getContext(), 6);
                    if (tabsScroll.getLayoutParams() instanceof MarginLayoutParams tabsLp
                            && tabsLp.getMarginStart() != desiredMargin) {
                        tabsLp.setMarginStart(desiredMargin);
                    }
                } else {
                    int unspecified = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
                    tabsContainer.measure(unspecified, unspecified);
                    int tabsNeeded = tabsContainer.getMeasuredWidth();

                    // Measure titleView directly without toggling GONE -> VISIBLE -> GONE inside
                    // onMeasure() (which would trigger requestLayout() every frame -> VSYNC spin).
                    titleView.measure(unspecified, unspecified);
                    int titleNeeded = titleView.getMeasuredWidth();
                    if (titleView.getLayoutParams() instanceof MarginLayoutParams titleLp) {
                        titleNeeded += titleLp.getMarginStart() + titleLp.getMarginEnd();
                    }

                    int fixedWidth = getPaddingStart() + getPaddingEnd();
                    for (int i = 0; i < getChildCount(); i++) {
                        View child = getChildAt(i);
                        if (child == titleView || child == tabsScroll
                                || child.getVisibility() == View.GONE) {
                            continue;
                        }
                        ViewGroup.LayoutParams lp = child.getLayoutParams();
                        int childWidth;
                        if (lp != null && lp.width > 0) {
                            childWidth = lp.width;
                        } else {
                            child.measure(unspecified, unspecified);
                            childWidth = child.getMeasuredWidth();
                        }
                        if (lp instanceof MarginLayoutParams mlp) {
                            childWidth += mlp.getMarginStart() + mlp.getMarginEnd();
                        }
                        fixedWidth += childWidth;
                    }
                    int tabsHorizontalMargins = dp(getContext(), 6) + dp(getContext(), 4);
                    int availableWithTitle = totalWidth - fixedWidth - titleNeeded
                            - tabsHorizontalMargins;
                    boolean hideTitle = tabsNeeded > availableWithTitle;
                    int desiredVisibility = hideTitle ? View.GONE : View.VISIBLE;
                    if (titleView.getVisibility() != desiredVisibility) {
                        titleView.setVisibility(desiredVisibility);
                    }
                    int desiredMargin = dp(getContext(), hideTitle ? 2 : 6);
                    if (tabsScroll.getLayoutParams() instanceof MarginLayoutParams tabsLp
                            && tabsLp.getMarginStart() != desiredMargin) {
                        tabsLp.setMarginStart(desiredMargin);
                    }
                }
            }
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        }
    }

    private static Drawable roundedBox(int fillColor, int strokeColor,
            int strokeWidthPx, int radiusPx) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setColor(fillColor);
        drawable.setCornerRadius(radiusPx);
        if (strokeWidthPx > 0 && strokeColor != Color.TRANSPARENT) {
            drawable.setStroke(strokeWidthPx, strokeColor);
        }
        return drawable;
    }

    private static Drawable rippleBox(int fillColor, int strokeColor,
            int strokeWidthPx, int radiusPx, int rippleColor) {
        Drawable content = roundedBox(fillColor, strokeColor, strokeWidthPx, radiusPx);
        GradientDrawable mask = new GradientDrawable();
        mask.setShape(GradientDrawable.RECTANGLE);
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(radiusPx);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask);
    }
}
