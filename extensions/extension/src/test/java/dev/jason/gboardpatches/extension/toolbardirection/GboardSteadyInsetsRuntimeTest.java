package dev.jason.gboardpatches.extension.toolbardirection;

import android.inputmethodservice.InputMethodService;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public final class GboardSteadyInsetsRuntimeTest {
    private static final int WINDOW = 2400;

    @Before public void prepare() {
        GboardSteadyInsetsRuntime.reset();
    }

    private static InputMethodService.Insets insets(int top) {
        InputMethodService.Insets insets = new InputMethodService.Insets();
        insets.contentTopInsets = top;
        insets.visibleTopInsets = top;
        insets.touchableInsets = InputMethodService.Insets.TOUCHABLE_INSETS_REGION;
        return insets;
    }

    @Test public void briefDropIsHeldAndRecoveryPassesThrough() {
        assertFalse(GboardSteadyInsetsRuntime.apply(insets(1400), WINDOW, 1000L, null));
        InputMethodService.Insets dropped = insets(1520);
        assertTrue(GboardSteadyInsetsRuntime.apply(dropped, WINDOW, 1016L, null));
        assertEquals(1400, dropped.contentTopInsets);
        assertEquals(1400, dropped.visibleTopInsets);
        InputMethodService.Insets back = insets(1400);
        assertFalse(GboardSteadyInsetsRuntime.apply(back, WINDOW, 1050L, null));
        assertEquals(1400, back.visibleTopInsets);
    }

    @Test public void lastingDropIsReleasedAfterTheHold() {
        GboardSteadyInsetsRuntime.apply(insets(1400), WINDOW, 1000L, null);
        assertTrue(GboardSteadyInsetsRuntime.apply(insets(1520), WINDOW, 1016L, null));
        InputMethodService.Insets later = insets(1520);
        assertFalse(GboardSteadyInsetsRuntime.apply(later, WINDOW,
                1016L + GboardSteadyInsetsRuntime.HOLD_MS + 1, null));
        assertEquals(1520, later.visibleTopInsets);
    }

    @Test public void growthAndLargeDropsAreNeverHeld() {
        GboardSteadyInsetsRuntime.apply(insets(1400), WINDOW, 1000L, null);
        assertFalse(GboardSteadyInsetsRuntime.apply(insets(1300), WINDOW, 1010L, null));
        assertFalse(GboardSteadyInsetsRuntime.apply(insets(WINDOW), WINDOW, 1020L, null));
    }
}
