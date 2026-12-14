package dev.jason.gboardpatches.extension.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.graphics.Color;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public final class GboardPatchesSliderRowViewTest {

    private static GboardPatchesSliderRowView.Colors testColors() {
        return new GboardPatchesSliderRowView.Colors(
                Color.WHITE,
                0xFF1F1F1F,
                0xFF5F6368,
                0xFF80868B,
                0xFF1A73E8,
                Color.WHITE,
                0xFFD2E3FC,
                0xFF174EA6,
                0x1F1A73E8);
    }

    @Test
    public void snapsValuesUpdatesLiveBadgeAndCommitsOnceOnRelease() {
        Activity activity = Robolectric.buildActivity(Activity.class).create().get();
        List<Integer> previews = new ArrayList<>();
        List<Integer> commits = new ArrayList<>();

        GboardPatchesSettingsContract.SliderRow model = new GboardPatchesSettingsContract.SliderRow(
                "Icon size",
                "Adjust relative size",
                50,
                150,
                5,
                100,
                true,
                value -> value == 100 ? "Auto (100%)" : value + "%",
                commits::add)
                .setDefaultValue(100, "Reset")
                .setPreviewAction(previews::add)
                .setRangeLabels("50%", "150%");

        LinearLayout rowView = GboardPatchesSliderRowView.create(
                activity, model, testColors(), commits::add);
        TextView badge = rowView.findViewWithTag(GboardPatchesSliderRowView.VALUE_BADGE_TAG);
        TextView resetChip = rowView.findViewWithTag(GboardPatchesSliderRowView.RESET_CHIP_TAG);
        GboardPatchesSliderRowView.ExpressiveSliderView slider =
                rowView.findViewWithTag(GboardPatchesSliderRowView.SLIDER_CONTROL_TAG);

        assertNotNull(badge);
        assertNotNull(resetChip);
        assertNotNull(slider);
        assertEquals("Auto (100%)", badge.getText().toString());
        assertEquals(View.GONE, resetChip.getVisibility());

        slider.layout(0, 0, 220, 44);

        slider.onTouchEvent(MotionEvent.obtain(0L, 0L, MotionEvent.ACTION_DOWN, 10f, 22f, 0));
        assertEquals(50, slider.getValue());
        assertEquals("50%", badge.getText().toString());
        assertEquals(View.VISIBLE, resetChip.getVisibility());
        assertTrue(commits.isEmpty());

        slider.onTouchEvent(MotionEvent.obtain(0L, 16L, MotionEvent.ACTION_MOVE, 60f, 22f, 0));
        assertEquals(75, slider.getValue());
        assertEquals("75%", badge.getText().toString());
        assertTrue(commits.isEmpty());

        slider.onTouchEvent(MotionEvent.obtain(0L, 32L, MotionEvent.ACTION_UP, 60f, 22f, 0));
        assertEquals(List.of(50, 75), previews);
        assertEquals(List.of(75), commits);

        resetChip.performClick();
        assertEquals(100, slider.getValue());
        assertEquals("Auto (100%)", badge.getText().toString());
        assertEquals(View.GONE, resetChip.getVisibility());
        assertEquals(List.of(75, 100), commits);
    }

    @Test
    public void failureBoundarySwallowsThrowingFormatterPreviewAndCommitCallbacks() {
        Activity activity = Robolectric.buildActivity(Activity.class).create().get();
        GboardPatchesSettingsContract.SliderRow model = new GboardPatchesSettingsContract.SliderRow(
                "Row height",
                "",
                0,
                150,
                5,
                100,
                true,
                value -> {
                    throw new IllegalStateException("formatter boom");
                },
                value -> {
                    throw new IllegalStateException("commit boom");
                })
                .setPreviewAction(value -> {
                    throw new IllegalStateException("preview boom");
                })
                .setDefaultValue(100, "Reset");

        assertEquals("100", model.formatValue(100));

        LinearLayout rowView = GboardPatchesSliderRowView.create(
                activity, model, testColors(), value -> {
                    throw new IllegalStateException("dispatcher boom");
                });
        GboardPatchesSliderRowView.ExpressiveSliderView slider =
                rowView.findViewWithTag(GboardPatchesSliderRowView.SLIDER_CONTROL_TAG);
        slider.layout(0, 0, 220, 44);

        // Must never throw into host Activity / IME process.
        slider.onTouchEvent(MotionEvent.obtain(0L, 0L, MotionEvent.ACTION_DOWN, 10f, 22f, 0));
        slider.onTouchEvent(MotionEvent.obtain(0L, 16L, MotionEvent.ACTION_UP, 10f, 22f, 0));
        assertEquals(0, slider.getValue());

        assertTrue(slider.performAccessibilityAction(
                AccessibilityNodeInfo.ACTION_SCROLL_FORWARD, null));
        assertEquals(5, slider.getValue());
    }

    @Test
    public void cancelTouchRevertsWithoutCommittingAndRtlFlipsDirection() {
        Activity activity = Robolectric.buildActivity(Activity.class).create().get();
        List<Integer> commits = new ArrayList<>();

        GboardPatchesSettingsContract.SliderRow model = new GboardPatchesSettingsContract.SliderRow(
                "Row height",
                "",
                0,
                150,
                5,
                100,
                true,
                value -> value + "%",
                commits::add)
                .setDefaultValue(100, "Reset");

        LinearLayout rowView = GboardPatchesSliderRowView.create(
                activity, model, testColors(), commits::add);
        TextView badge = rowView.findViewWithTag(GboardPatchesSliderRowView.VALUE_BADGE_TAG);
        TextView resetChip = rowView.findViewWithTag(GboardPatchesSliderRowView.RESET_CHIP_TAG);
        GboardPatchesSliderRowView.ExpressiveSliderView slider =
                rowView.findViewWithTag(GboardPatchesSliderRowView.SLIDER_CONTROL_TAG);
        slider.layout(0, 0, 220, 44);

        slider.onTouchEvent(MotionEvent.obtain(0L, 0L, MotionEvent.ACTION_DOWN, 10f, 22f, 0));
        assertEquals(0, slider.getValue());
        assertEquals("0%", badge.getText().toString());
        assertEquals(View.VISIBLE, resetChip.getVisibility());

        slider.onTouchEvent(MotionEvent.obtain(0L, 16L, MotionEvent.ACTION_CANCEL, 10f, 22f, 0));
        assertEquals(100, slider.getValue());
        assertEquals("100%", badge.getText().toString());
        assertEquals(View.GONE, resetChip.getVisibility());
        assertTrue(commits.isEmpty());

        activity.getApplicationInfo().flags |= android.content.pm.ApplicationInfo.FLAG_SUPPORTS_RTL;
        activity.setContentView(rowView);
        slider.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        slider.layout(0, 0, 220, 44);
        assertEquals(View.LAYOUT_DIRECTION_RTL, slider.getLayoutDirection());
        slider.onTouchEvent(MotionEvent.obtain(0L, 32L, MotionEvent.ACTION_DOWN, 10f, 22f, 0));
        slider.onTouchEvent(MotionEvent.obtain(0L, 48L, MotionEvent.ACTION_UP, 10f, 22f, 0));
        assertEquals(150, slider.getValue());
        assertEquals(List.of(150), commits);
    }
}
