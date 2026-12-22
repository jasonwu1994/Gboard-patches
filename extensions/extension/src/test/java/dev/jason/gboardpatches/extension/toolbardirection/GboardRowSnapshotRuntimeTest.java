package dev.jason.gboardpatches.extension.toolbardirection;

import android.content.Context;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public final class GboardRowSnapshotRuntimeTest {
    @Test public void emptyRowHasNoItems() {
        Context context = RuntimeEnvironment.getApplication();
        LinearLayout row = new LinearLayout(context);
        FrameLayout emptyList = new FrameLayout(context);
        row.addView(emptyList);
        row.layout(0, 0, 500, 40);
        emptyList.layout(0, 0, 500, 40);
        assertEquals(0, GboardRowSnapshotRuntime.countItems(row));
    }

    @Test public void countsOnlyVisibleDrawnLeaves() {
        Context context = RuntimeEnvironment.getApplication();
        LinearLayout row = new LinearLayout(context);
        View shown = new View(context);
        View faded = new View(context);
        View hidden = new View(context);
        View unsized = new View(context);
        row.addView(shown);
        row.addView(faded);
        row.addView(hidden);
        row.addView(unsized);
        row.layout(0, 0, 500, 40);
        shown.layout(0, 0, 40, 40);
        faded.layout(40, 0, 80, 40);
        hidden.layout(80, 0, 120, 40);
        faded.setAlpha(0f);
        hidden.setVisibility(View.INVISIBLE);
        assertEquals(1, GboardRowSnapshotRuntime.countItems(row));
    }

    @Test public void rowCountsAsBackOnceMostItemsReturn() {
        assertFalse(GboardRowSnapshotRuntime.hasEnoughItems(0, 9));
        assertFalse(GboardRowSnapshotRuntime.hasEnoughItems(3, 9));
        assertTrue(GboardRowSnapshotRuntime.hasEnoughItems(7, 9));
        assertTrue(GboardRowSnapshotRuntime.hasEnoughItems(9, 9));
        assertTrue(GboardRowSnapshotRuntime.hasEnoughItems(1, 0));
    }
}
