package dev.jason.gboardpatches.extension.floatingpanel;

import android.app.Activity;
import android.view.View;
import android.widget.FrameLayout;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public final class GboardFloatingKeyboardFailureBoundaryTest {
    @Test public void panelTracksModeChangesAcrossWindowBranches() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout input = new FrameLayout(activity);
        input.setId(android.R.id.inputArea);
        activity.setContentView(input);
        FrameLayout content = (FrameLayout) input.getParent();
        View panel = new View(activity);
        GboardFloatingPanelHost.mount(input, panel);
        var keyboard = new dev.jason.gboardpatches.extension.fixtures.FloatingKeyboardFixture(activity);
        keyboard.place(content, 40, 90, 210, 260);
        content.getViewTreeObserver().dispatchOnGlobalLayout();
        content.getViewTreeObserver().dispatchOnPreDraw();
        Assert.assertSame(content, panel.getParent());
        Assert.assertEquals(210, panel.getLayoutParams().width);
        keyboard.setAlpha(0f);
        content.getViewTreeObserver().dispatchOnGlobalLayout();
        content.getViewTreeObserver().dispatchOnPreDraw();
        Assert.assertSame(input, panel.getParent());
        Assert.assertEquals(0f, panel.getTranslationX(), 0f);
        Assert.assertEquals(0f, panel.getTranslationY(), 0f);
        GboardFloatingPanelHost.detach(panel);
    }

    @Test public void losingFloatingAnchorWithoutInputAreaNeverCoversWindowContent() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout content = activity.findViewById(android.R.id.content);
        var keyboard = new dev.jason.gboardpatches.extension.fixtures.FloatingKeyboardFixture(activity);
        keyboard.place(content, 40, 90, 210, 260);
        View panel = new View(activity);
        GboardFloatingPanelHost.mount(content, panel);
        content.removeView(keyboard);
        content.getViewTreeObserver().dispatchOnGlobalLayout();
        Assert.assertNull(panel.getParent());
    }

    @Test public void panelStopsInterceptingWhenModeLookupFails() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        boolean[] broken = {false};
        FrameLayout input = new FrameLayout(activity) {
            @Override public Object getTag() {
                if (broken[0]) throw new LinkageError("window changed");
                return super.getTag();
            }
        };
        activity.setContentView(input);
        View panel = new View(activity);
        GboardFloatingPanelHost.mount(input, panel);
        broken[0] = true;
        input.getViewTreeObserver().dispatchOnGlobalLayout();
        Assert.assertNull(panel.getParent());
    }

    @Test public void transparentAncestorRetiresOverlayWithoutRemovingKeyboard() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout host = new FrameLayout(activity);
        activity.setContentView(host);
        FrameLayout container = new FrameLayout(activity);
        host.addView(container);
        View anchor = new View(activity);
        container.addView(anchor);
        anchor.layout(0, 0, 210, 120);
        View overlay = new View(activity);
        GboardFloatingKeyboard.mount(host, overlay, anchor, (p, w, h) -> true);
        container.setAlpha(0f);
        host.getViewTreeObserver().dispatchOnPreDraw();
        Assert.assertNull(overlay.getParent());
        Assert.assertSame(container, anchor.getParent());
    }

    @Test public void failedRemovalLeavesNoTouchablePanel() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout host = new FrameLayout(activity) {
            @Override public void removeView(View view) { throw new LinkageError("window closed"); }
        };
        activity.setContentView(host);
        View overlay = new View(activity);
        host.addView(overlay);
        GboardFloatingPanelHost.detach(overlay);
        Assert.assertEquals(View.GONE, overlay.getVisibility());
    }

    @Test public void brokenWindowDuringAttachmentRollsBackPartialMount() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout host = new FrameLayout(activity);
        activity.setContentView(host);
        View anchor = new View(activity);
        host.addView(anchor);
        anchor.layout(0, 0, 210, 120);
        View overlay = new View(activity) {
            @Override public android.view.ViewTreeObserver getViewTreeObserver() {
                throw new LinkageError("window changed");
            }
        };
        Assert.assertThrows(IllegalStateException.class, () ->
                GboardFloatingKeyboard.mount(host, overlay, anchor, (p, w, h) -> true));
        Assert.assertNull(overlay.getParent());
        Assert.assertEquals(1, host.getChildCount());
    }

    @Test public void failedSizingRemovesOnlyOverlayAndStopsObserving() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout host = new FrameLayout(activity);
        activity.setContentView(host);
        View anchor = new View(activity);
        host.addView(anchor);
        anchor.layout(0, 0, 210, 120);
        View overlay = new View(activity);
        int[] calls = {0};
        GboardFloatingKeyboard.mount(host, overlay, anchor, (params, width, height) -> {
            if (++calls[0] > 1) throw new LinkageError("window changed");
            params.width = width;
            params.height = height;
            return true;
        });
        anchor.layout(0, 0, 230, 120);
        host.getViewTreeObserver().dispatchOnPreDraw();
        Assert.assertNull(overlay.getParent());
        Assert.assertSame(host, anchor.getParent());
        anchor.layout(0, 0, 240, 120);
        host.getViewTreeObserver().dispatchOnPreDraw();
        Assert.assertEquals(2, calls[0]);
    }
}
