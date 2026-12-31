package dev.jason.gboardpatches.extension.secondtoolbar;

import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BlendModeColorFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.DrawableWrapper;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.inputmethodservice.InputMethodService;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.os.SystemClock;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.view.inputmethod.EditorInfo;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import dev.jason.gboardpatches.extension.R;
import dev.jason.gboardpatches.extension.floatingpanel.GboardFloatingKeyboard;
import dev.jason.gboardpatches.extension.settings.GboardPatchesIcons;
import dev.jason.gboardpatches.extension.settings.GboardSettingsText;

/**
 * Persistent Second Toolbar Row mounted inside Gboard's vertical KeyboardHolder
 * (above or below {@code keyboard_header_view_holder}) so user-chosen Gboard toolbar buttons
 * stay accessible even while the primary toolbar turns into candidate suggestions during typing.
 */
public final class GboardSecondToolbarRuntime {
    static final String TOOLBAR_TAG = "gboard-second-toolbar-row";
    static final String SURFACE_TAG = "gboard-second-toolbar-surface.keyboard-header-area";
    static final String BUTTONS_CONTAINER_TAG = "gboard-second-toolbar-buttons";
    static final String PIN_ICON_TAG = "gboard-second-toolbar-pin-icon";
    private static final String PIN_LABEL_FALLBACK = "Pin second toolbar";
    private static final String HEADER_HOLDER_ENTRY_NAME = "keyboard_header_view_holder";
    private static final String HEADER_AREA_TAG_MARKER = ".keyboard-header-area";
    private static final String ACCESS_POINT_ICON_TAG_MARKER = ".icon.for-access-point-icon";
    private static final int DEFAULT_BAR_HEIGHT_DP = 44;
    private static final int MIN_BASE_BAR_HEIGHT_DP = 36;
    private static final int MAX_BASE_BAR_HEIGHT_DP = 56;
    private static final int MIN_CUSTOM_BAR_HEIGHT_DP = 14;
    private static final int MAX_CUSTOM_BAR_HEIGHT_DP = 72;
    private static final float FALLBACK_ICON_TO_BAR_HEIGHT_RATIO = 0.50f;
    private static final int MIN_FALLBACK_ICON_SIZE_DP = 20;
    private static final int MAX_FALLBACK_ICON_SIZE_DP = 24;
    private static final int MIN_OFFICIAL_ICON_SIZE_DP = 16;
    private static final int MAX_OFFICIAL_ICON_SIZE_DP = 32;
    private static final int MIN_CUSTOM_ICON_SIZE_DP = 10;
    private static final int MAX_CUSTOM_ICON_SIZE_DP = 44;
    private static final int SCROLL_BUTTON_WIDTH_DP = 51;
    private static final int EVEN_DISTRIBUTE_MAX_BUTTONS = 7;
    private static final int MAX_ATTACH_RETRIES = 3;
    private static final long RETRY_DELAY_MS = 140L;
    private static final long[] BUTTON_REFRESH_STEP_DELAYS_MS = {150L, 250L, 500L, 900L};

    private static final Object LOCK = new Object();
    private static final Object CALLBACK_TOKEN = new Object();
    private static volatile Handler mainHandler;
    private static volatile ToolbarHost toolbarHost;
    private static volatile int cachedHeaderHolderId;
    private static volatile HeaderAlignment cachedHeaderAlignment;
    private static volatile int cachedOfficialIconSizePx;
    private static volatile float cachedOfficialIconDensity = -1f;
    private static volatile Integer cachedIconTintColor;
    private static volatile int cachedIconTintUiMode = -1;
    private static long sessionGeneration;
    private static WeakReference<InputMethodService> activeService = new WeakReference<>(null);
    private static WeakReference<EditorInfo> activeEditor = new WeakReference<>(null);
    private static WeakReference<View> activeBar = new WeakReference<>(null);
    private static WeakReference<View> activeHeaderHolder = new WeakReference<>(null);
    private static ToolbarState activeState;
    private static String activeButtonSignature = "";
    private static WeakReference<View> observedHeaderHolder = new WeakReference<>(null);
    private static View.OnLayoutChangeListener headerLayoutListener;
    private static WeakReference<View> observedWindowRoot = new WeakReference<>(null);
    private static ViewTreeObserver.OnGlobalLayoutListener keyboardListener;

    public interface ToolbarHost {
        ToolbarState loadState(Context context);

        boolean triggerButton(InputMethodService service, String token);

        default void maybeSyncCatalog(Context context) {
        }

        default void setEnabled(Context context, boolean enabled) {
        }

        default void setAutoCloseAfterTap(Context context, boolean autoClose) {
        }
    }

    public static final class ToolbarButton {
        public final String token;
        public final String label;
        public final Drawable icon;
        public final boolean disabled;

        public ToolbarButton(String token, String label, Drawable icon, boolean disabled) {
            this.token = token != null ? token.trim() : "";
            String cleanLabel = label != null ? label.trim() : "";
            this.label = cleanLabel.isEmpty() ? this.token : cleanLabel;
            this.icon = icon;
            this.disabled = disabled;
        }
    }

    public static final class ToolbarState {
        public final boolean enabled;
        public final boolean positionAbove;
        public final String alignment;
        public final int visibleCount;
        public final int iconScalePercent;
        public final int rowHeightPercent;
        public final boolean catalogReady;
        public final int expectedButtonCount;
        public final List<ToolbarButton> buttons;
        /** Stored auto-close preference; drives the pin button icon. */
        public final boolean autoCloseAfterTap;
        /** Auto-close needs the toolbar toggle button, the only way to bring the row back. */
        public final boolean toolbarToggleEnabled;

        public ToolbarState(
                boolean enabled,
                boolean positionAbove,
                boolean catalogReady,
                List<ToolbarButton> buttons) {
            this(
                    enabled,
                    positionAbove,
                    GboardSecondToolbarConfig.DEFAULT_ALIGNMENT,
                    GboardSecondToolbarConfig.DEFAULT_VISIBLE_COUNT,
                    GboardSecondToolbarConfig.DEFAULT_ICON_SCALE_PERCENT,
                    GboardSecondToolbarConfig.DEFAULT_ROW_HEIGHT_PERCENT,
                    catalogReady,
                    buttons == null ? 0 : buttons.size(),
                    buttons);
        }

        public ToolbarState(
                boolean enabled,
                boolean positionAbove,
                String alignment,
                int iconScalePercent,
                int rowHeightPercent,
                boolean catalogReady,
                List<ToolbarButton> buttons) {
            this(
                    enabled,
                    positionAbove,
                    alignment,
                    GboardSecondToolbarConfig.DEFAULT_VISIBLE_COUNT,
                    iconScalePercent,
                    rowHeightPercent,
                    catalogReady,
                    buttons == null ? 0 : buttons.size(),
                    buttons);
        }

        public ToolbarState(
                boolean enabled,
                boolean positionAbove,
                String alignment,
                int iconScalePercent,
                int rowHeightPercent,
                boolean catalogReady,
                int expectedButtonCount,
                List<ToolbarButton> buttons) {
            this(
                    enabled,
                    positionAbove,
                    alignment,
                    GboardSecondToolbarConfig.DEFAULT_VISIBLE_COUNT,
                    iconScalePercent,
                    rowHeightPercent,
                    catalogReady,
                    expectedButtonCount,
                    buttons);
        }

        public ToolbarState(
                boolean enabled,
                boolean positionAbove,
                String alignment,
                int visibleCount,
                int iconScalePercent,
                int rowHeightPercent,
                boolean catalogReady,
                int expectedButtonCount,
                List<ToolbarButton> buttons) {
            this(
                    enabled,
                    positionAbove,
                    alignment,
                    visibleCount,
                    iconScalePercent,
                    rowHeightPercent,
                    catalogReady,
                    expectedButtonCount,
                    buttons,
                    GboardSecondToolbarConfig.DEFAULT_AUTO_CLOSE_AFTER_TAP,
                    GboardSecondToolbarConfig.DEFAULT_TOOLBAR_TOGGLE_ENABLED);
        }

        public ToolbarState(
                boolean enabled,
                boolean positionAbove,
                String alignment,
                int visibleCount,
                int iconScalePercent,
                int rowHeightPercent,
                boolean catalogReady,
                int expectedButtonCount,
                List<ToolbarButton> buttons,
                boolean autoCloseAfterTap,
                boolean toolbarToggleEnabled) {
            this.enabled = enabled;
            this.autoCloseAfterTap = autoCloseAfterTap;
            this.toolbarToggleEnabled = toolbarToggleEnabled;
            this.positionAbove = positionAbove;
            this.alignment = GboardSecondToolbarConfig.sanitizeAlignment(alignment);
            this.visibleCount = GboardSecondToolbarConfig.sanitizeVisibleCount(visibleCount);
            this.iconScalePercent =
                    GboardSecondToolbarConfig.sanitizeIconScalePercent(iconScalePercent);
            this.rowHeightPercent =
                    GboardSecondToolbarConfig.sanitizeRowHeightPercent(rowHeightPercent);
            this.catalogReady = catalogReady;
            this.buttons = buttons == null
                    ? Collections.emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(buttons));
            this.expectedButtonCount = Math.max(this.buttons.size(), expectedButtonCount);
        }

        ToolbarState withAutoCloseAfterTap(boolean autoClose) {
            return new ToolbarState(
                    enabled,
                    positionAbove,
                    alignment,
                    visibleCount,
                    iconScalePercent,
                    rowHeightPercent,
                    catalogReady,
                    expectedButtonCount,
                    buttons,
                    autoClose,
                    toolbarToggleEnabled);
        }

        /** Auto-close applies only while the toolbar toggle button can reopen the row. */
        boolean closesAfterTap() {
            return autoCloseAfterTap && toolbarToggleEnabled;
        }
    }

    private GboardSecondToolbarRuntime() {
    }

    public static void setToolbarHost(ToolbarHost host) {
        toolbarHost = host;
    }

    public static void onInputViewStarted(Object receiver) {
        runSafely(() -> {
            long generation;
            InputMethodService service;
            EditorInfo editor;
            synchronized (LOCK) {
                sessionGeneration++;
                generation = sessionGeneration;
                if (receiver instanceof InputMethodService ims) {
                    service = ims;
                    editor = ims.getCurrentInputEditorInfo();
                    activeService = new WeakReference<>(ims);
                    activeEditor = new WeakReference<>(editor);
                } else {
                    service = null;
                    editor = null;
                    activeService.clear();
                    activeEditor.clear();
                }
            }
            if (service == null || editor == null) {
                detach(generation);
                return;
            }
            cancelPendingCallbacks();
            if (Looper.myLooper() == Looper.getMainLooper()) {
                attachIfReady(service, editor, generation, 0);
            } else {
                postToMain(() -> attachIfReady(service, editor, generation, 0), 0L);
            }
        });
    }

    public static void onSessionEnded() {
        runSafely(() -> {
            long generation;
            synchronized (LOCK) {
                sessionGeneration++;
                generation = sessionGeneration;
                activeService.clear();
                activeEditor.clear();
            }
            cancelPendingCallbacks();
            detach(generation);
        });
    }

    /**
     * Instantly toggles the Second Toolbar Row on the currently visible keyboard without
     * requiring the user to close or reopen Gboard.
     */
    public static boolean toggleLive() {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            return toggleLiveOnMain();
        }
        postToMain(GboardSecondToolbarRuntime::toggleLiveOnMain, 0L);
        return true;
    }

    private static boolean toggleLiveOnMain() {
        try {
            InputMethodService service;
            EditorInfo editor;
            long generation;
            synchronized (LOCK) {
                service = activeService.get();
                editor = activeEditor.get();
                sessionGeneration++;
                generation = sessionGeneration;
            }
            cancelPendingCallbacks();
            if (service == null || editor == null
                    || service.getCurrentInputEditorInfo() != editor) {
                return false;
            }
            ToolbarHost host = toolbarHost;
            if (host == null) {
                return false;
            }
            if (isAttached()) {
                host.setEnabled(service, false);
                detachNow();
                return true;
            }
            ToolbarState currentState = host.loadState(service);
            if (currentState != null && currentState.enabled && currentState.buttons.isEmpty()
                    && currentState.catalogReady) {
                // Already enabled with an empty button list: allow turning OFF instead of getting stuck.
                host.setEnabled(service, false);
                detachNow();
                return true;
            }
            host.setEnabled(service, true);
            attachIfReady(service, editor, generation, 0);
            return isAttached();
        } catch (Throwable ignored) {
            return false;
        }
    }

    static boolean isAttached() {
        View current;
        synchronized (LOCK) {
            current = activeBar.get();
        }
        return current != null && current.getParent() != null;
    }

    static void attachIfReady(
            InputMethodService service,
            EditorInfo editor,
            long expectedGeneration,
            int attempt) {
        try {
            if (!isSessionStillValid(service, editor, expectedGeneration)) {
                return;
            }
            ToolbarHost host = toolbarHost;
            if (host == null) {
                detachNow();
                return;
            }
            ToolbarState state = host.loadState(service);
            if (state == null || !state.enabled) {
                detachNow();
                // Still allow throttled catalog sync once per process so the editor has a catalog.
                host.maybeSyncCatalog(service);
                return;
            }
            host.maybeSyncCatalog(service);
            if (state.buttons.isEmpty()) {
                if ((!state.catalogReady || state.expectedButtonCount > 0)
                        && attempt < MAX_ATTACH_RETRIES) {
                    scheduleRetry(service, editor, expectedGeneration, attempt + 1);
                } else {
                    detachNow();
                }
                return;
            }
            HeaderMountTarget target = resolveHeaderMountTarget(service);
            if (target == null) {
                if (attempt < MAX_ATTACH_RETRIES) {
                    scheduleRetry(service, editor, expectedGeneration, attempt + 1);
                } else {
                    detachNow();
                }
                return;
            }
            detachNow();
            removeTaggedChildren(target.keyboardHolder);
            HeaderMetrics metrics = measureHeaderMetrics(
                    target.keyboardHolder.getContext(),
                    target.headerHolder,
                    state.iconScalePercent,
                    state.rowHeightPercent);
            View bar = buildToolbarView(
                    target.keyboardHolder.getContext(),
                    service,
                    editor,
                    expectedGeneration,
                    state,
                    metrics,
                    host);
            int headerIndex = target.keyboardHolder.indexOfChild(target.headerHolder);
            if (headerIndex < 0) {
                headerIndex = 0;
            }
            int insertIndex = state.positionAbove ? headerIndex : headerIndex + 1;
            insertIndex = Math.max(0, Math.min(insertIndex, target.keyboardHolder.getChildCount()));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    metrics.barHeightPx);
            target.keyboardHolder.addView(bar, insertIndex, params);
            String signature = buttonStateSignature(state);
            synchronized (LOCK) {
                activeBar = new WeakReference<>(bar);
                activeHeaderHolder = new WeakReference<>(target.headerHolder);
                activeState = state;
                activeButtonSignature = signature;
            }
            syncHeaderAppearance(bar, target.headerHolder, state);
            installHeaderLayoutObserver(bar, target.headerHolder, service, editor, expectedGeneration, state);
            observeKeyboardReplacement(target, bar, service, editor, expectedGeneration);
            postToMain(() -> {
                if (isSessionStillValid(service, editor, expectedGeneration)
                        && bar.getParent() == target.keyboardHolder) {
                    ToolbarState current = currentActiveState();
                    boolean fullySynced = syncHeaderAppearance(
                            bar, target.headerHolder, current != null ? current : state);
                    if (!fullySynced) {
                        postToMain(() -> {
                            if (isSessionStillValid(service, editor, expectedGeneration)
                                    && bar.getParent() == target.keyboardHolder) {
                                ToolbarState latest = currentActiveState();
                                syncHeaderAppearance(
                                        bar, target.headerHolder, latest != null ? latest : state);
                            }
                        }, 120L);
                    }
                }
            }, 0L);
            if (needsButtonRefresh(state)) {
                scheduleButtonRefresh(service, editor, expectedGeneration, 0);
            }
        } catch (Throwable ignored) {
            detachNow();
        }
    }

    static boolean needsButtonRefresh(ToolbarState state) {
        if (state == null || !state.enabled) {
            return false;
        }
        if (!state.catalogReady || state.buttons.size() < state.expectedButtonCount) {
            return true;
        }
        for (ToolbarButton button : state.buttons) {
            if (button.disabled) {
                return true;
            }
        }
        return false;
    }

    static String buttonStateSignature(ToolbarState state) {
        if (state == null || state.buttons.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder(state.buttons.size() * 28);
        for (ToolbarButton button : state.buttons) {
            sb.append(button.token)
                    .append(':')
                    .append(button.disabled ? '0' : '1')
                    .append(':')
                    .append(button.icon != null ? 'i' : 't')
                    .append(':')
                    .append(button.label);
            if (isPinButton(button)) {
                // The pin icon reflects the stored preference, so a changed value rebuilds it.
                sb.append(':')
                        .append(state.autoCloseAfterTap ? 'a' : 'p')
                        .append(state.toolbarToggleEnabled ? 't' : 'n');
            }
            sb.append('|');
        }
        return sb.toString();
    }

    private static ToolbarState currentActiveState() {
        synchronized (LOCK) {
            return activeState;
        }
    }

    private static void scheduleButtonRefresh(
            InputMethodService service,
            EditorInfo editor,
            long expectedGeneration,
            int stepIndex) {
        if (stepIndex < 0 || stepIndex >= BUTTON_REFRESH_STEP_DELAYS_MS.length) {
            return;
        }
        long delayMs = BUTTON_REFRESH_STEP_DELAYS_MS[stepIndex];
        postToMain(() -> {
            if (!isSessionStillValid(service, editor, expectedGeneration)) {
                return;
            }
            ToolbarState current = currentActiveState();
            if (!needsButtonRefresh(current)) {
                return;
            }
            ToolbarState latest = refreshMountedToolbarIfChanged(
                    service, editor, expectedGeneration);
            if (latest != null
                    && needsButtonRefresh(latest)
                    && stepIndex + 1 < BUTTON_REFRESH_STEP_DELAYS_MS.length) {
                scheduleButtonRefresh(service, editor, expectedGeneration, stepIndex + 1);
            }
        }, delayMs);
    }

    private static ToolbarState refreshMountedToolbarIfChanged(
            InputMethodService service,
            EditorInfo editor,
            long expectedGeneration) {
        if (!isSessionStillValid(service, editor, expectedGeneration)) {
            return null;
        }
        View bar;
        View headerHolder;
        ToolbarState previousState;
        String previousSignature;
        synchronized (LOCK) {
            bar = activeBar.get();
            headerHolder = activeHeaderHolder.get();
            previousState = activeState;
            previousSignature = activeButtonSignature;
        }
        if (bar == null || bar.getParent() == null || previousState == null) {
            return null;
        }
        ToolbarHost host = toolbarHost;
        if (host == null) {
            return null;
        }
        ToolbarState nextState;
        try {
            nextState = host.loadState(service);
        } catch (Throwable ignored) {
            return previousState;
        }
        if (nextState == null || !nextState.enabled) {
            detachNow();
            return null;
        }
        try {
            host.maybeSyncCatalog(service);
        } catch (Throwable ignored) {
        }
        if (nextState.buttons.isEmpty()) {
            return previousState;
        }
        if (nextState.positionAbove != previousState.positionAbove) {
            attachIfReady(service, editor, expectedGeneration, 0);
            // attachIfReady already replaces the bar and schedules its own refresh if needed.
            return null;
        }
        if (!isSessionStillValid(service, editor, expectedGeneration)) {
            return null;
        }
        String nextSignature = buttonStateSignature(nextState);
        boolean styleChanged = !nextState.alignment.equals(previousState.alignment)
                || nextState.visibleCount != previousState.visibleCount
                || nextState.iconScalePercent != previousState.iconScalePercent
                || nextState.rowHeightPercent != previousState.rowHeightPercent;
        synchronized (LOCK) {
            if (sessionGeneration != expectedGeneration || activeBar.get() != bar) {
                return null;
            }
            activeState = nextState;
            activeButtonSignature = nextSignature;
        }
        if (!nextSignature.equals(previousSignature)) {
            updateMountedToolbarButtons(
                    bar,
                    headerHolder,
                    service,
                    editor,
                    expectedGeneration,
                    nextState,
                    host);
        } else if (styleChanged && headerHolder != null) {
            syncHeaderAppearance(bar, headerHolder, nextState);
        }
        return nextState;
    }

    private static void updateMountedToolbarButtons(
            View bar,
            View headerHolder,
            InputMethodService service,
            EditorInfo expectedEditor,
            long expectedGeneration,
            ToolbarState nextState,
            ToolbarHost host) {
        if (bar == null || bar.getParent() == null || nextState == null) {
            return;
        }
        View surface = bar.findViewWithTag(SURFACE_TAG);
        View container = bar.findViewWithTag(BUTTONS_CONTAINER_TAG);
        if (!(container instanceof LinearLayout buttonsRow)) {
            return;
        }
        HorizontalScrollView scrollView =
                surface instanceof HorizontalScrollView hsv ? hsv : null;
        HeaderMetrics metrics = measureHeaderMetrics(
                bar.getContext(),
                headerHolder,
                nextState.iconScalePercent,
                nextState.rowHeightPercent);
        populateButtonsRow(
                bar.getContext(),
                scrollView,
                buttonsRow,
                service,
                expectedEditor,
                expectedGeneration,
                nextState,
                metrics,
                host);
        if (headerHolder != null) {
            syncHeaderAppearance(bar, headerHolder, nextState);
        } else {
            applyHeaderMetrics(bar, metrics);
        }
    }

    private static void installHeaderLayoutObserver(
            View bar,
            View headerHolder,
            InputMethodService service,
            EditorInfo editor,
            long expectedGeneration,
            ToolbarState state) {
        detachHeaderLayoutObserver();
        if (headerHolder == null) {
            return;
        }
        View.OnLayoutChangeListener listener = (v, left, top, right, bottom,
                oldLeft, oldTop, oldRight, oldBottom) -> runSafely(() -> {
            if (activeBar.get() != bar) return;
            int newW = right - left;
            int oldW = oldRight - oldLeft;
            int newH = bottom - top;
            int oldH = oldBottom - oldTop;
            if ((newW == oldW && newH == oldH) || newW <= 0) {
                return;
            }
            if (!isSessionStillValid(service, editor, expectedGeneration)
                    || bar.getParent() == null) {
                detachHeaderLayoutObserver();
                return;
            }
            ToolbarState current = currentActiveState();
            if (needsButtonRefresh(current)) {
                ToolbarState refreshed = refreshMountedToolbarIfChanged(
                        service, editor, expectedGeneration);
                if (refreshed != null) {
                    current = refreshed;
                }
            }
            if (bar.getParent() != null) {
                syncHeaderAppearance(bar, v, current != null ? current : state);
            }
        });
        headerHolder.addOnLayoutChangeListener(listener);
        synchronized (LOCK) {
            observedHeaderHolder = new WeakReference<>(headerHolder);
            headerLayoutListener = listener;
        }
    }

    // Switching between floating and docked can rebuild the keyboard in the same editor.
    private static void observeKeyboardReplacement(HeaderMountTarget target, View bar,
            InputMethodService service, EditorInfo editor, long generation) {
        View area = target.windowRoot;
        observedWindowRoot = new WeakReference<>(area);
        keyboardListener = new ViewTreeObserver.OnGlobalLayoutListener() {
            private boolean pending;

            @Override public void onGlobalLayout() {
                if (pending || keyboardListener != this) return;
                try {
                    ViewGroup floating = GboardFloatingKeyboard.findKeys(area);
                    if (bar.getParent() == target.keyboardHolder
                            && target.headerHolder.getParent() == target.keyboardHolder
                            && GboardFloatingKeyboard.visibleWithin(target.keyboardHolder, area)
                            && (floating == null || floating == target.keyboardHolder)) return;
                    if (findHeaderHolderRecursive(floating != null ? floating : area, true, 0) == null) return;
                    pending = postToMain(() -> {
                        pending = false;
                        if (keyboardListener == this && isSessionStillValid(service, editor, generation)) {
                            attachIfReady(service, editor, generation, 0);
                        }
                    }, 0L);
                    if (!pending) detachNow();
                } catch (Throwable unavailable) {
                    if (keyboardListener == this) runSafely(GboardSecondToolbarRuntime::detachNow);
                }
            }
        };
        area.getViewTreeObserver().addOnGlobalLayoutListener(keyboardListener);
    }

    private static void detachHeaderLayoutObserver() {
        View area = observedWindowRoot.get();
        ViewTreeObserver.OnGlobalLayoutListener previous = keyboardListener;
        observedWindowRoot.clear();
        keyboardListener = null;
        if (area != null && previous != null) {
            runSafely(() -> area.getViewTreeObserver().removeOnGlobalLayoutListener(previous));
        }
        View holder;
        View.OnLayoutChangeListener listener;
        synchronized (LOCK) {
            holder = observedHeaderHolder.get();
            listener = headerLayoutListener;
            observedHeaderHolder.clear();
            headerLayoutListener = null;
        }
        if (holder != null && listener != null) {
            try {
                holder.removeOnLayoutChangeListener(listener);
            } catch (Throwable ignored) {
            }
        }
    }

    private static void scheduleRetry(
            InputMethodService service,
            EditorInfo editor,
            long expectedGeneration,
            int nextAttempt) {
        long delayMs = nextAttempt == 1 ? 0L : RETRY_DELAY_MS * nextAttempt;
        postToMain(() -> attachIfReady(service, editor, expectedGeneration, nextAttempt), delayMs);
    }

    private static void detach(long expectedGeneration) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            detachIfGenerationMatches(expectedGeneration);
        } else {
            postToMain(() -> detachIfGenerationMatches(expectedGeneration), 0L);
        }
    }

    private static void detachIfGenerationMatches(long expectedGeneration) {
        synchronized (LOCK) {
            if (sessionGeneration != expectedGeneration) {
                return;
            }
        }
        detachNow();
    }

    private static void detachNow() {
        cancelPendingCallbacks();
        detachHeaderLayoutObserver();
        View current;
        synchronized (LOCK) {
            current = activeBar.get();
            activeBar.clear();
            activeHeaderHolder.clear();
            activeState = null;
            activeButtonSignature = "";
        }
        if (current != null) {
            runSafely(() -> current.setVisibility(View.GONE));
            runSafely(() -> {
                if (current.getParent() instanceof ViewGroup group) group.removeView(current);
            });
        }
    }

    static HeaderMountTarget resolveHeaderMountTarget(InputMethodService service) {
        if (service == null) {
            return null;
        }
        try {
            Dialog dialog = service.getWindow();
            if (dialog == null) {
                return null;
            }
            Window window = dialog.getWindow();
            if (window == null) {
                return null;
            }
            View decorView = window.getDecorView();
            if (decorView == null) {
                return null;
            }
            View inputArea = decorView.findViewById(android.R.id.inputArea);
            View root = decorView.findViewById(android.R.id.content);
            if (root == null) root = decorView;
            ViewGroup floating = GboardFloatingKeyboard.findKeys(root);
            View docked = inputArea != null ? inputArea : root;
            View headerHolder = findHeaderHolder(floating != null ? floating : docked);
            if (headerHolder == null) {
                return null;
            }
            ViewParent parent = headerHolder.getParent();
            if (!(parent instanceof LinearLayout keyboardHolder)
                    || keyboardHolder.getOrientation() != LinearLayout.VERTICAL) {
                return null;
            }
            return new HeaderMountTarget(root, keyboardHolder, headerHolder);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static View findHeaderHolder(View root) {
        if (root == null) {
            return null;
        }
        int cachedId = cachedHeaderHolderId;
        if (cachedId != 0) {
            View found = root.findViewById(cachedId);
            if (found != null && GboardFloatingKeyboard.visibleWithin(found, root) && isHeaderHolderView(found)) {
                return found;
            }
        }
        View visibleMatch = findHeaderHolderRecursive(root, true, 0);
        if (visibleMatch != null) {
            return visibleMatch;
        }
        if (cachedId != 0) {
            View found = root.findViewById(cachedId);
            if (found != null && isHeaderHolderView(found)) {
                return found;
            }
            cachedHeaderHolderId = 0;
        }
        return findHeaderHolderRecursive(root, false, 0);
    }

    private static View findHeaderHolderRecursive(View current, boolean requireVisible, int depth) {
        if (current == null || depth > 20) {
            return null;
        }
        if (requireVisible && (current.getVisibility() != View.VISIBLE || current.getAlpha() <= 0f)) {
            return null;
        }
        if (isHeaderHolderView(current)) {
            cachedHeaderHolderId = current.getId();
            return current;
        }
        if (current instanceof ViewGroup group) {
            for (int index = 0; index < group.getChildCount(); index++) {
                View found = findHeaderHolderRecursive(
                        group.getChildAt(index), requireVisible, depth + 1);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static boolean isHeaderHolderView(View view) {
        if (view == null || view.getId() == View.NO_ID) {
            return false;
        }
        try {
            return HEADER_HOLDER_ENTRY_NAME.equals(
                    view.getResources().getResourceEntryName(view.getId()));
        } catch (Resources.NotFoundException ignored) {
            return false;
        } catch (Throwable ignored) {
            return false;
        }
    }

    static HeaderMetrics measureHeaderMetrics(Context context, View headerHolder) {
        return measureHeaderMetrics(
                context,
                headerHolder,
                GboardSecondToolbarConfig.DEFAULT_ICON_SCALE_PERCENT,
                GboardSecondToolbarConfig.DEFAULT_ROW_HEIGHT_PERCENT);
    }

    static HeaderMetrics measureHeaderMetrics(
            Context context, View headerHolder, int iconScalePercent, int rowHeightPercent) {
        int baseBarHeightPx = dp(context, DEFAULT_BAR_HEIGHT_DP);
        if (headerHolder != null) {
            int measuredBarHeight = headerHolder.getHeight();
            if (measuredBarHeight <= 0 && headerHolder.getLayoutParams() != null) {
                measuredBarHeight = headerHolder.getLayoutParams().height;
            }
            if (measuredBarHeight > 0) {
                baseBarHeightPx = clamp(
                        measuredBarHeight,
                        dp(context, MIN_BASE_BAR_HEIGHT_DP),
                        dp(context, MAX_BASE_BAR_HEIGHT_DP));
            }
        }
        int baseIconSizePx = resolveBaseIconSizePx(context, headerHolder, baseBarHeightPx);

        int safeRowPct = GboardSecondToolbarConfig.sanitizeRowHeightPercent(rowHeightPercent);
        int safeIconPct = GboardSecondToolbarConfig.sanitizeIconScalePercent(iconScalePercent);
        int iconSizePx = clamp(
                Math.round(baseIconSizePx * (safeIconPct / 100f)),
                dp(context, MIN_CUSTOM_ICON_SIZE_DP),
                dp(context, MAX_CUSTOM_ICON_SIZE_DP));
        // 0% = flush to icon (no extra vertical padding), 100% = native header height, >100% = taller.
        int tightBarHeightPx = Math.max(dp(context, MIN_CUSTOM_BAR_HEIGHT_DP), iconSizePx);
        int referenceBarHeightPx = Math.max(tightBarHeightPx, baseBarHeightPx);
        int rawBarHeightPx;
        if (safeRowPct <= GboardSecondToolbarConfig.DEFAULT_ROW_HEIGHT_PERCENT) {
            rawBarHeightPx = Math.round(
                    tightBarHeightPx
                            + (referenceBarHeightPx - tightBarHeightPx) * (safeRowPct / 100f));
        } else {
            rawBarHeightPx = Math.round(referenceBarHeightPx * (safeRowPct / 100f));
        }
        int barHeightPx = clamp(
                rawBarHeightPx,
                tightBarHeightPx,
                Math.max(tightBarHeightPx, dp(context, MAX_CUSTOM_BAR_HEIGHT_DP)));
        return new HeaderMetrics(barHeightPx, iconSizePx);
    }

    private static int resolveBaseIconSizePx(Context context, View headerHolder, int baseBarHeightPx) {
        float density = context != null ? context.getResources().getDisplayMetrics().density : 1f;
        if (headerHolder != null) {
            int measuredIcon = findOfficialIconSizePx(headerHolder, context);
            if (measuredIcon > 0) {
                int clamped = clamp(
                        measuredIcon,
                        dp(context, MIN_OFFICIAL_ICON_SIZE_DP),
                        dp(context, MAX_OFFICIAL_ICON_SIZE_DP));
                cachedOfficialIconSizePx = clamped;
                cachedOfficialIconDensity = density;
                return clamped;
            }
        }
        if (cachedOfficialIconSizePx > 0 && Math.abs(cachedOfficialIconDensity - density) < 0.01f) {
            return cachedOfficialIconSizePx;
        }
        return clamp(
                Math.round(baseBarHeightPx * FALLBACK_ICON_TO_BAR_HEIGHT_RATIO),
                dp(context, MIN_FALLBACK_ICON_SIZE_DP),
                dp(context, MAX_FALLBACK_ICON_SIZE_DP));
    }

    private static int findOfficialIconSizePx(View root, Context context) {
        int minPx = dp(context, MIN_OFFICIAL_ICON_SIZE_DP);
        int maxPx = dp(context, 34);
        int regularAp = findIconSizeRecursive(root, minPx, maxPx, true, true, 0);
        if (regularAp > 0) {
            return regularAp;
        }
        int anyAp = findIconSizeRecursive(root, minPx, maxPx, true, false, 0);
        if (anyAp > 0) {
            return anyAp;
        }
        return findIconSizeRecursive(root, minPx, maxPx, false, false, 0);
    }

    private static int findIconSizeRecursive(
            View current,
            int minPx,
            int maxPx,
            boolean requireAccessPointTag,
            boolean excludeEntryIcon,
            int depth) {
        if (current == null || depth > 14 || current.getVisibility() != View.VISIBLE) {
            return 0;
        }
        if (current instanceof ImageView imageView && imageView.getDrawable() != null) {
            Object tag = imageView.getTag();
            String tagStr = tag instanceof String s ? s : "";
            boolean hasApTag = tagStr.contains(ACCESS_POINT_ICON_TAG_MARKER);
            boolean isEntry = tagStr.contains(".entry");
            if ((!requireAccessPointTag || hasApTag) && (!excludeEntryIcon || !isEntry)) {
                int visualSize = measureImageViewVisualSizePx(imageView);
                if (visualSize >= minPx && visualSize <= maxPx) {
                    return visualSize;
                }
            }
        }
        if (current instanceof ViewGroup group) {
            for (int index = 0; index < group.getChildCount(); index++) {
                int found = findIconSizeRecursive(
                        group.getChildAt(index),
                        minPx,
                        maxPx,
                        requireAccessPointTag,
                        excludeEntryIcon,
                        depth + 1);
                if (found > 0) {
                    return found;
                }
            }
        }
        return 0;
    }

    private static int measureImageViewVisualSizePx(ImageView imageView) {
        int contentHeight = imageView.getHeight()
                - imageView.getPaddingTop()
                - imageView.getPaddingBottom();
        if (contentHeight <= 0 && imageView.getLayoutParams() != null) {
            int lpHeight = imageView.getLayoutParams().height;
            if (lpHeight > 0) {
                contentHeight = lpHeight
                        - imageView.getPaddingTop()
                        - imageView.getPaddingBottom();
            }
        }
        int contentWidth = imageView.getWidth()
                - imageView.getPaddingLeft()
                - imageView.getPaddingRight();
        if (contentWidth <= 0 && imageView.getLayoutParams() != null) {
            int lpWidth = imageView.getLayoutParams().width;
            if (lpWidth > 0) {
                contentWidth = lpWidth
                        - imageView.getPaddingLeft()
                        - imageView.getPaddingRight();
            }
        }
        int contentSize;
        if (contentHeight > 0 && contentWidth > 0) {
            contentSize = Math.min(contentHeight, contentWidth);
        } else {
            contentSize = Math.max(contentHeight, contentWidth);
        }
        if (contentSize <= 0) {
            return 0;
        }
        ImageView.ScaleType scaleType = imageView.getScaleType();
        if (scaleType == ImageView.ScaleType.CENTER_INSIDE
                || scaleType == ImageView.ScaleType.CENTER) {
            Drawable drawable = imageView.getDrawable();
            if (drawable != null) {
                int intrinsicH = drawable.getIntrinsicHeight();
                int intrinsicW = drawable.getIntrinsicWidth();
                int intrinsicMax = Math.max(intrinsicH, intrinsicW);
                if (intrinsicMax > 0 && intrinsicMax < contentSize) {
                    return intrinsicMax;
                }
            }
        }
        return contentSize;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    static boolean syncHeaderAppearance(View toolbarView, View headerHolder, int iconSizePx) {
        if (toolbarView == null || headerHolder == null) {
            return false;
        }
        syncHeaderBackground(toolbarView, headerHolder);
        boolean alignedLive = syncHeaderAlignment(
                toolbarView, headerHolder, iconSizePx, GboardSecondToolbarConfig.DEFAULT_ALIGNMENT);
        boolean tintedLive = syncHeaderIconTint(toolbarView, headerHolder);
        return alignedLive && tintedLive && headerHolder.getWidth() > 0;
    }

    static boolean syncHeaderAppearance(View toolbarView, View headerHolder, ToolbarState state) {
        if (toolbarView == null || headerHolder == null) {
            return false;
        }
        int iconScale = state != null
                ? state.iconScalePercent
                : GboardSecondToolbarConfig.DEFAULT_ICON_SCALE_PERCENT;
        int rowHeightScale = state != null
                ? state.rowHeightPercent
                : GboardSecondToolbarConfig.DEFAULT_ROW_HEIGHT_PERCENT;
        String alignmentMode = state != null
                ? state.alignment
                : GboardSecondToolbarConfig.DEFAULT_ALIGNMENT;
        int visibleCount = state != null
                ? state.visibleCount
                : GboardSecondToolbarConfig.DEFAULT_VISIBLE_COUNT;
        HeaderMetrics metrics = measureHeaderMetrics(
                toolbarView.getContext(), headerHolder, iconScale, rowHeightScale);
        applyHeaderMetrics(toolbarView, metrics);
        syncHeaderBackground(toolbarView, headerHolder);
        boolean alignedLive = syncHeaderAlignment(
                toolbarView, headerHolder, metrics.iconSizePx, alignmentMode, visibleCount);
        boolean tintedLive = syncHeaderIconTint(toolbarView, headerHolder);
        return alignedLive && tintedLive && headerHolder.getWidth() > 0;
    }

    static void applyHeaderMetrics(View toolbarView, HeaderMetrics metrics) {
        if (toolbarView == null || metrics == null) {
            return;
        }
        Context context = toolbarView.getContext();
        ViewGroup.LayoutParams barLp = toolbarView.getLayoutParams();
        if (barLp != null && barLp.height != metrics.barHeightPx) {
            barLp.height = metrics.barHeightPx;
            toolbarView.setLayoutParams(barLp);
        }
        View container = toolbarView.findViewWithTag(BUTTONS_CONTAINER_TAG);
        if (!(container instanceof ViewGroup buttonsRow)) {
            return;
        }
        int buttonHeight = resolveButtonHeightPx(context, metrics.barHeightPx);
        boolean changed = false;
        for (int index = 0; index < buttonsRow.getChildCount(); index++) {
            View item = buttonsRow.getChildAt(index);
            ViewGroup.LayoutParams itemLp = item.getLayoutParams();
            if (itemLp != null && itemLp.height != buttonHeight) {
                itemLp.height = buttonHeight;
                item.setLayoutParams(itemLp);
                changed = true;
            }
            if (item instanceof ViewGroup itemGroup && itemGroup.getChildCount() > 0) {
                View content = itemGroup.getChildAt(0);
                if (content instanceof ImageView iconView) {
                    ViewGroup.LayoutParams iconLp = iconView.getLayoutParams();
                    if (iconLp != null
                            && (iconLp.width != metrics.iconSizePx
                            || iconLp.height != metrics.iconSizePx)) {
                        iconLp.width = metrics.iconSizePx;
                        iconLp.height = metrics.iconSizePx;
                        iconView.setLayoutParams(iconLp);
                        changed = true;
                    }
                }
            }
        }
        if (changed) {
            buttonsRow.requestLayout();
        }
    }

    private static int resolveButtonHeightPx(Context context, int barHeightPx) {
        return Math.max(dp(context, MIN_CUSTOM_BAR_HEIGHT_DP), barHeightPx);
    }

    private static int resolveRippleRadiusPx(Context context, int buttonHeightPx) {
        return Math.min(dp(context, 18), Math.max(dp(context, 8), buttonHeightPx / 2));
    }

    static void syncHeaderBackground(View toolbarView, View headerHolder) {
        if (toolbarView == null || headerHolder == null) {
            return;
        }
        Resources resources = toolbarView.getResources();
        Drawable holderBackground = cloneDrawable(headerHolder.getBackground(), resources);
        toolbarView.setBackground(holderBackground);

        View surfaceView = toolbarView.findViewWithTag(SURFACE_TAG);
        if (surfaceView != null) {
            Drawable headerAreaSource = findHeaderAreaBackground(headerHolder);
            Drawable headerAreaBackground = cloneDrawable(headerAreaSource, resources);
            if (headerAreaBackground == null && headerAreaSource != null) {
                Integer fallbackColor = extractSolidColor(headerAreaSource);
                if (fallbackColor != null) {
                    ColorDrawable solid = new ColorDrawable(fallbackColor.intValue());
                    solid.setAlpha(headerAreaSource.getAlpha());
                    headerAreaBackground = solid;
                }
            }
            surfaceView.setBackground(headerAreaBackground);
        }
    }

    static boolean syncHeaderAlignment(View toolbarView, View headerHolder, int iconSizePx) {
        return syncHeaderAlignment(
                toolbarView,
                headerHolder,
                iconSizePx,
                GboardSecondToolbarConfig.DEFAULT_ALIGNMENT,
                GboardSecondToolbarConfig.DEFAULT_VISIBLE_COUNT);
    }

    static boolean syncHeaderAlignment(
            View toolbarView, View headerHolder, int iconSizePx, String alignmentMode) {
        return syncHeaderAlignment(
                toolbarView,
                headerHolder,
                iconSizePx,
                alignmentMode,
                GboardSecondToolbarConfig.DEFAULT_VISIBLE_COUNT);
    }

    static boolean syncHeaderAlignment(
            View toolbarView,
            View headerHolder,
            int iconSizePx,
            String alignmentMode,
            int visibleCount) {
        if (toolbarView == null || headerHolder == null) {
            return false;
        }
        String mode = GboardSecondToolbarConfig.sanitizeAlignment(alignmentMode);
        int safeVisibleCount = GboardSecondToolbarConfig.sanitizeVisibleCount(visibleCount);
        int headerWidth = headerHolder.getWidth();
        if (safeVisibleCount != GboardSecondToolbarConfig.VISIBLE_COUNT_MATCH_PRIMARY) {
            if (headerWidth <= 0) {
                return false;
            }
            int slotWidth = resolveIndependentSlotWidthPx(
                    toolbarView.getContext(), headerWidth, iconSizePx, safeVisibleCount);
            applyHeaderAlignment(
                    toolbarView,
                    new HeaderAlignment(headerWidth, slotWidth * 0.5f, slotWidth),
                    iconSizePx,
                    mode,
                    safeVisibleCount);
            return true;
        }
        HeaderAlignment live = measureHeaderAlignment(headerHolder);
        HeaderAlignment effective = live;
        if (live != null) {
            cachedHeaderAlignment = live;
        } else {
            HeaderAlignment cached = cachedHeaderAlignment;
            if (cached != null && headerWidth > 0 && cached.headerWidthPx == headerWidth) {
                effective = cached;
            }
        }
        if (effective != null) {
            applyHeaderAlignment(toolbarView, effective, iconSizePx, mode, safeVisibleCount);
        } else if (!GboardSecondToolbarConfig.ALIGNMENT_LEFT.equals(mode)) {
            int fallbackStep = Math.max(
                    dp(toolbarView.getContext(), SCROLL_BUTTON_WIDTH_DP),
                    iconSizePx + dp(toolbarView.getContext(), 24));
            applyHeaderAlignment(
                    toolbarView,
                    new HeaderAlignment(headerWidth, fallbackStep * 0.5f, fallbackStep),
                    iconSizePx,
                    mode,
                    safeVisibleCount);
        }
        return live != null;
    }

    static int resolveIndependentSlotWidthPx(
            Context context, int viewportWidth, int iconSizePx, int visibleCount) {
        int safeIconSize = Math.max(0, iconSizePx);
        int safeVisibleCount = GboardSecondToolbarConfig.sanitizeVisibleCount(visibleCount);
        int padH = dp(context, 4);
        int minSlot = Math.max(dp(context, 32), safeIconSize + dp(context, 8));
        int fallbackSlot = Math.max(
                dp(context, SCROLL_BUTTON_WIDTH_DP),
                safeIconSize + dp(context, 24));
        if (viewportWidth <= 0
                || safeVisibleCount <= GboardSecondToolbarConfig.VISIBLE_COUNT_MATCH_PRIMARY) {
            return Math.max(minSlot, fallbackSlot);
        }
        int usableWidth = Math.max(0, viewportWidth - padH * 2);
        if (usableWidth <= 0) {
            return Math.max(minSlot, fallbackSlot);
        }
        return Math.max(minSlot, usableWidth / safeVisibleCount);
    }

    static HeaderAlignment measureHeaderAlignment(View headerHolder) {
        if (headerHolder == null) {
            return null;
        }
        int headerWidth = headerHolder.getWidth();
        if (headerWidth <= 0) {
            return null;
        }
        Context context = headerHolder.getContext();
        List<Float> rawCenters = new ArrayList<>();
        collectOfficialIconCenters(headerHolder, headerHolder, rawCenters, 0);
        if (rawCenters.size() < 2) {
            return null;
        }
        Collections.sort(rawCenters);
        float minDedupeDistance = dp(context, 16);
        List<Float> centers = new ArrayList<>(rawCenters.size());
        for (float centerX : rawCenters) {
            if (centers.isEmpty()
                    || centerX - centers.get(centers.size() - 1) >= minDedupeDistance) {
                centers.add(centerX);
            }
        }
        if (centers.size() < 2) {
            return null;
        }
        float minStep = dp(context, 32);
        float maxStep = dp(context, 96);
        List<Float> deltas = new ArrayList<>(centers.size() - 1);
        for (int index = 0; index < centers.size() - 1; index++) {
            float delta = centers.get(index + 1) - centers.get(index);
            if (delta >= minStep && delta <= maxStep) {
                deltas.add(delta);
            }
        }
        if (deltas.isEmpty()) {
            return null;
        }
        Collections.sort(deltas);
        float medianStep = deltas.get(deltas.size() / 2);
        int stepPx = Math.max(dp(context, 36), Math.round(medianStep));
        float firstCenterX = centers.get(0);
        // If slot 0 (e.g. the leftmost menu icon) wasn't matched as an ImageView, extrapolate
        // back to column 0 using the exact official pitch so columns still line up 1-to-1.
        while (firstCenterX - stepPx >= stepPx * 0.25f) {
            firstCenterX -= stepPx;
        }
        if (firstCenterX < dp(context, 12) || firstCenterX >= headerWidth) {
            return null;
        }
        return new HeaderAlignment(headerWidth, firstCenterX, stepPx);
    }

    private static void collectOfficialIconCenters(
            View current, View headerHolder, List<Float> outCenters, int depth) {
        if (current == null || depth > 14 || current.getVisibility() != View.VISIBLE) {
            return;
        }
        if (current instanceof ImageView imageView
                && imageView.getDrawable() != null
                && imageView.getWidth() > 0
                && imageView.getHeight() > 0) {
            Object tag = imageView.getTag();
            String tagStr = tag instanceof String s ? s : "";
            if (tagStr.contains(".icon") && !tagStr.contains(".background-icon")) {
                Float centerX = centerXRelativeTo(imageView, headerHolder);
                if (centerX != null && centerX > 0f && centerX < headerHolder.getWidth()) {
                    outCenters.add(centerX);
                }
            }
        }
        if (current instanceof ViewGroup group) {
            for (int index = 0; index < group.getChildCount(); index++) {
                collectOfficialIconCenters(group.getChildAt(index), headerHolder, outCenters, depth + 1);
            }
        }
    }

    private static Float centerXRelativeTo(View view, View ancestor) {
        if (view == null || ancestor == null) {
            return null;
        }
        float x = view.getWidth() * 0.5f;
        View current = view;
        int guard = 0;
        while (current != null && current != ancestor && guard++ < 24) {
            if (current.getVisibility() != View.VISIBLE) {
                return null;
            }
            x += current.getLeft() + current.getTranslationX();
            ViewParent parent = current.getParent();
            current = parent instanceof View parentView ? parentView : null;
        }
        return current == ancestor ? Float.valueOf(x) : null;
    }

    static void applyHeaderAlignment(
            View toolbarView, HeaderAlignment alignment, int iconSizePx) {
        applyHeaderAlignment(
                toolbarView,
                alignment,
                iconSizePx,
                GboardSecondToolbarConfig.DEFAULT_ALIGNMENT,
                GboardSecondToolbarConfig.VISIBLE_COUNT_MATCH_PRIMARY);
    }

    static void applyHeaderAlignment(
            View toolbarView, HeaderAlignment alignment, int iconSizePx, String alignmentMode) {
        applyHeaderAlignment(
                toolbarView,
                alignment,
                iconSizePx,
                alignmentMode,
                GboardSecondToolbarConfig.VISIBLE_COUNT_MATCH_PRIMARY);
    }

    static void applyHeaderAlignment(
            View toolbarView,
            HeaderAlignment alignment,
            int iconSizePx,
            String alignmentMode,
            int visibleCount) {
        if (toolbarView == null || alignment == null) {
            return;
        }
        View surface = toolbarView.findViewWithTag(SURFACE_TAG);
        View container = toolbarView.findViewWithTag(BUTTONS_CONTAINER_TAG);
        if (!(container instanceof LinearLayout buttonsRow) || buttonsRow.getChildCount() == 0) {
            return;
        }
        String mode = GboardSecondToolbarConfig.sanitizeAlignment(alignmentMode);
        int safeVisibleCount = GboardSecondToolbarConfig.sanitizeVisibleCount(visibleCount);
        boolean syncPrimary = safeVisibleCount == GboardSecondToolbarConfig.VISIBLE_COUNT_MATCH_PRIMARY;
        Context context = toolbarView.getContext();
        int stepPx = alignment.stepPx;
        if (stepPx <= 0) {
            return;
        }
        int childCount = buttonsRow.getChildCount();
        int viewportWidth = alignment.headerWidthPx > 0
                ? alignment.headerWidthPx
                : (surface != null ? surface.getWidth() : 0);
        boolean changed = false;

        if (GboardSecondToolbarConfig.ALIGNMENT_CENTER.equals(mode)) {
            int maxFitFallback = syncPrimary ? EVEN_DISTRIBUTE_MAX_BUTTONS : safeVisibleCount;
            boolean fits = viewportWidth <= 0
                    ? childCount <= maxFitFallback
                    : (syncPrimary || childCount <= safeVisibleCount)
                    && (long) childCount * stepPx <= viewportWidth;
            if (surface instanceof HorizontalScrollView scrollView
                    && scrollView.isFillViewport() != fits) {
                scrollView.setFillViewport(fits);
                changed = true;
            }
            int targetGravity = fits
                    ? Gravity.CENTER
                    : (Gravity.CENTER_VERTICAL | Gravity.START);
            buttonsRow.setGravity(targetGravity);
            int padH = fits ? 0 : dp(context, 4);
            if (buttonsRow.getPaddingStart() != padH || buttonsRow.getPaddingEnd() != padH) {
                buttonsRow.setPaddingRelative(padH, 0, padH, 0);
                changed = true;
            }
            for (int index = 0; index < childCount; index++) {
                View child = buttonsRow.getChildAt(index);
                if (child.getPaddingStart() != 0 || child.getPaddingEnd() != 0) {
                    child.setPaddingRelative(0, 0, 0, 0);
                    changed = true;
                }
                if (updateButtonWidth(child, stepPx)) {
                    changed = true;
                }
            }
            if (changed) {
                buttonsRow.requestLayout();
            }
            return;
        }

        if (GboardSecondToolbarConfig.ALIGNMENT_EVEN.equals(mode)) {
            int padH = dp(context, 4);
            boolean fits;
            if (syncPrimary) {
                int minSlotWidth = Math.max(dp(context, 44), iconSizePx + dp(context, 16));
                fits = viewportWidth <= 0
                        ? childCount <= EVEN_DISTRIBUTE_MAX_BUTTONS
                        : childCount * minSlotWidth + padH * 2 <= viewportWidth;
            } else {
                int minSlotWidth = Math.max(dp(context, 32), iconSizePx + dp(context, 8));
                fits = childCount <= safeVisibleCount
                        && (viewportWidth <= 0
                        || childCount * minSlotWidth + padH * 2 <= viewportWidth);
            }
            if (surface instanceof HorizontalScrollView scrollView
                    && scrollView.isFillViewport() != fits) {
                scrollView.setFillViewport(fits);
                changed = true;
            }
            buttonsRow.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
            if (buttonsRow.getPaddingStart() != padH || buttonsRow.getPaddingEnd() != padH) {
                buttonsRow.setPaddingRelative(padH, 0, padH, 0);
                changed = true;
            }
            for (int index = 0; index < childCount; index++) {
                View child = buttonsRow.getChildAt(index);
                if (child.getPaddingStart() != 0 || child.getPaddingEnd() != 0) {
                    child.setPaddingRelative(0, 0, 0, 0);
                    changed = true;
                }
                if (fits) {
                    if (updateButtonWeight(child, 1f)) {
                        changed = true;
                    }
                } else if (updateButtonWidth(child, stepPx)) {
                    changed = true;
                }
            }
            if (changed) {
                buttonsRow.requestLayout();
            }
            return;
        }

        // ALIGNMENT_LEFT: independent fixed-count slot width, or 1-to-1 primary toolbar columns when synced.
        if (surface instanceof HorizontalScrollView scrollView && scrollView.isFillViewport()) {
            scrollView.setFillViewport(false);
            changed = true;
        }
        buttonsRow.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        if (!syncPrimary) {
            int padH = dp(context, 4);
            if (buttonsRow.getPaddingStart() != padH || buttonsRow.getPaddingEnd() != padH) {
                buttonsRow.setPaddingRelative(padH, 0, padH, 0);
                changed = true;
            }
            for (int index = 0; index < childCount; index++) {
                View child = buttonsRow.getChildAt(index);
                if (child.getPaddingStart() != 0 || child.getPaddingEnd() != 0) {
                    child.setPaddingRelative(0, 0, 0, 0);
                    changed = true;
                }
                if (updateButtonWidth(child, stepPx)) {
                    changed = true;
                }
            }
            if (changed) {
                buttonsRow.requestLayout();
            }
            return;
        }
        int startOffset = Math.round(alignment.firstCenterX - stepPx * 0.5f);
        if (startOffset >= 0) {
            if (buttonsRow.getPaddingStart() != startOffset
                    || buttonsRow.getPaddingEnd() != startOffset) {
                buttonsRow.setPaddingRelative(startOffset, 0, startOffset, 0);
                changed = true;
            }
            for (int index = 0; index < childCount; index++) {
                View child = buttonsRow.getChildAt(index);
                if (child.getPaddingStart() != 0 || child.getPaddingEnd() != 0) {
                    child.setPaddingRelative(0, 0, 0, 0);
                    changed = true;
                }
                if (updateButtonWidth(child, stepPx)) {
                    changed = true;
                }
            }
        } else {
            int maxShift = Math.max(0, (stepPx - iconSizePx - dp(context, 4)) / 2);
            int shift = Math.min(-startOffset, maxShift);
            if (buttonsRow.getPaddingStart() != 0 || buttonsRow.getPaddingEnd() != 0) {
                buttonsRow.setPaddingRelative(0, 0, 0, 0);
                changed = true;
            }
            for (int index = 0; index < childCount; index++) {
                View child = buttonsRow.getChildAt(index);
                if (index == 0) {
                    if (child.getPaddingStart() != 0 || child.getPaddingEnd() != shift) {
                        child.setPaddingRelative(0, 0, shift, 0);
                        changed = true;
                    }
                    if (updateButtonWidth(child, stepPx - shift)) {
                        changed = true;
                    }
                } else {
                    if (child.getPaddingStart() != 0 || child.getPaddingEnd() != 0) {
                        child.setPaddingRelative(0, 0, 0, 0);
                        changed = true;
                    }
                    if (updateButtonWidth(child, stepPx)) {
                        changed = true;
                    }
                }
            }
        }
        if (changed) {
            buttonsRow.requestLayout();
        }
    }

    private static boolean updateButtonWeight(View child, float weight) {
        ViewGroup.LayoutParams lp = child.getLayoutParams();
        if (lp instanceof LinearLayout.LayoutParams linearLp) {
            if (linearLp.width != 0 || linearLp.weight != weight) {
                linearLp.width = 0;
                linearLp.weight = weight;
                child.setLayoutParams(linearLp);
                return true;
            }
        }
        return false;
    }

    private static boolean updateButtonWidth(View child, int widthPx) {
        ViewGroup.LayoutParams lp = child.getLayoutParams();
        if (lp instanceof LinearLayout.LayoutParams linearLp) {
            if (linearLp.width != widthPx || linearLp.weight != 0f) {
                linearLp.width = widthPx;
                linearLp.weight = 0f;
                child.setLayoutParams(linearLp);
                return true;
            }
        } else if (lp != null && lp.width != widthPx) {
            lp.width = widthPx;
            child.setLayoutParams(lp);
            return true;
        }
        return false;
    }

    static boolean syncHeaderIconTint(View toolbarView, View headerHolder) {
        if (toolbarView == null || headerHolder == null) {
            return false;
        }
        int uiMode = nightUiMode(toolbarView.getContext());
        Integer liveTint = extractOfficialIconTint(headerHolder);
        Integer effectiveTint = liveTint;
        if (liveTint != null) {
            cachedIconTintColor = liveTint;
            cachedIconTintUiMode = uiMode;
        } else if (cachedIconTintUiMode == uiMode) {
            effectiveTint = cachedIconTintColor;
        }
        if (effectiveTint != null) {
            applyToolbarIconTint(toolbarView, effectiveTint.intValue());
        }
        return liveTint != null;
    }

    private static int nightUiMode(Context context) {
        if (context == null) {
            return Configuration.UI_MODE_NIGHT_UNDEFINED;
        }
        return context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
    }

    static Integer extractOfficialIconTint(View headerHolder) {
        if (headerHolder == null) {
            return null;
        }
        ImageView preferred = findOfficialAccessPointIconView(headerHolder, true, 0);
        if (preferred != null) {
            Integer color = extractImageViewTintColor(preferred);
            if (color != null) {
                return color;
            }
        }
        ImageView fallback = findOfficialAccessPointIconView(headerHolder, false, 0);
        if (fallback != null && fallback != preferred) {
            return extractImageViewTintColor(fallback);
        }
        return null;
    }

    private static ImageView findOfficialAccessPointIconView(
            View current, boolean excludeEntryIcon, int depth) {
        if (current == null || depth > 14 || current.getVisibility() != View.VISIBLE) {
            return null;
        }
        if (current instanceof ImageView imageView && imageView.getDrawable() != null) {
            Object tag = imageView.getTag();
            String tagStr = tag instanceof String s ? s : "";
            if (tagStr.contains(ACCESS_POINT_ICON_TAG_MARKER)
                    && (!excludeEntryIcon
                    || (!tagStr.contains(".entry")
                    && imageView.isEnabled()
                    && imageView.getAlpha() >= 0.85f))) {
                return imageView;
            }
        }
        if (current instanceof ViewGroup group) {
            for (int index = 0; index < group.getChildCount(); index++) {
                ImageView found = findOfficialAccessPointIconView(
                        group.getChildAt(index), excludeEntryIcon, depth + 1);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    static Integer extractImageViewTintColor(ImageView imageView) {
        if (imageView == null) {
            return null;
        }
        ColorStateList tintList = imageView.getImageTintList();
        if (tintList != null) {
            int color = tintList.getColorForState(
                    imageView.getDrawableState(), tintList.getDefaultColor());
            if (Color.alpha(color) >= 32) {
                return Integer.valueOf(color);
            }
        }
        ColorFilter filter = imageView.getColorFilter();
        Drawable drawable = imageView.getDrawable();
        if (filter == null && drawable != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            filter = drawable.getColorFilter();
        }
        if (filter != null) {
            Integer filtered = extractColorFromFilter(filter);
            if (filtered != null) {
                return filtered;
            }
        }
        if (drawable != null) {
            Integer direct = extractSolidColor(drawable);
            if (direct != null && Color.alpha(direct.intValue()) >= 32) {
                return direct;
            }
            return sampleDrawableForegroundColor(drawable);
        }
        return null;
    }

    private static Integer extractColorFromFilter(ColorFilter filter) {
        if (filter == null) {
            return null;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                && filter instanceof BlendModeColorFilter bmcf) {
            int color = bmcf.getColor();
            if (Color.alpha(color) >= 32) {
                return Integer.valueOf(color);
            }
        }
        Bitmap probe = null;
        try {
            probe = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(probe);
            Paint paint = new Paint();
            paint.setColor(Color.WHITE);
            paint.setColorFilter(filter);
            canvas.drawRect(0f, 0f, 1f, 1f, paint);
            int pixel = probe.getPixel(0, 0);
            return Color.alpha(pixel) >= 32 ? Integer.valueOf(pixel) : null;
        } catch (Throwable ignored) {
            return null;
        } finally {
            if (probe != null) {
                probe.recycle();
            }
        }
    }

    private static Integer sampleDrawableForegroundColor(Drawable drawable) {
        if (drawable == null) {
            return null;
        }
        final int size = 24;
        Bitmap bitmap = null;
        // Clone before setting bounds whenever possible so we never invalidate Gboard's live header.
        Drawable sampleTarget = drawable;
        boolean cloned = false;
        try {
            Drawable.ConstantState cs = drawable.getConstantState();
            if (cs != null) {
                Drawable copy = cs.newDrawable();
                if (copy != null) {
                    sampleTarget = copy.mutate();
                    sampleTarget.setAlpha(drawable.getAlpha());
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP
                            && drawable.getColorFilter() != null) {
                        sampleTarget.setColorFilter(drawable.getColorFilter());
                    }
                    cloned = true;
                }
            }
        } catch (Throwable ignored) {
        }
        Rect savedBounds = cloned ? null : new Rect(drawable.getBounds());
        try {
            bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bitmap);
            sampleTarget.setBounds(0, 0, size, size);
            sampleTarget.draw(canvas);
            int maxAlpha = 0;
            int[] pixels = new int[size * size];
            bitmap.getPixels(pixels, 0, size, 0, 0, size, size);
            for (int pixel : pixels) {
                int alpha = Color.alpha(pixel);
                if (alpha > maxAlpha) {
                    maxAlpha = alpha;
                }
            }
            if (maxAlpha < 32) {
                return null;
            }
            int threshold = Math.max(32, Math.round(maxAlpha * 0.75f));
            long rSum = 0;
            long gSum = 0;
            long bSum = 0;
            long aSum = 0;
            int count = 0;
            for (int pixel : pixels) {
                int alpha = Color.alpha(pixel);
                if (alpha >= threshold) {
                    rSum += Color.red(pixel);
                    gSum += Color.green(pixel);
                    bSum += Color.blue(pixel);
                    aSum += alpha;
                    count++;
                }
            }
            if (count == 0) {
                return null;
            }
            return Integer.valueOf(Color.argb(
                    (int) (aSum / count),
                    (int) (rSum / count),
                    (int) (gSum / count),
                    (int) (bSum / count)));
        } catch (Throwable ignored) {
            return null;
        } finally {
            if (savedBounds != null) {
                try {
                    drawable.setBounds(savedBounds);
                } catch (Throwable ignored) {
                }
            }
            if (bitmap != null) {
                bitmap.recycle();
            }
        }
    }

    private static Integer extractSolidColor(Drawable source) {
        Drawable current = source;
        for (int depth = 0; depth < 8 && current != null; depth++) {
            if (current instanceof ColorDrawable colorDrawable) {
                return Integer.valueOf(colorDrawable.getColor());
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N
                    && current instanceof GradientDrawable gradient) {
                ColorStateList colors = gradient.getColor();
                if (colors != null) {
                    return Integer.valueOf(colors.getColorForState(
                            gradient.getState(), colors.getDefaultColor()));
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                    && current instanceof DrawableWrapper wrapper) {
                current = wrapper.getDrawable();
                continue;
            }
            break;
        }
        return null;
    }

    private static void applyToolbarIconTint(View toolbarView, int tintColor) {
        View container = toolbarView.findViewWithTag(BUTTONS_CONTAINER_TAG);
        if (!(container instanceof ViewGroup buttonsRow)) {
            return;
        }
        int rippleColor = (tintColor & 0x00FFFFFF) | 0x26000000;
        ColorStateList rippleColors = ColorStateList.valueOf(rippleColor);
        int rippleRadius = dp(toolbarView.getContext(), 18);
        for (int index = 0; index < buttonsRow.getChildCount(); index++) {
            View item = buttonsRow.getChildAt(index);
            Drawable bg = item.getBackground();
            if (bg instanceof RippleDrawable ripple) {
                ripple.setColor(rippleColors);
            } else {
                item.setBackground(circleRipple(rippleColor, rippleRadius));
            }
            if (item instanceof ViewGroup itemGroup && itemGroup.getChildCount() > 0) {
                View content = itemGroup.getChildAt(0);
                if (content instanceof ImageView iconView) {
                    Drawable drawable = iconView.getDrawable();
                    if (drawable != null) {
                        drawable.mutate().setColorFilter(tintColor, PorterDuff.Mode.SRC_IN);
                        iconView.invalidate();
                    }
                } else if (content instanceof TextView textView) {
                    if (textView.getCurrentTextColor() != tintColor) {
                        textView.setTextColor(tintColor);
                    }
                }
            }
        }
    }

    static Drawable findHeaderAreaBackground(View headerHolder) {
        if (headerHolder == null) {
            return null;
        }
        Drawable tagged = findHeaderAreaBackgroundRecursive(headerHolder, true, 0);
        if (tagged != null) {
            return tagged;
        }
        return findHeaderAreaBackgroundRecursive(headerHolder, false, 0);
    }

    private static Drawable findHeaderAreaBackgroundRecursive(
            View current, boolean requireHeaderAreaTag, int depth) {
        if (current == null || depth > 10 || current.getVisibility() != View.VISIBLE) {
            return null;
        }
        if (depth > 0) {
            Drawable bg = current.getBackground();
            if (bg != null && !(bg instanceof RippleDrawable)) {
                Object tag = current.getTag();
                String tagStr = tag instanceof String s ? s : "";
                if (requireHeaderAreaTag) {
                    if (tagStr.contains(HEADER_AREA_TAG_MARKER)) {
                        return bg;
                    }
                } else if (!(current instanceof ImageView)
                        && !(current instanceof TextView)
                        && !tagStr.contains(".for-access-point")) {
                    return bg;
                }
            }
        }
        if (current instanceof ViewGroup group) {
            for (int index = 0; index < group.getChildCount(); index++) {
                Drawable found = findHeaderAreaBackgroundRecursive(
                        group.getChildAt(index), requireHeaderAreaTag, depth + 1);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static Drawable cloneDrawable(Drawable source, Resources resources) {
        if (source == null) {
            return null;
        }
        try {
            Drawable copy = null;
            Drawable.ConstantState state = source.getConstantState();
            if (state != null) {
                copy = state.newDrawable(resources);
            } else if (source instanceof ColorDrawable colorDrawable) {
                copy = new ColorDrawable(colorDrawable.getColor());
            }
            if (copy == null) {
                return null;
            }
            copy = copy.mutate();
            int sourceAlpha = source.getAlpha();
            if (copy.getAlpha() != sourceAlpha) {
                copy.setAlpha(sourceAlpha);
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                ColorFilter filter = source.getColorFilter();
                if (filter != null) {
                    copy.setColorFilter(filter);
                }
            }
            return copy;
        } catch (Throwable ignored) {
            if (source instanceof ColorDrawable colorDrawable) {
                ColorDrawable copy = new ColorDrawable(colorDrawable.getColor());
                copy.setAlpha(source.getAlpha());
                return copy;
            }
            return null;
        }
    }

    private static View buildToolbarView(
            Context context,
            InputMethodService service,
            EditorInfo expectedEditor,
            long expectedGeneration,
            ToolbarState state,
            HeaderMetrics metrics,
            ToolbarHost host) {
        LinearLayout outer = new LinearLayout(context);
        outer.setTag(TOOLBAR_TAG);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(Color.TRANSPARENT);

        HorizontalScrollView scrollView = new HorizontalScrollView(context);
        scrollView.setTag(SURFACE_TAG);
        scrollView.setHorizontalScrollBarEnabled(false);
        scrollView.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);

        LinearLayout buttonsRow = new LinearLayout(context);
        buttonsRow.setTag(BUTTONS_CONTAINER_TAG);
        buttonsRow.setOrientation(LinearLayout.HORIZONTAL);

        populateButtonsRow(
                context,
                scrollView,
                buttonsRow,
                service,
                expectedEditor,
                expectedGeneration,
                state,
                metrics,
                host);

        scrollView.addView(
                buttonsRow,
                new HorizontalScrollView.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT);
        outer.addView(scrollView, scrollParams);

        return outer;
    }

    private static void populateButtonsRow(
            Context context,
            HorizontalScrollView scrollView,
            LinearLayout buttonsRow,
            InputMethodService service,
            EditorInfo expectedEditor,
            long expectedGeneration,
            ToolbarState state,
            HeaderMetrics metrics,
            ToolbarHost host) {
        Palette palette = Palette.from(context);
        boolean centerMode = GboardSecondToolbarConfig.ALIGNMENT_CENTER.equals(state.alignment);
        boolean evenMode = GboardSecondToolbarConfig.ALIGNMENT_EVEN.equals(state.alignment);
        int maxFitFallback = state.visibleCount > 0
                ? state.visibleCount
                : EVEN_DISTRIBUTE_MAX_BUTTONS;
        boolean fitsDefault = state.buttons.size() <= maxFitFallback;
        boolean fillViewport = (centerMode || evenMode) && fitsDefault;
        if (scrollView != null) {
            scrollView.setFillViewport(fillViewport);
        }
        buttonsRow.removeAllViews();
        buttonsRow.setGravity(centerMode && fitsDefault
                ? Gravity.CENTER
                : (Gravity.CENTER_VERTICAL | Gravity.START));
        int horizontalPad = (centerMode && fitsDefault) ? 0 : dp(context, 4);
        buttonsRow.setPadding(horizontalPad, 0, horizontalPad, 0);

        int iconSize = metrics.iconSizePx;
        int buttonHeight = resolveButtonHeightPx(context, metrics.barHeightPx);
        int rippleRadius = resolveRippleRadiusPx(context, buttonHeight);
        int buttonWidth = Math.max(dp(context, SCROLL_BUTTON_WIDTH_DP), iconSize + dp(context, 24));
        boolean distributeEvenly = evenMode && fitsDefault;

        for (ToolbarButton button : state.buttons) {
            View itemView = buildButtonView(
                    context,
                    palette,
                    button,
                    state.autoCloseAfterTap,
                    state.toolbarToggleEnabled,
                    iconSize,
                    rippleRadius,
                    service,
                    expectedEditor,
                    expectedGeneration,
                    host);
            LinearLayout.LayoutParams itemParams = distributeEvenly
                    ? new LinearLayout.LayoutParams(0, buttonHeight, 1f)
                    : new LinearLayout.LayoutParams(buttonWidth, buttonHeight);
            buttonsRow.addView(itemView, itemParams);
        }
    }

    private static View buildButtonView(
            Context context,
            Palette palette,
            ToolbarButton button,
            boolean autoCloseAfterTap,
            boolean toolbarToggleEnabled,
            int iconSizePx,
            int rippleRadiusPx,
            InputMethodService service,
            EditorInfo expectedEditor,
            long expectedGeneration,
            ToolbarHost host) {
        FrameLayout container = new FrameLayout(context);
        container.setTag(button.token);
        container.setContentDescription(button.label);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            container.setTooltipText(button.label);
        }
        boolean pinButton = isPinButton(button);
        // Without the toolbar toggle button nothing could reopen a closed row, so the pin is
        // inert and shows the effective behavior: the row stays open.
        boolean inert = button.disabled || (pinButton && !toolbarToggleEnabled);
        boolean effectiveAutoClose = autoCloseAfterTap && toolbarToggleEnabled;
        container.setClickable(!inert);
        container.setEnabled(!inert);
        container.setFocusable(false);
        container.setAlpha(inert ? 0.38f : 1f);
        container.setBackground(circleRipple(palette.ripple, rippleRadiusPx));

        Drawable buttonIcon = pinButton
                ? createPinIcon(context, palette, effectiveAutoClose)
                : button.icon;
        if (buttonIcon != null) {
            ImageView iconView = new ImageView(context);
            iconView.setScaleType(ImageView.ScaleType.FIT_CENTER);
            if (pinButton) {
                iconView.setTag(PIN_ICON_TAG);
                // Activated = pinned (the row stays open).
                iconView.setActivated(!effectiveAutoClose);
            }
            Drawable tinted = buttonIcon.mutate();
            tinted.setColorFilter(palette.iconTint, PorterDuff.Mode.SRC_IN);
            iconView.setImageDrawable(tinted);
            FrameLayout.LayoutParams iconParams = new FrameLayout.LayoutParams(
                    iconSizePx, iconSizePx, Gravity.CENTER);
            container.addView(iconView, iconParams);
        } else {
            TextView fallback = new TextView(context);
            fallback.setText(shortFallbackLabel(button.label));
            fallback.setSingleLine(true);
            fallback.setEllipsize(TextUtils.TruncateAt.END);
            fallback.setGravity(Gravity.CENTER);
            fallback.setTextColor(palette.iconTint);
            fallback.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
            fallback.setTypeface(Typeface.DEFAULT_BOLD);
            FrameLayout.LayoutParams labelParams = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.CENTER);
            container.addView(fallback, labelParams);
        }

        container.setOnClickListener(view -> {
            try {
                if (inert) {
                    return;
                }
                if (!isSessionStillValid(service, expectedEditor, expectedGeneration)) {
                    ViewParent parent = view.getParent();
                    while (parent instanceof View parentView) {
                        if (TOOLBAR_TAG.equals(parentView.getTag())) {
                            if (parentView.getParent() instanceof ViewGroup group) {
                                group.removeView(parentView);
                            }
                            break;
                        }
                        parent = parentView.getParent();
                    }
                    return;
                }
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                if (pinButton) {
                    togglePin(view, service, host);
                    return;
                }
                boolean triggered = host.triggerButton(service, button.token);
                ToolbarState state = currentActiveState();
                if (triggered && state != null && state.closesAfterTap()) {
                    // Collapse after the button's own click handling has run.
                    postCollapseAfterTap(service, host);
                }
            } catch (Throwable ignored) {
            }
        });

        container.setOnLongClickListener(view -> {
            try {
                Toast.makeText(context, button.label, Toast.LENGTH_SHORT).show();
            } catch (Throwable ignored) {
            }
            return true;
        });

        return container;
    }

    private static String shortFallbackLabel(String label) {
        if (label == null || label.isEmpty()) {
            return "?";
        }
        int end = label.offsetByCodePoints(0, Math.min(2, label.codePointCount(0, label.length())));
        return label.substring(0, end);
    }

    /**
     * Button for {@link GboardSecondToolbarConfig#PIN_TOKEN}. Hosts add it in place of a
     * Gboard toolbar button; the row draws its icon from the current auto-close preference.
     */
    public static ToolbarButton createPinButton(Context context) {
        String label = GboardSettingsText.packagedOrDefault(
                context,
                R.string.gboard_patches_second_toolbar_pin_label,
                PIN_LABEL_FALLBACK);
        return new ToolbarButton(GboardSecondToolbarConfig.PIN_TOKEN, label, null, false);
    }

    static boolean isPinButton(ToolbarButton button) {
        return button != null && GboardSecondToolbarConfig.PIN_TOKEN.equals(button.token);
    }

    /** Filled pin: the row stays open. Outlined pin: the row closes after a tap. */
    static Drawable createPinIcon(Context context, Palette palette, boolean autoClose) {
        try {
            int pinIcon;
            if (autoClose) {
                pinIcon = GboardPatchesIcons.PIN_OUTLINED;
            } else {
                pinIcon = GboardPatchesIcons.PIN_FILLED;
            }
            return GboardPatchesIcons.create(
                    pinIcon,
                    palette.iconTint,
                    context.getResources().getDisplayMetrics().density);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static void togglePin(View pinView, InputMethodService service, ToolbarHost host) {
        ToolbarState next;
        synchronized (LOCK) {
            ToolbarState current = activeState;
            if (current == null || !current.toolbarToggleEnabled) {
                return;
            }
            next = current.withAutoCloseAfterTap(!current.autoCloseAfterTap);
            activeState = next;
            activeButtonSignature = buttonStateSignature(next);
        }
        View iconView = pinView.findViewWithTag(PIN_ICON_TAG);
        if (iconView instanceof ImageView imageView) {
            Context context = pinView.getContext();
            Palette palette = Palette.from(context);
            Drawable icon = createPinIcon(context, palette, next.autoCloseAfterTap);
            if (icon != null) {
                Drawable tinted = icon.mutate();
                tinted.setColorFilter(palette.iconTint, PorterDuff.Mode.SRC_IN);
                imageView.setImageDrawable(tinted);
            }
            imageView.setActivated(!next.autoCloseAfterTap);
        }
        if (host != null) {
            host.setAutoCloseAfterTap(service, next.autoCloseAfterTap);
        }
    }

    /**
     * Posted without the session callback token: a button that restarts the input view would
     * otherwise cancel the collapse, and the row would come back on the next input view.
     */
    private static void postCollapseAfterTap(InputMethodService service, ToolbarHost host) {
        Handler handler = mainHandler();
        if (handler == null) {
            return;
        }
        handler.post(() -> runSafely(() -> collapseAfterTap(service, host)));
    }

    static void collapseAfterTap(InputMethodService service, ToolbarHost host) {
        if (host == null) {
            return;
        }
        host.setEnabled(service, false);
        synchronized (LOCK) {
            sessionGeneration++;
        }
        detachNow();
    }

    private static boolean isSessionStillValid(
            InputMethodService expectedService,
            EditorInfo expectedEditor,
            long expectedGeneration) {
        synchronized (LOCK) {
            if (sessionGeneration != expectedGeneration
                    || activeService.get() != expectedService
                    || activeEditor.get() != expectedEditor) {
                return false;
            }
        }
        return expectedService != null
                && expectedService.getCurrentInputEditorInfo() == expectedEditor;
    }

    private static void removeTaggedChildren(ViewGroup container) {
        if (container == null) {
            return;
        }
        for (int index = container.getChildCount() - 1; index >= 0; index--) {
            if (TOOLBAR_TAG.equals(container.getChildAt(index).getTag())) {
                container.removeViewAt(index);
            }
        }
    }

    static void resetForTests() {
        detachNow();
        synchronized (LOCK) {
            sessionGeneration = 0L;
            activeService.clear();
            activeEditor.clear();
            activeBar.clear();
            activeHeaderHolder.clear();
            activeState = null;
            activeButtonSignature = "";
        }
        cachedHeaderHolderId = 0;
        cachedHeaderAlignment = null;
        cachedOfficialIconSizePx = 0;
        cachedOfficialIconDensity = -1f;
        cachedIconTintColor = null;
        cachedIconTintUiMode = -1;
        toolbarHost = null;
    }

    private static Handler mainHandler() {
        Handler handler = mainHandler;
        if (handler != null) {
            return handler;
        }
        Looper looper = Looper.getMainLooper();
        if (looper == null) {
            return null;
        }
        Handler created = new Handler(looper);
        mainHandler = created;
        return created;
    }

    private static void cancelPendingCallbacks() {
        try {
            Handler handler = mainHandler;
            if (handler != null) {
                handler.removeCallbacksAndMessages(CALLBACK_TOKEN);
            }
        } catch (Throwable ignored) {
        }
    }

    private static boolean postToMain(Runnable action, long delayMs) {
        if (action == null) return false;
        try {
            Handler handler = mainHandler();
            if (handler == null) return false;
            Message message = Message.obtain(handler, () -> runSafely(action));
            message.obj = CALLBACK_TOKEN;
            return delayMs <= 0L ? handler.sendMessage(message)
                    : handler.sendMessageAtTime(message, SystemClock.uptimeMillis() + delayMs);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static void runSafely(Runnable action) {
        try {
            action.run();
        } catch (Throwable ignored) {
        }
    }

    private static int dp(Context context, int value) {
        return dpFloat(context, value);
    }

    private static int dpFloat(Context context, float value) {
        if (context == null) {
            return Math.round(value);
        }
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                value,
                context.getResources().getDisplayMetrics()));
    }

    private static Drawable circleRipple(int rippleColor, int radiusPx) {
        GradientDrawable mask = new GradientDrawable();
        mask.setShape(GradientDrawable.RECTANGLE);
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(radiusPx);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), null, mask);
    }

    static final class HeaderMetrics {
        final int barHeightPx;
        final int iconSizePx;

        HeaderMetrics(int barHeightPx, int iconSizePx) {
            this.barHeightPx = barHeightPx;
            this.iconSizePx = iconSizePx;
        }
    }

    static final class HeaderAlignment {
        final int headerWidthPx;
        final float firstCenterX;
        final int stepPx;

        HeaderAlignment(int headerWidthPx, float firstCenterX, int stepPx) {
            this.headerWidthPx = headerWidthPx;
            this.firstCenterX = firstCenterX;
            this.stepPx = stepPx;
        }
    }

    static final class HeaderMountTarget {
        final View windowRoot;
        final LinearLayout keyboardHolder;
        final View headerHolder;

        HeaderMountTarget(View windowRoot, LinearLayout keyboardHolder, View headerHolder) {
            this.windowRoot = windowRoot;
            this.keyboardHolder = keyboardHolder;
            this.headerHolder = headerHolder;
        }
    }

    private static final class Palette {
        final int iconTint;
        final int ripple;

        private Palette(int iconTint, int ripple) {
            this.iconTint = iconTint;
            this.ripple = ripple;
        }

        static Palette from(Context context) {
            int uiMode = nightUiMode(context);
            Integer cachedTint = cachedIconTintColor;
            if (cachedTint != null && cachedIconTintUiMode == uiMode) {
                int tint = cachedTint.intValue();
                return new Palette(tint, (tint & 0x00FFFFFF) | 0x26000000);
            }
            boolean night = uiMode == Configuration.UI_MODE_NIGHT_YES;
            if (night) {
                return new Palette(0xFFE8EAED, 0x33FFFFFF);
            }
            return new Palette(0xFF444746, 0x22000000);
        }
    }
}
