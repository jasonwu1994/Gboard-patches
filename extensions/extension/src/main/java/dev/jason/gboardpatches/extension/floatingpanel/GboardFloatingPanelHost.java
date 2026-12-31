package dev.jason.gboardpatches.extension.floatingpanel;

import android.app.Dialog;
import android.content.Context;
import android.content.res.Configuration;
import android.inputmethodservice.InputMethodService;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.view.WindowInsets;
import android.view.inputmethod.EditorInfo;
import android.widget.FrameLayout;

import java.lang.ref.WeakReference;

/** Owns one overlay in the input window. No editor or view survives a session change. */
public final class GboardFloatingPanelHost {
    private static long generation;
    private static long mountRevision;
    private static WeakReference<InputMethodService> service = new WeakReference<>(null);
    private static WeakReference<EditorInfo> editor = new WeakReference<>(null);
    private static WeakReference<View> overlay = new WeakReference<>(null);

    private GboardFloatingPanelHost() {}

    public static final class Session {
        private final InputMethodService service;
        private final EditorInfo editor;
        private final long generation;
        private final long initialMount;

        private Session(InputMethodService service, EditorInfo editor, long generation) {
            this.service = service;
            this.editor = editor;
            this.generation = generation;
            this.initialMount = mountRevision;
        }

        public InputMethodService service() { return service; }
        public EditorInfo editor() { return editor; }
        public long generation() { return generation; }

        /** A delayed opening must not replace a panel mounted while it was waiting. */
        public boolean canOpen() {
            synchronized (GboardFloatingPanelHost.class) {
                return initialMount == mountRevision && valid();
            }
        }

        public boolean valid() {
            return isCurrent(service, editor, generation);
        }
    }

    public static synchronized Session current() {
        return new Session(service.get(), editor.get(), generation);
    }

    public static synchronized boolean isCurrent(InputMethodService ime, EditorInfo info, long id) {
        return ime != null && info != null && id == generation && service.get() == ime
                && editor.get() == info && ime.getCurrentInputEditorInfo() == info;
    }

    public static void changeSession(Object receiver) {
        View stale;
        synchronized (GboardFloatingPanelHost.class) {
            generation++;
            stale = overlay.get();
            overlay.clear();
            service.clear();
            editor.clear();
            if (receiver instanceof InputMethodService ime) {
                service = new WeakReference<>(ime);
                editor = new WeakReference<>(ime.getCurrentInputEditorInfo());
            }
        }
        if (stale == null) return;
        if (Looper.myLooper() == Looper.getMainLooper()) {
            detach(stale);
        } else {
            new Handler(Looper.getMainLooper()).post(() -> detach(stale));
        }
    }

    public static void detach(View view) {
        GboardFloatingKeyboard.removeOverlay(view);
    }

    public static synchronized void mount(FrameLayout host, View root) {
        detach(overlay.get());
        ViewGroup keys = GboardFloatingKeyboard.findKeys(host);
        try {
            if (keys != null) {
                GboardFloatingKeyboard.mount(host, root, keys, (params, width, height) -> {
                    params.width = width;
                    params.height = height;
                    return true;
                });
            } else {
                root.setTranslationX(0);
                root.setTranslationY(0);
                mountDocked(host, root);
            }
            root.setVisibility(View.VISIBLE);
            root.bringToFront();
            observeKeyboard(host, root, keys);
            mountRevision++;
            overlay = new WeakReference<>(root);
        } catch (Throwable failure) {
            detach(root);
            throw failure;
        }
    }

    // The input area and the movable layer may trade places without starting a new session.
    private static void observeKeyboard(FrameLayout host, View panel, ViewGroup keys) {
        ViewTreeObserver observer = panel.getViewTreeObserver();
        class Listener implements ViewTreeObserver.OnGlobalLayoutListener, View.OnAttachStateChangeListener {
            boolean stopped;

            @Override public void onGlobalLayout() {
                try {
                    if (stopped || overlay.get() != panel || panel.getParent() != host
                            || panel.getVisibility() == View.GONE) return;
                    FrameLayout content = GboardFloatingKeyboard.windowContent(host);
                    ViewGroup next = GboardFloatingKeyboard.findKeys(content, panel);
                    if (next == keys) {
                        if (keys != null) return;
                        if (!host.isLaidOut() && panel.getHeight() == 0) return;
                        // Reuse this panel for insets and size changes, but never fill a lost anchor.
                        PanelBounds bounds = resolveKeyboardBounds(host);
                        if (bounds.heightPx == 0 || !host.isShown()
                                || !(panel.getLayoutParams() instanceof FrameLayout.LayoutParams params)) {
                            detach(panel);
                        } else if (sizeDocked(host, params, bounds)) {
                            panel.requestLayout();
                        }
                        return;
                    }
                    View input = content.findViewById(android.R.id.inputArea);
                    // Never fall back to a window-sized overlay between keyboard layouts.
                    if (next == null && (!(input instanceof FrameLayout)
                            || !input.isShown() || !GboardFloatingKeyboard.visibleWithin(input, content))) {
                        detach(panel);
                        return;
                    }
                    FrameLayout docked = input instanceof FrameLayout frame ? frame : host;
                    mount(GboardFloatingKeyboard.overlayHost(docked, next), panel);
                } catch (Throwable unavailable) {
                    detach(panel);
                }
            }

            @Override public void onViewAttachedToWindow(View view) {}
            @Override public void onViewDetachedFromWindow(View view) {
                stopped = true;
                try {
                    if (observer.isAlive()) observer.removeOnGlobalLayoutListener(this);
                } catch (Throwable ignored) {
                    // A stale listener cannot move a replacement panel.
                }
                try {
                    view.removeOnAttachStateChangeListener(this);
                } catch (Throwable ignored) {
                    // The window is already detaching.
                }
            }
        }
        Listener listener = new Listener();
        panel.addOnAttachStateChangeListener(listener);
        observer.addOnGlobalLayoutListener(listener);
    }

    private static void mountDocked(FrameLayout host, View root) {
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, Gravity.TOP);
        // A keyboard that has not been measured yet must not intercept touches.
        sizeDocked(host, params, resolveKeyboardBounds(host));
        host.addView(root, params);
    }

    private static boolean sizeDocked(FrameLayout host, FrameLayout.LayoutParams params, PanelBounds bounds) {
        // FrameLayout adds its padding to margins. Insets and the keyboard may reserve the same strip.
        int top = Math.max(host.getPaddingTop(), bounds.topMarginPx);
        int limit = host.getHeight() - Math.max(host.getPaddingBottom(), bottomOverlap(host));
        int bottom = Math.min(bounds.topMarginPx + bounds.heightPx, limit);
        int height = Math.max(0, bottom - top);
        int margin = top - host.getPaddingTop();
        if (params.height == height && params.topMargin == margin) return false;
        params.height = height;
        params.topMargin = margin;
        return true;
    }

    /** A mandatory gesture region can overlap actual keys. Only a navigation bar occupies space. */
    private static int bottomOverlap(FrameLayout host) {
        WindowInsets insets = host.getRootWindowInsets();
        if (insets == null || Build.VERSION.SDK_INT < 30) return 0;
        int nav = insets.getInsets(WindowInsets.Type.navigationBars()).bottom;
        if (nav == 0) return 0;
        int[] offset = new int[2];
        host.getLocationInWindow(offset);
        int gap = host.getRootView().getHeight() - offset[1] - host.getHeight();
        return Math.max(0, nav - Math.max(0, gap));
    }

    public static FrameLayout resolveInputAreaHost(InputMethodService service) {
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
            if (inputArea instanceof FrameLayout frameLayout) {
                ViewGroup keys = GboardFloatingKeyboard.findKeys(
                        GboardFloatingKeyboard.windowContent(frameLayout));
                return GboardFloatingKeyboard.overlayHost(frameLayout, keys);
            }
            if (decorView instanceof FrameLayout frameLayout) {
                return frameLayout;
            }
            return null;
        } catch (Throwable ignored) {
            return null;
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

    public static PanelBounds resolveKeyboardBounds(FrameLayout host) {
        if (host == null || host.getHeight() <= 0 || host.getWidth() <= 0
                || !GboardFloatingKeyboard.visibleWithin(host, host.getRootView())) {
            return PanelBounds.EMPTY;
        }
        DockedKeyboardSearch search = new DockedKeyboardSearch(host);
        PanelBounds outline = search.find(host, 0);
        return outline != null ? outline : search.fallback;
    }

    /** Prefer the frontmost visible outline. Keep both edges of a geometric fallback. */
    private static final class DockedKeyboardSearch {
        final FrameLayout host;
        final View excluded = overlay.get();
        final int[] origin = new int[2];
        final int[] location = new int[2];
        final int minWidth;
        final int minHeight;
        final int bottomTolerance;
        PanelBounds fallback = PanelBounds.EMPTY;

        DockedKeyboardSearch(FrameLayout host) {
            this.host = host;
            host.getLocationOnScreen(origin);
            minWidth = Math.round(host.getWidth() * 0.85f);
            minHeight = dp(host.getContext(), 160);
            bottomTolerance = dp(host.getContext(), 48);
        }

        PanelBounds find(View view, int depth) {
            if (view == null || view == excluded || depth > 16 || !view.isAttachedToWindow()
                    || view.getVisibility() != View.VISIBLE || !(view.getAlpha() > 0f)) return null;
            if (view != host) {
                boolean outline = GboardFloatingKeyboard.DOCKED_KEYBOARD_TAG.equals(view.getTag());
                int width = view.getWidth();
                int height = view.getHeight();
                if (outline || (width >= minWidth && height >= minHeight)) {
                    view.getLocationOnScreen(location);
                    int left = location[0] - origin[0];
                    int top = location[1] - origin[1];
                    int gap = host.getHeight() - top - height;
                    boolean inside = width > 0 && height > 0 && left < host.getWidth()
                            && left > -width && top >= 0 && gap >= 0;
                    // A narrow or short keyboard still has a reliable outline.
                    if (outline) return inside ? new PanelBounds(top, height) : null;
                    if (inside && top >= host.getHeight() / 3 && gap <= bottomTolerance
                            && (fallback == PanelBounds.EMPTY || top < fallback.topMarginPx)) {
                        fallback = new PanelBounds(top, height);
                    }
                }
            }
            if (view instanceof ViewGroup group) {
                for (int i = group.getChildCount() - 1; i >= 0; i--) {
                    PanelBounds outline = find(group.getChildAt(i), depth + 1);
                    if (outline != null) return outline;
                }
            }
            return null;
        }
    }

    public static final class PanelBounds {
        private static final PanelBounds EMPTY = new PanelBounds(0, 0);
        public final int topMarginPx;
        public final int heightPx;

        PanelBounds(int topMarginPx, int heightPx) {
            this.topMarginPx = topMarginPx;
            this.heightPx = heightPx;
        }
    }

    public static final class Palette {
        public final int scrim;
        public final int cardBackground;
        public final int cardStroke;
        public final int tileBackground;
        public final int tileStroke;
        public final int jsTileBackground;
        public final int jsTileStroke;
        public final int jsBadgeBackground;
        public final int jsBadgeText;
        public final int headerText;
        public final int primaryText;
        public final int secondaryText;
        public final int accent;
        public final int ripple;

        private Palette(
                int scrim,
                int cardBackground,
                int cardStroke,
                int tileBackground,
                int tileStroke,
                int jsTileBackground,
                int jsTileStroke,
                int jsBadgeBackground,
                int jsBadgeText,
                int headerText,
                int primaryText,
                int secondaryText,
                int accent,
                int ripple) {
            this.scrim = scrim;
            this.cardBackground = cardBackground;
            this.cardStroke = cardStroke;
            this.tileBackground = tileBackground;
            this.tileStroke = tileStroke;
            this.jsTileBackground = jsTileBackground;
            this.jsTileStroke = jsTileStroke;
            this.jsBadgeBackground = jsBadgeBackground;
            this.jsBadgeText = jsBadgeText;
            this.headerText = headerText;
            this.primaryText = primaryText;
            this.secondaryText = secondaryText;
            this.accent = accent;
            this.ripple = ripple;
        }

        public static Palette from(Context context) {
            boolean night = context != null
                    && (context.getResources().getConfiguration().uiMode
                    & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
            if (night) {
                return new Palette(
                        0x66000000,
                        0xFF1F2227,
                        0xFF393E46,
                        0xFF2B3038,
                        0xFF3D434D,
                        0xFF24303F,
                        0xFF42628A,
                        0xFF395880,
                        0xFFD2E4FF,
                        0xFFE4E7EC,
                        0xFFF5F7FA,
                        0xFFAEB5BF,
                        0xFF8AB4F8,
                        0x33FFFFFF);
            }
            return new Palette(
                    0x33000000,
                    0xFFF8F9FA,
                    0xFFDADCE0,
                    0xFFFFFFFF,
                    0xFFE0E3E7,
                    0xFFEEF4FD,
                    0xFFBBD3F8,
                    0xFFD2E3FC,
                    0xFF174EA6,
                    0xFF202124,
                    0xFF202124,
                    0xFF5F6368,
                    0xFF1A73E8,
                    0x22000000);
        }
    }
}
