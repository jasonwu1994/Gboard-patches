package dev.jason.gboardpatches.extension.calculator;

import android.content.res.Configuration;
import android.graphics.Paint;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.util.function.BooleanSupplier;

import dev.jason.gboardpatches.extension.floatingpanel.GboardFloatingKeyboard;

/** Adapts a visible result to the current suggestion header without changing editor identity. */
final class GboardCalculatorRowLayout {
    private GboardCalculatorRowLayout() {}

    static int minimumWidth(int tap, int gap) {
        return 3 * (tap + gap);
    }

    static int answerWidth(int width, int tap, int gap, int preferred) {
        int content = width - tap - 3 * gap;
        return Math.max(Math.round(content / 2.7f), Math.min(preferred, content - tap));
    }

    static void mount(FrameLayout parent, View row, View header, TextView answer,
            int tap, int gap, int margin, int preferred) {
        // The native toolbar remains live beneath the gaps between the three controls.
        boolean dark = (row.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        row.setBackgroundColor(dark ? 0xff17181a : 0xffffffff);
        row.setClickable(true);
        // Reserve enough space for the whole answer at the smallest permitted font.
        Paint smallest = new Paint(answer.getPaint());
        smallest.setTextSize(answer.getAutoSizeMinTextSize());
        int minimumAnswer = (int) Math.ceil(smallest.measureText(answer.getText().toString()))
                + answer.getPaddingLeft() + answer.getPaddingRight();
        int requested = 2 * tap + 3 * gap + Math.max(tap, minimumAnswer);
        GboardFloatingKeyboard.mount(parent, row, header, (params, width, height) -> {
            if (width < requested || height <= 0) return false;
            params.width = Math.max(requested, width - 2 * margin);
            params.height = Math.min(height, tap);
            answer.getLayoutParams().width = Math.max(tap, answerWidth(params.width, tap, gap, preferred));
            answer.requestLayout();
            return true;
        });
    }

    static void observeMode(FrameLayout input, View row, View header,
            BooleanSupplier dockReady, Runnable refresh) {
        ViewTreeObserver observer = row.getViewTreeObserver();
        class Observer implements ViewTreeObserver.OnGlobalLayoutListener, View.OnAttachStateChangeListener {
            boolean pending;
            boolean stopped;

            @Override public void onGlobalLayout() {
                try {
                    if (stopped || pending || !row.isAttachedToWindow() || row.getVisibility() == View.GONE) return;
                    ViewGroup keys = GboardFloatingKeyboard.findKeys(GboardFloatingKeyboard.windowContent(input));
                    View next = keys == null ? null : GboardFloatingKeyboard.header(keys);
                    boolean ready = keys == null ? header == null || dockReady.getAsBoolean()
                            : next != null && next.isShown() && next.getAlpha() > 0f;
                    if (ready && header == next) {
                        row.setVisibility(View.VISIBLE);
                        return;
                    }
                    // The old keyboard can disappear a layout pass before its replacement.
                    row.setVisibility(View.INVISIBLE);
                    if (!ready) return;
                    pending = row.post(() -> {
                        pending = false;
                        try {
                            if (!stopped && row.isAttachedToWindow()) refresh.run();
                        } catch (Throwable unavailable) {
                            retire();
                        }
                    });
                    if (!pending) retire();
                } catch (Throwable unavailable) {
                    retire();
                }
            }

            void retire() {
                stop();
                GboardFloatingKeyboard.removeOverlay(row);
            }

            @Override public void onViewAttachedToWindow(View view) {}
            @Override public void onViewDetachedFromWindow(View view) { stop(); }

            void stop() {
                stopped = true;
                try {
                    if (observer.isAlive()) observer.removeOnGlobalLayoutListener(this);
                } catch (Throwable ignored) {
                    // The window may already be gone.
                }
                try {
                    row.removeOnAttachStateChangeListener(this);
                } catch (Throwable ignored) {
                    // Teardown must not interrupt input.
                }
            }
        }
        Observer listener = new Observer();
        row.addOnAttachStateChangeListener(listener);
        observer.addOnGlobalLayoutListener(listener);
    }
}
