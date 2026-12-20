package dev.jason.gboardpatches.extension.toolbardirection;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.drawable.BitmapDrawable;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;

import java.lang.ref.WeakReference;

/**
 * Hides the blink of the emoji row above the keyboard while Gboard rebuilds it on a language
 * switch.
 *
 * <p>Gboard deactivates its fast access bar extension when the keyboard changes and activates it
 * again a moment later, so the row goes blank and its emojis pop back in one by one. This keeps a
 * picture of the row as it last looked and lays it over the same spot when the row disappears,
 * until the rebuilt row has been on screen for a short while (or a hard time limit passes, so a
 * row that is really gone never lingers). Everything runs on the main thread from the IME
 * window's pre-draw pass, and every failure removes the picture.
 *
 * <p>Gboard can show the rebuilt row before its emojis are loaded, which takes longer on the
 * first few switches, so the picture stays up until the row has most of its emojis back, not just
 * until the row itself is back. For the same reason a picture is only taken of a row whose emojis
 * have settled, so a blank row is never captured.
 */
final class GboardRowSnapshotRuntime {
    private static final String TAG = "GboardPatches";
    /** How long the rebuilt row must be on screen before the picture is taken away. */
    static final long REVEAL_MS = 150L;
    /** Longest the picture may ever stay up. */
    static final long MAX_SHOW_MS = 1500L;
    /** Longest the picture stays up once the row is gone and no new row has come back. */
    static final long MAX_ABSENT_MS = 900L;
    /** Refresh the picture at most this often while the row is stable. */
    private static final long RECAPTURE_MS = 3000L;
    private static final int MAX_DEPTH = 24;

    private static WeakReference<View> trackedRow = new WeakReference<>(null);
    private static Bitmap picture;
    private static final Rect pictureBounds = new Rect();
    private static long capturedAt;
    private static BitmapDrawable overlay;
    private static WeakReference<View> overlayHost = new WeakReference<>(null);
    private static long overlayShownAt;
    private static long rowBackSince;
    private static long rowSeenSince;
    private static int pictureItems;
    private static int lastItems = -1;
    private static Handler mainHandler;

    private GboardRowSnapshotRuntime() {}

    /** Called before each frame of the IME window while the feature is on. */
    static void onFrame(View root, View header) {
        try {
            long now = SystemClock.uptimeMillis();
            View row = header == null ? null : findRowAbove(header);
            // Only a thin row like the emoji bar; never stand in for a panel or a popup.
            if (row != null && row.getHeight() > header.getHeight() * 2) row = null;
            if (overlay != null) {
                updateOverlay(row, now);
                return;
            }
            View tracked = trackedRow.get();
            boolean rowShown = row != null && row.isShown() && row.getHeight() > 0;
            if (tracked != null && picture != null && (row != tracked || !rowShown)) {
                showOverlay(root, now);
                trackedRow = new WeakReference<>(rowShown ? row : null);
                return;
            }
            int items = rowShown ? countItems(row) : 0;
            boolean settled = items > 0 && items == lastItems;
            lastItems = items;
            if (rowShown && settled) {
                boolean resized = row.getWidth() != pictureBounds.width()
                        || row.getHeight() != pictureBounds.height();
                if (row != tracked || picture == null || resized
                        || now - capturedAt >= RECAPTURE_MS) {
                    capture(root, row, items, now);
                }
            } else if (row == null) {
                trackedRow = new WeakReference<>(null);
            }
        } catch (Throwable failure) {
            removeOverlay();
            logWarningSafely("Emoji row snapshot failed", failure);
        }
    }

    /** Drops the picture and any overlay, for example when the feature is turned off. */
    static void clear() {
        removeOverlay();
        trackedRow = new WeakReference<>(null);
        pictureItems = 0;
        lastItems = -1;
        if (picture != null) {
            picture.recycle();
            picture = null;
        }
    }

    private static void updateOverlay(View row, long now) {
        boolean rowShown = row != null && row.isShown() && row.getHeight() > 0;
        boolean filled = rowShown && hasEnoughItems(countItems(row), pictureItems);
        if (rowShown) {
            if (rowSeenSince == 0L) rowSeenSince = now;
            trackedRow = new WeakReference<>(row);
        } else {
            rowSeenSince = 0L;
        }
        if (filled) {
            if (rowBackSince == 0L) rowBackSince = now;
        } else {
            rowBackSince = 0L;
        }
        boolean absentTooLong = rowSeenSince == 0L && now - overlayShownAt >= MAX_ABSENT_MS;
        if ((rowBackSince != 0L && now - rowBackSince >= REVEAL_MS)
                || absentTooLong
                || now - overlayShownAt >= MAX_SHOW_MS) {
            removeOverlay();
            if (!rowShown) {
                // The row is really gone (for example in an app without it): forget it.
                trackedRow = new WeakReference<>(null);
            }
            return;
        }
        // Make sure another frame comes so the picture is taken away on time.
        View host = overlayHost.get();
        if (host != null) host.postInvalidateDelayed(32L);
    }

    private static void showOverlay(View root, long now) {
        BitmapDrawable drawable = new BitmapDrawable(root.getResources(), picture);
        drawable.setBounds(pictureBounds);
        root.getOverlay().add(drawable);
        overlay = drawable;
        overlayHost = new WeakReference<>(root);
        overlayShownAt = now;
        rowBackSince = 0L;
        rowSeenSince = 0L;
        BitmapDrawable shown = drawable;
        handler().postDelayed(() -> {
            if (overlay == shown) removeOverlay();
        }, MAX_SHOW_MS + 50L);
        root.postInvalidateDelayed(32L);
    }

    private static void removeOverlay() {
        BitmapDrawable drawable = overlay;
        View host = overlayHost.get();
        overlay = null;
        overlayHost = new WeakReference<>(null);
        rowBackSince = 0L;
        rowSeenSince = 0L;
        lastItems = -1;
        if (drawable != null && host != null) {
            try {
                host.getOverlay().remove(drawable);
                host.invalidate();
            } catch (Throwable ignored) {
                // The window went away with its overlay.
            }
        }
    }

    /** Whether a rebuilt row has most of the emojis the picture shows. */
    static boolean hasEnoughItems(int items, int expected) {
        if (items <= 0) return false;
        return items * 4 >= expected * 3;
    }

    /** Counts the visible, drawn leaf views inside the row: the emojis and buttons it shows. */
    static int countItems(View view) {
        return countItems(view, 0);
    }

    private static int countItems(View view, int depth) {
        if (view.getVisibility() != View.VISIBLE || view.getAlpha() <= 0f
                || view.getWidth() <= 0 || view.getHeight() <= 0) {
            return 0;
        }
        if (!(view instanceof ViewGroup group) || group.getChildCount() == 0) {
            return view instanceof ViewGroup ? 0 : 1;
        }
        if (depth >= MAX_DEPTH) return 0;
        int total = 0;
        for (int index = 0; index < group.getChildCount(); index++) {
            total += countItems(group.getChildAt(index), depth + 1);
        }
        return total;
    }

    private static void capture(View root, View row, int items, long now) {
        int width = row.getWidth();
        int height = row.getHeight();
        if (width <= 0 || height <= 0) return;
        Bitmap bitmap = picture;
        if (bitmap == null || bitmap.getWidth() != width || bitmap.getHeight() != height) {
            if (bitmap != null) bitmap.recycle();
            bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        } else {
            bitmap.eraseColor(0);
        }
        row.draw(new Canvas(bitmap));
        int[] rowLocation = new int[2];
        int[] rootLocation = new int[2];
        row.getLocationInWindow(rowLocation);
        root.getLocationInWindow(rootLocation);
        int left = rowLocation[0] - rootLocation[0];
        int top = rowLocation[1] - rootLocation[1];
        pictureBounds.set(left, top, left + width, top + height);
        picture = bitmap;
        pictureItems = items;
        capturedAt = now;
        trackedRow = new WeakReference<>(row);
    }

    /** The nearest row laid out above the header (visible or not), or null when there is none. */
    static View findRowAbove(View header) {
        View child = header;
        ViewParent parent = header.getParent();
        int depth = 0;
        while (parent instanceof ViewGroup group && depth++ < MAX_DEPTH) {
            int childTop = child.getTop();
            View best = null;
            for (int index = 0; index < group.getChildCount(); index++) {
                View sibling = group.getChildAt(index);
                if (sibling == child || sibling.getVisibility() == View.GONE) continue;
                if (!GboardToolbarDirectionRuntime.isAbove(sibling, childTop)) continue;
                if (best == null || sibling.getBottom() > best.getBottom()) best = sibling;
            }
            if (best != null) return best;
            child = group;
            parent = group.getParent();
        }
        return null;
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
