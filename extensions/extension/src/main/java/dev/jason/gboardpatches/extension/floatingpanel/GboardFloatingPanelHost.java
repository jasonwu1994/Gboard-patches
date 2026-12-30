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
        try {
            if (view != null && view.getParent() instanceof ViewGroup parent) {
                parent.removeView(view);
            }
        } catch (Throwable ignored) {
            // Window teardown may already be in progress.
        }
    }

    public static synchronized void mount(FrameLayout host, View root) {
        detach(overlay.get());
        PanelBounds bounds = resolveKeyboardBounds(host);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, bounds.heightPx, Gravity.TOP);
        params.topMargin = bounds.topMarginPx;
        int bottom = bottomOverlap(host);
        if (params.height > bottom) {
            params.height -= bottom;
        } else if (params.height == ViewGroup.LayoutParams.MATCH_PARENT) {
            params.bottomMargin = bottom;
        }
        host.addView(root, params);
        mountRevision++;
        overlay = new WeakReference<>(root);
        root.bringToFront();
    }

    /** Gesture navigation can report a zero navigation bar even with the IME controls visible. */
    private static int bottomOverlap(FrameLayout host) {
        WindowInsets insets = host.getRootWindowInsets();
        if (insets == null || Build.VERSION.SDK_INT < 30) return 0;
        int nav = insets.getInsets(WindowInsets.Type.navigationBars()).bottom;
        int gestures = insets.getInsets(WindowInsets.Type.mandatorySystemGestures()).bottom;
        int reserved = Math.max(nav, gestures > 0 ? Math.max(gestures, dp(host.getContext(), 48)) : 0);
        int[] offset = new int[2];
        host.getLocationInWindow(offset);
        int gap = host.getRootView().getHeight() - offset[1] - host.getHeight();
        return Math.max(0, reserved - Math.max(0, gap));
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
                return frameLayout;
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
        if (host == null || host.getHeight() <= 0 || host.getWidth() <= 0) {
            return new PanelBounds(0, ViewGroup.LayoutParams.MATCH_PARENT);
        }
        int[] hostLocation = new int[2];
        host.getLocationOnScreen(hostLocation);
        Context context = host.getContext();
        int minWidth = Math.round(host.getWidth() * 0.85f);
        int minHeight = dp(context, 160);
        int bottomTolerance = dp(context, 48);
        int[] scratchLocation = new int[2];
        int keyboardScreenTop = findKeyboardPanelTop(
                host, host, hostLocation[1], minWidth, minHeight, bottomTolerance,
                scratchLocation, Integer.MAX_VALUE, 0);
        if (keyboardScreenTop == Integer.MAX_VALUE) {
            return new PanelBounds(0, ViewGroup.LayoutParams.MATCH_PARENT);
        }
        int topInHost = Math.max(0, keyboardScreenTop - hostLocation[1]);
        int height = host.getHeight() - topInHost;
        if (height <= dp(context, 120)) {
            return new PanelBounds(0, ViewGroup.LayoutParams.MATCH_PARENT);
        }
        return new PanelBounds(topInHost, height);
    }

    private static int findKeyboardPanelTop(FrameLayout host, View current,
            int hostScreenTop, int minWidth, int minHeight, int bottomTolerance,
            int[] scratchLocation, int bestScreenTop, int depth) {
        if (current == null || depth > 16 || current.getVisibility() != View.VISIBLE
                || !current.isAttachedToWindow()) {
            return bestScreenTop;
        }
        if (current != host
                && current.getWidth() >= minWidth
                && current.getHeight() >= minHeight) {
            current.getLocationOnScreen(scratchLocation);
            int hostBottom = hostScreenTop + host.getHeight();
            int minimumTop = hostScreenTop + host.getHeight() / 3;
            if (scratchLocation[1] >= minimumTop
                    && scratchLocation[1] + current.getHeight()
                    >= hostBottom - bottomTolerance) {
                bestScreenTop = Math.min(bestScreenTop, scratchLocation[1]);
            }
        }
        if (current instanceof ViewGroup group) {
            for (int index = 0; index < group.getChildCount(); index++) {
                bestScreenTop = findKeyboardPanelTop(
                        host, group.getChildAt(index), hostScreenTop,
                        minWidth, minHeight, bottomTolerance, scratchLocation,
                        bestScreenTop, depth + 1);
            }
        }
        return bestScreenTop;
    }

    public static final class PanelBounds {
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
