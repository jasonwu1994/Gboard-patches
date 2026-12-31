package dev.jason.gboardpatches.extension.floatingpanel;

import static android.view.View.MeasureSpec.EXACTLY;
import static android.view.View.MeasureSpec.makeMeasureSpec;
import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import android.app.Activity;
import android.graphics.Insets;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.FrameLayout;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-port-420dpi")
public final class GboardDockedPanelBoundsTest {
    private static final int WIDTH = 1080;
    private static final int WINDOW_HEIGHT = 2255;
    private static final int KEYBOARD_TOP = 1307;

    private final Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
    private final FrameLayout window = (FrameLayout) activity.getWindow().getDecorView();
    private WindowInsets insets;
    private boolean rejectInsets;
    private final FrameLayout input = new FrameLayout(activity) {
        @Override public WindowInsets getRootWindowInsets() {
            if (rejectInsets) throw new IllegalStateException("window unavailable");
            return insets;
        }
    };
    private final FrameLayout base = new FrameLayout(activity);
    private final FrameLayout keyboard = new FrameLayout(activity);
    private int detachments;
    private final View panel = new View(activity) {
        @Override protected void onDetachedFromWindow() {
            detachments++;
            super.onDetachedFromWindow();
        }
    };

    @After public void closePanel() {
        GboardFloatingPanelHost.detach(panel);
    }

    @Test public void hiddenNavigationBarDoesNotExposeTheLastRowOfKeys() {
        // The keyboard reaches the window edge even though Android reserves gesture input.
        mountWithGestureNavigation();
        assertEquals(KEYBOARD_TOP, panel.getTop());
        assertEquals(WINDOW_HEIGHT, panel.getBottom());
    }

    @Test public void nativeControlStripIsPreservedEvenWhenTheSystemReportsNoBar() {
        mount(0, 96, 0, 144);
        assertEquals(KEYBOARD_TOP, panel.getTop());
        assertEquals(keyboard.getBottom(), panel.getBottom());
    }

    @Test public void keyboardAndWindowReservingTheSameBarOnlyReduceHeightOnce() {
        mount(126, 65, 44, 82);
        assertEquals(KEYBOARD_TOP, panel.getTop());
        assertEquals(WINDOW_HEIGHT - 126, panel.getBottom());
    }

    @Test public void visibleNavigationBarClipsOnlyThePartOverlappingTheKeys() {
        mount(126, 65, 44, 32);
        assertEquals(KEYBOARD_TOP, panel.getTop());
        assertEquals(WINDOW_HEIGHT - 126, panel.getBottom());
    }

    @Test public void openPanelFollowsLateInsetsAndKeyboardResizeWithoutRemounting() {
        mountWithGestureNavigation();
        insets = new WindowInsets.Builder()
                .setInsets(WindowInsets.Type.navigationBars(), Insets.of(0, 0, 0, 126))
                .build();
        input.getViewTreeObserver().dispatchOnGlobalLayout();
        layout();
        assertEquals(WINDOW_HEIGHT - 126, panel.getBottom());

        insets = null;
        shrinkKeyboardAndRelayout(100);
        assertEquals(KEYBOARD_TOP + 100, panel.getTop());
        assertEquals(WINDOW_HEIGHT, panel.getBottom());
        assertEquals(0, detachments);
    }

    @Test public void missingOutlineNeverUsesTheOldOverlayAsTheKeyboard() {
        mountWithGestureNavigation();
        keyboard.setTag(null);
        shrinkKeyboardAndRelayout(150);
        assertEquals(KEYBOARD_TOP + 150, panel.getTop());
        assertEquals(WINDOW_HEIGHT, panel.getBottom());
    }

    @Test public void failedInsetsRefreshRemovesOnlyTheOverlay() {
        mountWithGestureNavigation();
        rejectInsets = true;
        input.getViewTreeObserver().dispatchOnGlobalLayout();
        assertEquals(1, input.getChildCount());
        assertNull(panel.getParent());
        assertSame(input, base.getParent());
        assertSame(base, keyboard.getParent());
    }

    @Test public void removedKeyboardCannotExpandPanelAcrossTheWindow() {
        mountWithGestureNavigation();
        base.removeView(keyboard);
        refresh();
        assertNull(panel.getParent());
        assertSame(input, base.getParent());
    }

    @Test public void fallbackPreservesTheBottomOfTheVisibleKeyboard() {
        mount(0, 96, 0, 96);
        keyboard.setTag(null);
        refresh();
        assertEquals(KEYBOARD_TOP, panel.getTop());
        assertEquals(keyboard.getBottom(), panel.getBottom());
    }

    @Test public void transparentOldBranchCannotMaskTheNewOutline() {
        mountWithGestureNavigation();
        base.setAlpha(0f);
        View replacement = new View(activity);
        replacement.setTag(keyboard.getTag());
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(MATCH_PARENT, 580, Gravity.BOTTOM);
        params.bottomMargin = 144;
        input.addView(replacement, params);
        refresh();
        assertEquals(replacement.getTop(), panel.getTop());
        assertEquals(replacement.getBottom(), panel.getBottom());
    }

    @Test public void transparentUntaggedKeyboardCannotAnchorTheOverlay() {
        mountWithGestureNavigation();
        keyboard.setTag(null);
        base.setAlpha(0f);
        refresh();
        assertNull(panel.getParent());
    }

    @Test public void narrowOutlineKeepsItsVerticalBounds() {
        mount(0, 65, 0, 144);
        keyboard.getLayoutParams().width = WIDTH * 2 / 3;
        keyboard.requestLayout();
        refresh();
        assertEquals(KEYBOARD_TOP, panel.getTop());
        assertEquals(keyboard.getBottom(), panel.getBottom());
    }

    @Test public void offscreenOutlineCannotAnchorTheOverlay() {
        mountWithGestureNavigation();
        keyboard.setTranslationX(WIDTH);
        refresh();
        assertNull(panel.getParent());
    }

    @Test public void hiddenInputAreaRetiresThePanel() {
        mountWithGestureNavigation();
        input.setVisibility(View.INVISIBLE);
        refresh();
        assertNull(panel.getParent());
        assertSame(base, keyboard.getParent());
    }

    @Test public void transparentWindowBranchRetiresThePanel() {
        mountWithGestureNavigation();
        window.setAlpha(0f);
        refresh();
        assertNull(panel.getParent());
        assertSame(base, keyboard.getParent());
    }

    @Test public void unchangedBoundsDoNotScheduleAnotherLayout() {
        mountWithGestureNavigation();
        input.getViewTreeObserver().dispatchOnGlobalLayout();
        assertFalse(panel.isLayoutRequested());
        assertSame(input, panel.getParent());
    }

    @Test public void hostPaddingDoesNotDisplaceTheOverlay() {
        mountWithGestureNavigation();
        input.setPadding(0, 40, 0, 96);
        refresh();
        assertEquals(base.getTop() + keyboard.getTop(), panel.getTop());
        assertEquals(base.getTop() + keyboard.getBottom(), panel.getBottom());
    }

    @Test public void noRoomAboveNavigationBarCollapsesPanelUntilSpaceReturns() {
        mount(WINDOW_HEIGHT, 65, 0, 0);
        assertEquals(0, panel.getHeight());
        insets = null;
        refresh();
        assertEquals(KEYBOARD_TOP, panel.getTop());
        assertEquals(WINDOW_HEIGHT, panel.getBottom());
        assertEquals(0, detachments);
    }

    @Test public void panelWaitsForFirstLayoutWithoutCoveringTheWindow() {
        input.setId(android.R.id.inputArea);
        window.addView(input, MATCH_PARENT, MATCH_PARENT);
        GboardFloatingPanelHost.mount(input, panel);
        assertEquals(0, panel.getLayoutParams().height);
        input.getViewTreeObserver().dispatchOnGlobalLayout();
        assertSame(input, panel.getParent());
        keyboard.setTag(".keyboard-base-area.keyboard-outline");
        input.addView(keyboard, new FrameLayout.LayoutParams(MATCH_PARENT, 300, Gravity.BOTTOM));
        refresh();
        assertEquals(keyboard.getTop(), panel.getTop());
        assertEquals(keyboard.getBottom(), panel.getBottom());
    }

    private void shrinkKeyboardAndRelayout(int pixels) {
        keyboard.getLayoutParams().height -= pixels;
        keyboard.requestLayout();
        refresh();
    }

    private void refresh() {
        layout();
        input.getViewTreeObserver().dispatchOnGlobalLayout();
        layout();
    }

    private void mountWithGestureNavigation() {
        mount(0, 65, 0, 0);
    }

    private void mount(int nav, int gesture, int hostGap, int keyboardGap) {
        insets = new WindowInsets.Builder()
                .setInsets(WindowInsets.Type.navigationBars(), Insets.of(0, 0, 0, nav))
                .setInsets(WindowInsets.Type.mandatorySystemGestures(), Insets.of(0, 0, 0, gesture))
                .build();
        input.setId(android.R.id.inputArea);
        window.addView(input, new FrameLayout.LayoutParams(MATCH_PARENT, WINDOW_HEIGHT - hostGap, Gravity.TOP));
        input.addView(base, MATCH_PARENT, MATCH_PARENT);
        base.setPadding(0, 0, 0, keyboardGap);
        keyboard.setTag(".keyboard-base-area.keyboard-outline");
        base.addView(keyboard, new FrameLayout.LayoutParams(MATCH_PARENT,
                WINDOW_HEIGHT - hostGap - keyboardGap - KEYBOARD_TOP, Gravity.BOTTOM));
        layout();
        assertEquals(KEYBOARD_TOP, keyboard.getTop());
        GboardFloatingPanelHost.mount(input, panel);
        layout();
    }

    private void layout() {
        window.measure(makeMeasureSpec(WIDTH, EXACTLY), makeMeasureSpec(WINDOW_HEIGHT, EXACTLY));
        window.layout(0, 0, WIDTH, WINDOW_HEIGHT);
    }
}
