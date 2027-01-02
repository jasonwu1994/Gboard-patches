package dev.jason.gboardpatches.extension.toprowswipe;

import android.view.View;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

import java.util.concurrent.atomic.AtomicInteger;

import dev.jason.gboardpatches.extension.secondtoolbar.GboardSecondToolbarUiSafety;

@RunWith(RobolectricTestRunner.class)
public final class GboardTopRowSwipeUiSafetyTest {
    @Test
    public void warningObserverFailureDoesNotDiscardTheEditedValue() {
        var field = new QuickJsLimitField(RuntimeEnvironment.getApplication(), 65536, 1024, 65536, "64");
        field.onChange(() -> { throw new AssertionError("view lost"); });
        field.setText("2048");
        Assert.assertEquals(2097152, field.read("invalid"));
    }

    @Test
    public void failingCallbacksDoNotReachTheHost() {
        View view = new View(RuntimeEnvironment.getApplication());
        AtomicInteger calls = new AtomicInteger();

        GboardTopRowSwipeUiSafety.click("click", ignored -> {
            calls.incrementAndGet();
            throw new IllegalStateException("click");
        }).onClick(view);
        GboardTopRowSwipeUiSafety.dialogClick("dialog", (dialog, which) -> {
            calls.incrementAndGet();
            throw new IllegalStateException("dialog");
        }).onClick(null, 0);
        GboardTopRowSwipeUiSafety.show("show", dialog -> {
            calls.incrementAndGet();
            throw new IllegalStateException("show");
        }).onShow(null);
        GboardTopRowSwipeUiSafety.dismiss("dismiss", dialog -> {
            calls.incrementAndGet();
            throw new IllegalStateException("dismiss");
        }).onDismiss(null);
        GboardTopRowSwipeUiSafety.runnable("runnable", () -> {
            calls.incrementAndGet();
            throw new IllegalStateException("runnable");
        }).run();

        Assert.assertEquals(5, calls.get());
    }

    @Test
    public void failingGestureCallbacksReportUnhandled() {
        View view = new View(RuntimeEnvironment.getApplication());

        Assert.assertFalse(GboardTopRowSwipeUiSafety.longClick("long", ignored -> {
            throw new IllegalStateException("long");
        }).onLongClick(view));
        Assert.assertFalse(GboardTopRowSwipeUiSafety.touch("touch", (ignored, event) -> {
            throw new IllegalStateException("touch");
        }).onTouch(view, null));
        Assert.assertTrue(GboardTopRowSwipeUiSafety.longClick("long", ignored -> true)
                .onLongClick(view));
    }

    @Test
    public void nullListenersStayNull() {
        Assert.assertNull(GboardTopRowSwipeUiSafety.click("click", null));
        Assert.assertNull(GboardTopRowSwipeUiSafety.dialogClick("dialog", null));
        Assert.assertNull(GboardTopRowSwipeUiSafety.runnable("runnable", null));
    }

    @Test
    public void secondToolbarBoundarySwallowsFailures() {
        View view = new View(RuntimeEnvironment.getApplication());
        AtomicInteger calls = new AtomicInteger();

        GboardSecondToolbarUiSafety.click("click", ignored -> {
            calls.incrementAndGet();
            throw new IllegalStateException("click");
        }).onClick(view);

        Assert.assertEquals(1, calls.get());
    }
}
