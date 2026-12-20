package dev.jason.gboardpatches.extension.toolbardirection;

import android.app.Dialog;
import android.content.res.Resources;
import android.inputmethodservice.InputMethodService;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.Window;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.WeakHashMap;

import dev.jason.gboardpatches.extension.settings.GboardPatchesFeatureAvailability;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettings;

/**
 * Keeps Gboard's keyboard header (the toolbar row and the suggestion strip that shares it) and the
 * rows stacked above it, such as the emoji fast access row, in one fixed layout direction, so switching between right-to-left and left-to-right languages no longer
 * mirrors the toolbar buttons.
 *
 * <p>Gboard resolves the header's layout direction from the active language. The header holder is
 * given an explicit direction instead, and a draw-time check on the IME window re-applies it to any
 * header view that Gboard flips again later (for example after a language switch, which does not
 * restart the input view). Every failure leaves the stock layout untouched.
 */
@SuppressWarnings("unused")
public final class GboardToolbarDirectionRuntime {
    private static final String TAG = "GboardPatches";
    static final String HEADER_HOLDER_ENTRY_NAME = "keyboard_header_view_holder";
    private static final int MAX_ATTACH_ATTEMPTS = 6;
    private static final long RETRY_DELAY_MS = 80L;
    private static final int MAX_DEPTH = 24;
    /** Consecutive cancelled frames allowed before giving up on a view that keeps flipping back. */
    private static final int MAX_CANCELLED_FRAMES = 2;

    static volatile GboardToolbarDirectionSettings.Snapshot activeSnapshot =
            GboardToolbarDirectionSettings.Snapshot.STOCK;

    // Main-thread state.
    private static final WeakHashMap<View, Boolean> forcedViews = new WeakHashMap<>();
    private static WeakReference<View> observedRoot = new WeakReference<>(null);
    private static ViewTreeObserver observedObserver;
    private static ViewTreeObserver.OnGlobalLayoutListener layoutListener;
    private static ViewTreeObserver.OnPreDrawListener preDrawListener;
    private static boolean layoutDirty;
    private static int cancelledFrames;
    private static int cachedHeaderHolderId;
    private static long startGeneration;
    private static Handler mainHandler;

    private GboardToolbarDirectionRuntime() {}

    /** Exit delegate of {@code onStartInputView}; {@code receiver} is the IME service. */
    public static void start(Object receiver) {
        try {
            if (!(receiver instanceof InputMethodService service)) return;
            GboardToolbarDirectionSettings.Snapshot snapshot = readSnapshot(service);
            activeSnapshot = snapshot;
            GboardSteadyInsetsRuntime.reset();
            runOnMain(() -> attach(service, snapshot, ++startGeneration, 0));
        } catch (Throwable failure) {
            logWarningSafely("Fixed toolbar direction start hook failed", failure);
        }
    }

    private static GboardToolbarDirectionSettings.Snapshot readSnapshot(
            InputMethodService service) {
        try {
            if (!GboardPatchesFeatureAvailability.hasFeature(
                    service, GboardPatchesFeatureAvailability.FEATURE_FIXED_TOOLBAR_DIRECTION)) {
                return GboardToolbarDirectionSettings.Snapshot.STOCK;
            }
            return GboardPatchesSettings.readRuntimeSetting(service,
                    GboardToolbarDirectionSettings::readSnapshot,
                    GboardToolbarDirectionSettings.Snapshot.STOCK);
        } catch (Throwable unavailable) {
            return GboardToolbarDirectionSettings.Snapshot.STOCK;
        }
    }

    private static void attach(InputMethodService service,
            GboardToolbarDirectionSettings.Snapshot snapshot, long generation, int attempt) {
        try {
            if (generation != startGeneration) return;
            if (!snapshot.enabled) restoreForcedViews();
            if (!snapshot.steadyInsets) GboardRowSnapshotRuntime.clear();
            if (!snapshot.enabled && !snapshot.steadyInsets) {
                detachObserver();
                return;
            }
            View root = inputRoot(service);
            if (root == null) {
                scheduleRetry(service, snapshot, generation, attempt);
                return;
            }
            installObserver(root);
            View header = findHeaderHolder(root);
            if (header == null) {
                scheduleRetry(service, snapshot, generation, attempt);
                return;
            }
            if (snapshot.enabled) enforceHeaderArea(header, snapshot.layoutDirection());
        } catch (Throwable failure) {
            logWarningSafely("Failed to fix toolbar direction", failure);
        }
    }

    private static void scheduleRetry(InputMethodService service,
            GboardToolbarDirectionSettings.Snapshot snapshot, long generation, int attempt) {
        int next = attempt + 1;
        if (next >= MAX_ATTACH_ATTEMPTS) return;
        handler().postDelayed(() -> attach(service, snapshot, generation, next),
                RETRY_DELAY_MS * next);
    }

    private static View inputRoot(InputMethodService service) {
        Dialog dialog = service.getWindow();
        if (dialog == null) return null;
        Window window = dialog.getWindow();
        if (window == null) return null;
        View decor = window.getDecorView();
        if (decor == null) return null;
        View inputArea = decor.findViewById(android.R.id.inputArea);
        return inputArea != null ? inputArea : decor;
    }

    private static void installObserver(View root) {
        ViewTreeObserver observer = root.getViewTreeObserver();
        if (observedRoot.get() == root && observedObserver == observer
                && observer != null && observer.isAlive()) {
            return;
        }
        detachObserver();
        if (observer == null || !observer.isAlive()) return;
        WeakReference<View> rootRef = new WeakReference<>(root);
        ViewTreeObserver.OnGlobalLayoutListener onLayout = () -> layoutDirty = true;
        ViewTreeObserver.OnPreDrawListener onPreDraw = () -> onPreDraw(rootRef);
        observer.addOnGlobalLayoutListener(onLayout);
        observer.addOnPreDrawListener(onPreDraw);
        observedRoot = rootRef;
        observedObserver = observer;
        layoutListener = onLayout;
        preDrawListener = onPreDraw;
        layoutDirty = true;
        cancelledFrames = 0;
    }

    private static boolean onPreDraw(WeakReference<View> rootRef) {
        try {
            GboardToolbarDirectionSettings.Snapshot snapshot = activeSnapshot;
            View root = rootRef.get();
            if (root == null) return true;
            if (snapshot.steadyInsets) {
                GboardRowSnapshotRuntime.onFrame(root, findHeaderHolder(root));
            }
            if (!layoutDirty) return true;
            layoutDirty = false;
            if (!snapshot.enabled) return true;
            View header = findHeaderHolder(root);
            if (header == null || !enforceHeaderArea(header, snapshot.layoutDirection())) {
                cancelledFrames = 0;
                return true;
            }
            // A direction changed after layout: skip this frame so the mirrored toolbar never shows.
            if (cancelledFrames >= MAX_CANCELLED_FRAMES) {
                cancelledFrames = 0;
                return true;
            }
            cancelledFrames++;
            return false;
        } catch (Throwable failure) {
            logWarningSafely("Fixed toolbar direction draw check failed", failure);
            return true;
        }
    }

    private static void detachObserver() {
        ViewTreeObserver observer = observedObserver;
        if (observer != null && observer.isAlive()) {
            try {
                if (layoutListener != null) observer.removeOnGlobalLayoutListener(layoutListener);
                if (preDrawListener != null) observer.removeOnPreDrawListener(preDrawListener);
            } catch (Throwable ignored) {
                // The window is going away; its observer goes with it.
            }
        }
        observedRoot = new WeakReference<>(null);
        observedObserver = null;
        layoutListener = null;
        preDrawListener = null;
    }

    /**
     * Forces {@code direction} on the header and on every row stacked above it inside the IME
     * window, such as the emoji fast access row, without touching the keys below the header.
     */
    static boolean enforceHeaderArea(View header, int direction) {
        boolean changed = enforce(header, direction);
        View child = header;
        android.view.ViewParent parent = header.getParent();
        int depth = 0;
        while (parent instanceof ViewGroup group && depth++ < MAX_DEPTH) {
            int childTop = child.getTop();
            for (int index = 0; index < group.getChildCount(); index++) {
                View sibling = group.getChildAt(index);
                if (sibling == child || sibling.getVisibility() == View.GONE) continue;
                if (isAbove(sibling, childTop)) {
                    changed |= enforce(sibling, direction);
                }
            }
            child = group;
            parent = group.getParent();
        }
        return changed;
    }

    /** A sibling that ends at or above the top edge of {@code childTop} in the same parent. */
    static boolean isAbove(View sibling, int childTop) {
        int height = sibling.getHeight();
        if (height <= 0) return false;
        return sibling.getBottom() + Math.round(sibling.getTranslationY()) <= childTop;
    }

    /** Forces {@code direction} on the view and any descendant that resolved otherwise. */
    static boolean enforce(View header, int direction) {
        return enforceRecursive(header, direction, 0);
    }

    private static boolean enforceRecursive(View view, int direction, int depth) {
        if (view == null || depth > MAX_DEPTH) return false;
        boolean changed = false;
        if (view.getLayoutDirection() != direction) {
            view.setLayoutDirection(direction);
            forcedViews.put(view, Boolean.TRUE);
            changed = true;
        }
        if (view instanceof ViewGroup group) {
            for (int index = 0; index < group.getChildCount(); index++) {
                changed |= enforceRecursive(group.getChildAt(index), direction, depth + 1);
            }
        }
        return changed;
    }

    private static void restoreForcedViews() {
        if (forcedViews.isEmpty()) return;
        for (View view : new ArrayList<>(forcedViews.keySet())) {
            if (view == null) continue;
            try {
                view.setLayoutDirection(View.LAYOUT_DIRECTION_INHERIT);
            } catch (Throwable ignored) {
                // Gboard will resolve this view again on its next layout.
            }
        }
        forcedViews.clear();
    }

    static View findHeaderHolder(View root) {
        if (root == null) return null;
        int cachedId = cachedHeaderHolderId;
        if (cachedId != 0) {
            View found = root.findViewById(cachedId);
            if (found != null && isHeaderHolderView(found)) return found;
            cachedHeaderHolderId = 0;
        }
        return findHeaderHolderRecursive(root, 0);
    }

    private static View findHeaderHolderRecursive(View current, int depth) {
        if (current == null || depth > MAX_DEPTH) return null;
        if (isHeaderHolderView(current)) {
            cachedHeaderHolderId = current.getId();
            return current;
        }
        if (current instanceof ViewGroup group) {
            for (int index = 0; index < group.getChildCount(); index++) {
                View found = findHeaderHolderRecursive(group.getChildAt(index), depth + 1);
                if (found != null) return found;
            }
        }
        return null;
    }

    static boolean isHeaderHolderView(View view) {
        if (view == null || view.getId() == View.NO_ID) return false;
        try {
            return HEADER_HOLDER_ENTRY_NAME.equals(
                    view.getResources().getResourceEntryName(view.getId()));
        } catch (Resources.NotFoundException ignored) {
            return false;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static void runOnMain(Runnable action) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            action.run();
        } else {
            handler().post(action);
        }
    }

    private static Handler handler() {
        Handler current = mainHandler;
        if (current == null) {
            current = new Handler(Looper.getMainLooper());
            mainHandler = current;
        }
        return current;
    }

    private static void logWarningSafely(String message, Throwable failure) {
        try {
            Log.w(TAG, message, failure);
        } catch (Throwable ignored) {
        }
    }
}
