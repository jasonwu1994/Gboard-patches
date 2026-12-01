package dev.jason.gboardpatches.extension.toprowswipe;

import android.inputmethodservice.InputMethodService;
import android.view.inputmethod.InputConnection;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

/** A script launch that fails before the run starts must free its slot for the next tap. */
@RunWith(RobolectricTestRunner.class)
public final class GboardQuickJsSlotLaunchFailureBoundaryTest {
    @Before
    public void setUp() {
        GboardQuickJsFeature.resetRuntimeStateForTests();
    }

    @After
    public void tearDown() {
        GboardQuickJsFeature.resetRuntimeStateForTests();
    }

    @Test
    public void failingLaunchReleasesTheSlot() {
        InputMethodService deadEditor = new InputMethodService() {
            @Override
            public InputConnection getCurrentInputConnection() {
                throw new IllegalStateException("editor binder died");
            }
        };
        GboardQuickJsFeature.QuickJsSlotConfig config =
                new GboardQuickJsFeature.QuickJsSlotConfig(3, "return 'x';", 1_000L, false);

        Assert.assertTrue(GboardQuickJsFeature.consumePanelScript(
                RuntimeEnvironment.getApplication(), deadEditor, config));

        GboardQuickJsFeature.QuickJsSlotKey key = new GboardQuickJsFeature.QuickJsSlotKey(3);
        Assert.assertTrue("slot stayed busy after a failed launch",
                GboardQuickJsFeature.tryBeginSlotRunForTests(key));
        GboardQuickJsFeature.finishSlotRunForTests(key);
    }
}
