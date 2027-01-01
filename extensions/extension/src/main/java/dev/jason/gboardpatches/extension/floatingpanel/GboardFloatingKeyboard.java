package dev.jason.gboardpatches.extension.floatingpanel;

import android.content.res.Resources;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;

/** Position overlays in the input host without resizing the movable keyboard itself. */
public final class GboardFloatingKeyboard {
    static final String DOCKED_KEYBOARD_TAG = ".keyboard-base-area.keyboard-outline";

    private GboardFloatingKeyboard() {}

    /** The floating layer and the framework input area can be siblings in the IME window. */
    public static FrameLayout windowContent(FrameLayout inputArea) {
        View content = inputArea.getRootView().findViewById(android.R.id.content);
        return content instanceof FrameLayout frame ? frame : inputArea;
    }

    /** Retain the regular host when possible. A sibling overlay must draw above both layers. */
    public static FrameLayout overlayHost(FrameLayout inputArea, View anchor) {
        if (anchor == null) return inputArea;
        for (View view = anchor; view != null; ) {
            if (view == inputArea) return inputArea;
            view = view.getParent() instanceof View parent ? parent : null;
        }
        return windowContent(inputArea);
    }

    public static ViewGroup findKeys(View view) {
        return findKeys(view, null);
    }

    static ViewGroup findKeys(View view, View excluded) {
        if (view == excluded || !(view instanceof ViewGroup group) || view.getVisibility() != View.VISIBLE
                || view.getAlpha() <= 0f) return null;
        // Avoid scanning every key on each calculator update in the common docked case.
        if (DOCKED_KEYBOARD_TAG.equals(view.getTag())) return null;
        if (".keyboard-base-area".equals(view.getTag())) {
            // The keyboard holder excludes the drag grip. Other surfaces share the base tag.
            ViewGroup keys = findHolder(group, 2);
            if (keys != null) return keys;
        }
        for (int i = group.getChildCount() - 1; i >= 0; i--) {
            ViewGroup keys = findKeys(group.getChildAt(i), excluded);
            if (keys != null) return keys;
        }
        return null;
    }

    private static ViewGroup findHolder(ViewGroup parent, int levels) {
        for (int i = 0; i < parent.getChildCount(); i++) {
            View child = parent.getChildAt(i);
            if (!(child instanceof ViewGroup group) || child.getVisibility() != View.VISIBLE
                    || child.getAlpha() <= 0f) continue;
            if ("com.google.android.libraries.inputmethod.widgets.KeyboardHolder".equals(
                    child.getClass().getName()) || named(child, "keyboard_holder")) return group;
            if (levels > 1) {
                ViewGroup found = findHolder(group, levels - 1);
                if (found != null) return found;
            }
        }
        return null;
    }

    public static View header(ViewGroup keys) {
        for (int i = 0; i < keys.getChildCount(); i++) {
            View child = keys.getChildAt(i);
            if (named(child, "keyboard_header_view_holder")) return child;
        }
        return null;
    }

    private static boolean named(View view, String name) {
        if (view.getId() == View.NO_ID) return false;
        try {
            return name.equals(view.getResources().getResourceEntryName(view.getId()));
        } catch (Resources.NotFoundException ignored) {
            return false;
        }
    }

    public static boolean visibleWithin(View child, View root) {
        for (View view = child; view != null && view.getVisibility() == View.VISIBLE && view.getAlpha() > 0f; ) {
            if (view == root) return true;
            view = view.getParent() instanceof View parent ? parent : null;
        }
        return false;
    }

    public static void removeOverlay(View overlay) {
        if (overlay == null) return;
        safely(() -> overlay.setVisibility(View.GONE));
        safely(() -> {
            if (overlay.getParent() instanceof ViewGroup parent) parent.removeView(overlay);
        });
    }

    public interface Sizing {
        /** Return false while the anchor is too small to fit the controls. */
        boolean resize(FrameLayout.LayoutParams params, int width, int height);
    }

    public static void mount(FrameLayout host, View overlay, View anchor, Sizing sizing) {
        Tracker tracker = new Tracker(host, overlay, anchor, sizing);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(0, 0, Gravity.LEFT | Gravity.TOP);
        try {
            tracker.place(params);
            overlay.addOnAttachStateChangeListener(tracker);
            host.addView(overlay, params);
            if (tracker.failed) throw new IllegalStateException("Unable to observe floating keyboard");
        } catch (Throwable failure) {
            tracker.retire();
            throw failure;
        }
    }

    // A translation can move the keyboard without triggering a layout pass.
    private static final class Tracker implements ViewTreeObserver.OnPreDrawListener,
            View.OnAttachStateChangeListener {
        final FrameLayout host;
        final View overlay;
        final View anchor;
        final Sizing sizing;
        final int[] origin = new int[2];
        final int[] position = new int[2];
        private ViewTreeObserver observer;
        private boolean failed;
        int width = -1;
        int height = -1;

        Tracker(FrameLayout host, View overlay, View anchor, Sizing sizing) {
            this.host = host;
            this.overlay = overlay;
            this.anchor = anchor;
            this.sizing = sizing;
        }

        boolean place(FrameLayout.LayoutParams params) {
            int w = anchor.getWidth();
            int h = anchor.getHeight();
            boolean resized = width != w || height != h;
            if (resized) {
                width = w;
                height = h;
                if (!sizing.resize(params, w, h)) {
                    params.width = params.height = 0;
                }
            }
            host.getLocationInWindow(origin);
            anchor.getLocationInWindow(position);
            overlay.setTranslationX(position[0] - origin[0] - host.getPaddingLeft()
                    + (w - params.width) / 2f);
            overlay.setTranslationY(position[1] - origin[1] - host.getPaddingTop());
            return resized;
        }

        @Override public boolean onPreDraw() {
            try {
                if (failed || overlay.getParent() != host) return true;
                // A hidden calculator row may be waiting for the replacement header.
                if (overlay.getVisibility() == View.INVISIBLE) return true;
                if (!anchor.isShown() || !visibleWithin(anchor, host)) {
                    retire();
                    return true;
                }
                FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) overlay.getLayoutParams();
                if (place(params)) {
                    overlay.setLayoutParams(params);
                    return false;
                }
            } catch (Throwable unavailable) {
                retire();
            }
            return true;
        }

        @Override public void onViewAttachedToWindow(View v) {
            try {
                observer = v.getViewTreeObserver();
                observer.addOnPreDrawListener(this);
            } catch (Throwable unavailable) {
                // Do not mutate the parent inside dispatchAttachedToWindow.
                failed = true;
                safely(() -> v.setVisibility(View.GONE));
                safely(() -> host.post(this::retire));
            }
        }

        @Override public void onViewDetachedFromWindow(View v) {
            stopObserving();
            safely(() -> v.removeOnAttachStateChangeListener(this));
        }

        private void stopObserving() {
            ViewTreeObserver previous = observer;
            observer = null;
            if (previous != null) safely(() -> previous.removeOnPreDrawListener(this));
        }

        private void retire() {
            failed = true;
            stopObserving();
            safely(() -> overlay.removeOnAttachStateChangeListener(this));
            removeOverlay(overlay);
        }
    }

    private static void safely(Runnable cleanup) {
        try {
            cleanup.run();
        } catch (Throwable ignored) {
            // Each cleanup step must run even if the window has already been destroyed.
        }
    }
}
