package dev.jason.gboardpatches.extension.toolbardirection;

import android.app.Dialog;
import android.graphics.Region;
import android.inputmethodservice.InputMethodService;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.View;
import android.view.Window;

/**
 * Keeps the keyboard area that Gboard reports to the app steady while Gboard rebuilds a row.
 *
 * <p>When the keyboard language changes, Gboard tears down and rebuilds the rows above the
 * keyboard (such as the emoji fast access row). For a frame or two its {@code onComputeInsets}
 * reports a lower keyboard top, so the app moves its text box down and straight back up. This
 * exit delegate of {@code onComputeInsets} holds the last reported insets for a short window when
 * the keyboard top moves down. If the row comes back inside that window the app never sees a
 * change; otherwise the new, lower insets are released when the window ends. Growing insets pass
 * through at once, and every failure leaves Gboard's own values in place.
 */
@SuppressWarnings("unused")
public final class GboardSteadyInsetsRuntime {
    private static final String TAG = "GboardPatches";
    static final long HOLD_MS = 250L;
    /** Larger drops than this share of the window are real changes (hiding, resizing). */
    private static final float MAX_HOLD_FRACTION = 0.4f;

    // Main-thread state.
    private static boolean hasLast;
    private static int lastContentTop;
    private static int lastVisibleTop;
    private static int lastTouchable;
    private static final Region lastRegion = new Region();
    private static int lastWindowHeight;
    private static long holdUntil;
    private static boolean releaseScheduled;
    private static Handler mainHandler;

    private GboardSteadyInsetsRuntime() {}

    /** A new input view session starts from Gboard's own values. */
    static void reset() {
        hasLast = false;
        holdUntil = 0L;
    }

    /** Exit delegate of {@code onComputeInsets}: {@code insets} is the filled-in Insets. */
    public static void afterComputeInsets(Object receiver, Object insets) {
        try {
            if (!(receiver instanceof InputMethodService service)
                    || !(insets instanceof InputMethodService.Insets out)) {
                return;
            }
            if (Looper.myLooper() != Looper.getMainLooper()) return;
            GboardToolbarDirectionSettings.Snapshot snapshot =
                    GboardToolbarDirectionRuntime.activeSnapshot;
            if (!snapshot.steadyInsets) {
                hasLast = false;
                return;
            }
            View decor = decorView(service);
            int windowHeight = decor == null ? 0 : decor.getHeight();
            apply(out, windowHeight, SystemClock.uptimeMillis(), decor);
        } catch (Throwable failure) {
            logWarningSafely("Steady keyboard insets hook failed", failure);
        }
    }

    /** Returns true when the previous insets were written back into {@code out}. */
    static boolean apply(InputMethodService.Insets out, int windowHeight, long now, View decor) {
        boolean movedDown = hasLast
                && windowHeight == lastWindowHeight
                && windowHeight > 0
                && out.touchableInsets == lastTouchable
                && (out.visibleTopInsets > lastVisibleTop || out.contentTopInsets > lastContentTop);
        if (movedDown) {
            int drop = Math.max(out.visibleTopInsets - lastVisibleTop,
                    out.contentTopInsets - lastContentTop);
            boolean small = drop <= windowHeight * MAX_HOLD_FRACTION;
            if (holdUntil == 0L && small) {
                holdUntil = now + HOLD_MS;
                scheduleRelease(decor);
            }
            if (holdUntil != 0L && now < holdUntil) {
                out.contentTopInsets = lastContentTop;
                out.visibleTopInsets = lastVisibleTop;
                out.touchableRegion.set(lastRegion);
                return true;
            }
        }
        // Grew back, stayed the same, or the hold ran out: Gboard's values stand.
        holdUntil = 0L;
        hasLast = true;
        lastContentTop = out.contentTopInsets;
        lastVisibleTop = out.visibleTopInsets;
        lastTouchable = out.touchableInsets;
        lastRegion.set(out.touchableRegion);
        lastWindowHeight = windowHeight;
        return false;
    }

    /** Asks for one more layout pass after the hold so the real insets are reported. */
    private static void scheduleRelease(View decor) {
        if (decor == null || releaseScheduled) return;
        releaseScheduled = true;
        handler().postDelayed(() -> {
            releaseScheduled = false;
            try {
                decor.requestLayout();
            } catch (Throwable ignored) {
                // The window went away; the next session starts fresh.
            }
        }, HOLD_MS + 16L);
    }

    private static View decorView(InputMethodService service) {
        Dialog dialog = service.getWindow();
        if (dialog == null) return null;
        Window window = dialog.getWindow();
        return window == null ? null : window.getDecorView();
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
