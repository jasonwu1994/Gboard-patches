package dev.jason.gboardpatches.extension.settings;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.animation.DecelerateInterpolator;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Reusable Material 3 Expressive slider row component shared across settings shells.
 *
 * <p>Renders a title header with a live-updating value badge, an optional one-tap reset chip when
 * the value differs from default, an optional summary, a custom M3 Expressive track-and-handle
 * slider with haptic step detents, and optional range endpoint labels.</p>
 */
public final class GboardPatchesSliderRowView {
    public static final String VALUE_BADGE_TAG = "gboard-patches-slider-value-badge";
    public static final String RESET_CHIP_TAG = "gboard-patches-slider-reset-chip";
    public static final String SLIDER_CONTROL_TAG = "gboard-patches-slider-control";

    private static final float DISABLED_CONTENT_ALPHA = 0.38f;
    private static final float ROW_TITLE_SP = 16f;
    private static final float ROW_SUMMARY_SP = 13.5f;
    private static final float VALUE_BADGE_SP = 12.5f;
    private static final float RESET_CHIP_SP = 12f;
    private static final float RANGE_LABEL_SP = 11.5f;
    private static final Typeface MEDIUM_TYPEFACE =
            Typeface.create("sans-serif-medium", Typeface.NORMAL);

    public static final class Colors {
        public final int surface;
        public final int textPrimary;
        public final int textSecondary;
        public final int textTertiary;
        public final int accent;
        public final int onAccent;
        public final int accentContainer;
        public final int onAccentContainer;
        public final int pressedOverlay;

        public Colors(
                int surface,
                int textPrimary,
                int textSecondary,
                int textTertiary,
                int accent,
                int onAccent,
                int accentContainer,
                int onAccentContainer,
                int pressedOverlay) {
            this.surface = surface;
            this.textPrimary = textPrimary;
            this.textSecondary = textSecondary;
            this.textTertiary = textTertiary;
            this.accent = accent;
            this.onAccent = onAccent;
            this.accentContainer = accentContainer;
            this.onAccentContainer = onAccentContainer;
            this.pressedOverlay = pressedOverlay;
        }
    }

    public interface CommitDispatcher {
        void commit(int value);
    }

    private GboardPatchesSliderRowView() {
    }

    public static LinearLayout create(
            Context context,
            GboardPatchesSettingsContract.SliderRow rowModel,
            Colors colors,
            CommitDispatcher commitDispatcher) {
        boolean enabled = rowModel.isEnabled();
        float density = context.getResources().getDisplayMetrics().density;

        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(density, 72));
        row.setPadding(dp(density, 16), dp(density, 14), dp(density, 16), dp(density, 12));
        row.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        row.setEnabled(enabled);
        row.setClickable(false);
        row.setFocusable(false);

        int titleColor = enabled
                ? colors.textPrimary
                : blendAlpha(colors.textPrimary, DISABLED_CONTENT_ALPHA);
        int summaryBaseColor = GboardPatchesSwitchDrawables.blend(
                colors.textSecondary, colors.textTertiary, 0.5f);
        int summaryColor = enabled
                ? summaryBaseColor
                : blendAlpha(summaryBaseColor, DISABLED_CONTENT_ALPHA);

        // Header: title on the left, optional reset pill + live value pill on the right.
        LinearLayout headerRow = new LinearLayout(context);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);
        headerRow.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView titleView = new TextView(context);
        titleView.setText(rowModel.getTitle());
        titleView.setTextColor(titleColor);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, ROW_TITLE_SP);
        titleView.setTypeface(MEDIUM_TYPEFACE);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        titleParams.setMarginEnd(dp(density, 10));
        headerRow.addView(titleView, titleParams);

        Integer defaultValue = rowModel.getDefaultValue();
        String resetLabel = rowModel.getResetLabel();
        boolean supportsReset = defaultValue != null && !TextUtils.isEmpty(resetLabel);

        TextView resetChip = null;
        if (supportsReset) {
            resetChip = new TextView(context);
            resetChip.setTag(RESET_CHIP_TAG);
            resetChip.setText(resetLabel);
            resetChip.setTextSize(TypedValue.COMPLEX_UNIT_SP, RESET_CHIP_SP);
            resetChip.setTypeface(MEDIUM_TYPEFACE);
            resetChip.setTextColor(colors.accent);
            resetChip.setSingleLine(true);
            resetChip.setGravity(Gravity.CENTER);
            resetChip.setMinHeight(dp(density, 28));
            resetChip.setPadding(dp(density, 10), dp(density, 3), dp(density, 10), dp(density, 3));
            GradientDrawable resetBg = new GradientDrawable();
            resetBg.setColor(blendAlpha(colors.accent, 0.11f));
            resetBg.setCornerRadius(dp(density, 999));
            GradientDrawable resetMask = new GradientDrawable();
            resetMask.setColor(Color.WHITE);
            resetMask.setCornerRadius(dp(density, 999));
            resetChip.setBackground(new RippleDrawable(
                    ColorStateList.valueOf(colors.pressedOverlay), resetBg, resetMask));
            resetChip.setClickable(enabled);
            resetChip.setFocusable(enabled);
            LinearLayout.LayoutParams resetParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            resetParams.setMarginEnd(dp(density, 6));
            headerRow.addView(resetChip, resetParams);
        }

        TextView valueBadge = new TextView(context);
        valueBadge.setTag(VALUE_BADGE_TAG);
        valueBadge.setText(rowModel.formatValue(rowModel.getValue()));
        valueBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, VALUE_BADGE_SP);
        valueBadge.setTypeface(MEDIUM_TYPEFACE);
        valueBadge.setSingleLine(true);
        valueBadge.setGravity(Gravity.CENTER);
        valueBadge.setMinHeight(dp(density, 28));
        valueBadge.setPadding(dp(density, 10), dp(density, 3), dp(density, 10), dp(density, 3));
        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setCornerRadius(dp(density, 999));
        if (enabled) {
            badgeBg.setColor(colors.accentContainer);
            valueBadge.setTextColor(colors.onAccentContainer);
        } else {
            badgeBg.setColor(blendAlpha(colors.textSecondary, 0.10f));
            valueBadge.setTextColor(blendAlpha(colors.textSecondary, DISABLED_CONTENT_ALPHA));
        }
        valueBadge.setBackground(badgeBg);
        headerRow.addView(valueBadge, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        row.addView(headerRow);

        // Optional summary line.
        String summary = rowModel.getSummary();
        if (!TextUtils.isEmpty(summary)) {
            TextView summaryView = new TextView(context);
            summaryView.setText(summary);
            summaryView.setTextColor(summaryColor);
            summaryView.setTextSize(TypedValue.COMPLEX_UNIT_SP, ROW_SUMMARY_SP);
            summaryView.setLineSpacing(0f, 1.1f);
            LinearLayout.LayoutParams summaryParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            summaryParams.topMargin = dp(density, 4);
            row.addView(summaryView, summaryParams);
        }

        // Custom Material 3 Expressive slider control.
        final TextView resetChipRef = resetChip;
        ExpressiveSliderView sliderView = new ExpressiveSliderView(context, rowModel, colors);
        sliderView.setTag(SLIDER_CONTROL_TAG);
        sliderView.setEnabled(enabled);
        LinearLayout.LayoutParams sliderParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(density, 44));
        sliderParams.topMargin = dp(density, 6);
        row.addView(sliderView, sliderParams);

        Runnable syncResetVisibility = () -> {
            if (resetChipRef == null || defaultValue == null) {
                return;
            }
            boolean show = enabled && sliderView.getValue() != defaultValue.intValue();
            resetChipRef.setVisibility(show ? View.VISIBLE : View.GONE);
        };
        syncResetVisibility.run();

        sliderView.setListener(new ExpressiveSliderView.Listener() {
            @Override
            public void onValueChanged(int newValue, boolean fromUser) {
                valueBadge.setText(rowModel.formatValue(newValue));
                syncResetVisibility.run();
                if (fromUser && rowModel.getPreviewAction() != null) {
                    try {
                        rowModel.getPreviewAction().accept(newValue);
                    } catch (Throwable ignored) {
                    }
                }
            }

            @Override
            public void onValueCommitted(int committedValue) {
                valueBadge.setText(rowModel.formatValue(committedValue));
                syncResetVisibility.run();
                dispatchCommit(commitDispatcher, rowModel, committedValue);
            }
        });

        if (resetChipRef != null && defaultValue != null) {
            resetChipRef.setOnClickListener(v -> {
                try {
                    if (!enabled) {
                        return;
                    }
                    int target = defaultValue.intValue();
                    if (sliderView.getValue() == target) {
                        return;
                    }
                    performStepHaptic(v);
                    sliderView.setValueAnimated(target);
                    valueBadge.setText(rowModel.formatValue(target));
                    syncResetVisibility.run();
                    dispatchCommit(commitDispatcher, rowModel, target);
                } catch (Throwable ignored) {
                }
            });
        }

        // Optional min/max range labels under the track.
        String minLabel = rowModel.getMinLabel();
        String maxLabel = rowModel.getMaxLabel();
        if (!TextUtils.isEmpty(minLabel) || !TextUtils.isEmpty(maxLabel)) {
            LinearLayout rangeRow = new LinearLayout(context);
            rangeRow.setOrientation(LinearLayout.HORIZONTAL);
            rangeRow.setPadding(dp(density, 10), 0, dp(density, 10), 0);
            int labelColor = enabled
                    ? colors.textTertiary
                    : blendAlpha(colors.textTertiary, DISABLED_CONTENT_ALPHA);

            TextView minView = new TextView(context);
            minView.setText(minLabel == null ? "" : minLabel);
            minView.setTextColor(labelColor);
            minView.setTextSize(TypedValue.COMPLEX_UNIT_SP, RANGE_LABEL_SP);
            minView.setSingleLine(true);
            rangeRow.addView(minView, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView maxView = new TextView(context);
            maxView.setText(maxLabel == null ? "" : maxLabel);
            maxView.setTextColor(labelColor);
            maxView.setTextSize(TypedValue.COMPLEX_UNIT_SP, RANGE_LABEL_SP);
            maxView.setSingleLine(true);
            maxView.setGravity(Gravity.END);
            rangeRow.addView(maxView, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            LinearLayout.LayoutParams rangeParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rangeParams.topMargin = dp(density, -2);
            row.addView(rangeRow, rangeParams);
        }

        return row;
    }

    private static void dispatchCommit(
            CommitDispatcher commitDispatcher,
            GboardPatchesSettingsContract.SliderRow rowModel,
            int value) {
        try {
            if (commitDispatcher != null) {
                commitDispatcher.commit(value);
            } else if (rowModel.getChangeAction() != null) {
                rowModel.getChangeAction().accept(value);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void performStepHaptic(View view) {
        if (view == null) {
            return;
        }
        try {
            int constant = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1
                    ? HapticFeedbackConstants.TEXT_HANDLE_MOVE
                    : HapticFeedbackConstants.CLOCK_TICK;
            view.performHapticFeedback(constant);
        } catch (Throwable ignored) {
        }
    }

    private static int dp(float density, float valueDp) {
        return Math.round(valueDp * density);
    }

    private static int blendAlpha(int color, float alphaFraction) {
        int alpha = Math.round(Color.alpha(color) * alphaFraction);
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color));
    }

    /**
     * Custom Material 3 Expressive slider widget: thick pill track with inner cut-out gap around
     * a vertical pill handle, smooth press-narrowing animation, optional default-value tick dot,
     * end stop indicator, haptic step detents, and full TalkBack SeekBar accessibility.
     */
    public static final class ExpressiveSliderView extends View {
        private static final float TRACK_HEIGHT_DP = 10f;
        private static final float TRACK_OUTER_RADIUS_DP = 5f;
        private static final float TRACK_INNER_RADIUS_DP = 2f;
        private static final float THUMB_WIDTH_IDLE_DP = 4f;
        private static final float THUMB_WIDTH_PRESSED_DP = 2.5f;
        private static final float THUMB_HEIGHT_IDLE_DP = 30f;
        private static final float THUMB_HEIGHT_PRESSED_DP = 34f;
        private static final float THUMB_GAP_IDLE_DP = 5f;
        private static final float THUMB_GAP_PRESSED_DP = 6f;
        private static final float HALO_RADIUS_DP = 19f;
        private static final float HORIZONTAL_INSET_DP = 10f;
        private static final float DOT_RADIUS_DP = 1.75f;
        private static final long PRESS_ANIM_MS = 130L;
        private static final long SNAP_ANIM_MS = 180L;

        interface Listener {
            void onValueChanged(int newValue, boolean fromUser);

            void onValueCommitted(int committedValue);
        }

        private final GboardPatchesSettingsContract.SliderRow model;
        private final Colors colors;
        private final float density;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final Path trackPath = new Path();
        private final float[] leftRadii = new float[8];
        private final float[] rightRadii = new float[8];

        private int currentValue;
        private int dragStartValue;
        private float visualFraction;
        private float pressedProgress;
        private boolean dragging;
        private ValueAnimator pressAnimator;
        private ValueAnimator valueAnimator;
        private Listener listener;

        ExpressiveSliderView(
                Context context,
                GboardPatchesSettingsContract.SliderRow model,
                Colors colors) {
            super(context);
            this.model = model;
            this.colors = colors;
            this.density = context.getResources().getDisplayMetrics().density;
            this.currentValue = model.getValue();
            this.dragStartValue = this.currentValue;
            this.visualFraction = fractionOf(this.currentValue);
            setFocusable(true);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
            updateContentDescription();
        }

        void setListener(Listener listener) {
            this.listener = listener;
        }

        public int getValue() {
            return currentValue;
        }

        void setValueAnimated(int targetValue) {
            int snapped = model.snap(targetValue);
            this.currentValue = snapped;
            this.dragStartValue = snapped;
            updateContentDescription();
            float targetFraction = fractionOf(snapped);
            if (valueAnimator != null) {
                valueAnimator.cancel();
            }
            if (!isAttachedToWindow()) {
                visualFraction = targetFraction;
                invalidate();
                return;
            }
            valueAnimator = ValueAnimator.ofFloat(visualFraction, targetFraction);
            valueAnimator.setDuration(SNAP_ANIM_MS);
            valueAnimator.setInterpolator(new DecelerateInterpolator());
            valueAnimator.addUpdateListener(anim -> {
                visualFraction = (float) anim.getAnimatedValue();
                invalidate();
            });
            valueAnimator.start();
        }

        private float fractionOf(int value) {
            int span = model.getMax() - model.getMin();
            if (span <= 0) {
                return 0f;
            }
            float raw = (float) (value - model.getMin()) / (float) span;
            return Math.max(0f, Math.min(1f, raw));
        }

        private boolean isRtl() {
            return getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        }

        private float xForFraction(float fraction, float trackLeft, float trackRight) {
            float effective = isRtl() ? (1f - fraction) : fraction;
            return trackLeft + (trackRight - trackLeft) * effective;
        }

        private int valueForX(float touchX) {
            float inset = HORIZONTAL_INSET_DP * density;
            float usable = Math.max(1f, getWidth() - inset * 2f);
            float fraction = Math.max(0f, Math.min(1f, (touchX - inset) / usable));
            if (isRtl()) {
                fraction = 1f - fraction;
            }
            int raw = model.getMin() + Math.round(fraction * (model.getMax() - model.getMin()));
            return model.snap(raw);
        }

        @Override
        protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            if (pressAnimator != null) {
                pressAnimator.cancel();
                pressAnimator = null;
            }
            if (valueAnimator != null) {
                valueAnimator.cancel();
                valueAnimator = null;
            }
        }

        private void updateContentDescription() {
            CharSequence title = model.getTitle();
            String formatted = model.formatValue(currentValue);
            setContentDescription((title == null ? "" : title) + ", " + formatted);
        }

        private void animatePressed(boolean pressed) {
            float target = pressed ? 1f : 0f;
            if (pressAnimator != null) {
                pressAnimator.cancel();
            }
            if (!isAttachedToWindow()) {
                pressedProgress = target;
                invalidate();
                return;
            }
            pressAnimator = ValueAnimator.ofFloat(pressedProgress, target);
            pressAnimator.setDuration(PRESS_ANIM_MS);
            pressAnimator.setInterpolator(new DecelerateInterpolator());
            pressAnimator.addUpdateListener(anim -> {
                pressedProgress = (float) anim.getAnimatedValue();
                invalidate();
            });
            pressAnimator.start();
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            try {
                if (!isEnabled() || event == null) {
                    return false;
                }
                int action = event.getActionMasked();
                switch (action) {
                    case MotionEvent.ACTION_DOWN:
                        if (valueAnimator != null) {
                            valueAnimator.cancel();
                        }
                        dragging = true;
                        dragStartValue = currentValue;
                        requestParentDisallowIntercept(true);
                        animatePressed(true);
                        applyTouchX(event.getX());
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        if (!dragging) {
                            return false;
                        }
                        applyTouchX(event.getX());
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (!dragging) {
                            return false;
                        }
                        dragging = false;
                        requestParentDisallowIntercept(false);
                        animatePressed(false);
                        applyTouchX(event.getX());
                        if (currentValue != dragStartValue && listener != null) {
                            dragStartValue = currentValue;
                            listener.onValueCommitted(currentValue);
                        }
                        return true;
                    case MotionEvent.ACTION_CANCEL:
                        if (!dragging) {
                            return false;
                        }
                        dragging = false;
                        requestParentDisallowIntercept(false);
                        animatePressed(false);
                        if (currentValue != dragStartValue) {
                            currentValue = dragStartValue;
                            visualFraction = fractionOf(dragStartValue);
                            updateContentDescription();
                            if (listener != null) {
                                listener.onValueChanged(currentValue, false);
                            }
                            invalidate();
                        }
                        return true;
                    default:
                        return super.onTouchEvent(event);
                }
            } catch (Throwable ignored) {
                return false;
            }
        }

        private void applyTouchX(float touchX) {
            int next = valueForX(touchX);
            float nextFraction = fractionOf(next);
            boolean valueChanged = next != currentValue;
            currentValue = next;
            visualFraction = nextFraction;
            if (valueChanged) {
                performStepHaptic(this);
                updateContentDescription();
                sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_SELECTED);
                if (listener != null) {
                    listener.onValueChanged(currentValue, true);
                }
            }
            invalidate();
        }

        private void requestParentDisallowIntercept(boolean disallow) {
            ViewParent parent = getParent();
            if (parent != null) {
                parent.requestDisallowInterceptTouchEvent(disallow);
            }
        }

        @Override
        public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.setClassName(android.widget.SeekBar.class.getName());
            info.setRangeInfo(AccessibilityNodeInfo.RangeInfo.obtain(
                    AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_INT,
                    model.getMin(),
                    model.getMax(),
                    currentValue));
            if (isEnabled()) {
                if (currentValue < model.getMax()) {
                    info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD);
                }
                if (currentValue > model.getMin()) {
                    info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD);
                }
            }
        }

        @Override
        public boolean performAccessibilityAction(int action, Bundle arguments) {
            try {
                if (super.performAccessibilityAction(action, arguments)) {
                    return true;
                }
                if (!isEnabled()) {
                    return false;
                }
                int next = currentValue;
                if (action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD) {
                    next = model.snap(currentValue + model.getStep());
                } else if (action == AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) {
                    next = model.snap(currentValue - model.getStep());
                } else {
                    return false;
                }
                if (next != currentValue) {
                    currentValue = next;
                    dragStartValue = next;
                    visualFraction = fractionOf(next);
                    updateContentDescription();
                    invalidate();
                    if (listener != null) {
                        listener.onValueChanged(currentValue, true);
                        listener.onValueCommitted(currentValue);
                    }
                }
                return true;
            } catch (Throwable ignored) {
                return false;
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int width = getWidth();
            int height = getHeight();
            if (width <= 0 || height <= 0) {
                return;
            }
            boolean enabled = isEnabled();
            boolean rtl = isRtl();
            float inset = HORIZONTAL_INSET_DP * density;
            float trackLeft = inset;
            float trackRight = Math.max(trackLeft + 1f, width - inset);
            float centerY = height * 0.5f;
            float trackHeight = TRACK_HEIGHT_DP * density;
            float trackTop = centerY - trackHeight * 0.5f;
            float trackBottom = centerY + trackHeight * 0.5f;
            float outerRadius = TRACK_OUTER_RADIUS_DP * density;
            float innerRadius = TRACK_INNER_RADIUS_DP * density;

            float thumbX = xForFraction(visualFraction, trackLeft, trackRight);
            float thumbWidth = lerp(THUMB_WIDTH_IDLE_DP, THUMB_WIDTH_PRESSED_DP, pressedProgress)
                    * density;
            float thumbHeight = lerp(THUMB_HEIGHT_IDLE_DP, THUMB_HEIGHT_PRESSED_DP, pressedProgress)
                    * density;
            float gap = lerp(THUMB_GAP_IDLE_DP, THUMB_GAP_PRESSED_DP, pressedProgress) * density;

            int activeColor = enabled
                    ? colors.accent
                    : blendAlpha(colors.textPrimary, DISABLED_CONTENT_ALPHA);
            int inactiveColor = enabled
                    ? GboardPatchesSwitchDrawables.blend(colors.surface, colors.textSecondary, 0.20f)
                    : blendAlpha(colors.textPrimary, 0.12f);

            // Left segment of track (active in LTR, inactive in RTL).
            float leftSegRight = thumbX - (thumbWidth * 0.5f) - gap;
            if (leftSegRight > trackLeft + 1f) {
                rect.set(trackLeft, trackTop, leftSegRight, trackBottom);
                leftRadii[0] = outerRadius;
                leftRadii[1] = outerRadius;
                leftRadii[2] = innerRadius;
                leftRadii[3] = innerRadius;
                leftRadii[4] = innerRadius;
                leftRadii[5] = innerRadius;
                leftRadii[6] = outerRadius;
                leftRadii[7] = outerRadius;
                trackPath.reset();
                trackPath.addRoundRect(rect, leftRadii, Path.Direction.CW);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(rtl ? inactiveColor : activeColor);
                canvas.drawPath(trackPath, paint);

                if (rtl) {
                    float stopDotX = trackLeft + (trackHeight * 0.5f);
                    if (stopDotX < leftSegRight - DOT_RADIUS_DP * density * 2f) {
                        paint.setColor(enabled ? activeColor : blendAlpha(colors.textPrimary, 0.24f));
                        canvas.drawCircle(stopDotX, centerY, DOT_RADIUS_DP * density, paint);
                    }
                }
            }

            // Right segment of track (inactive in LTR, active in RTL).
            float rightSegLeft = thumbX + (thumbWidth * 0.5f) + gap;
            if (trackRight > rightSegLeft + 1f) {
                rect.set(rightSegLeft, trackTop, trackRight, trackBottom);
                rightRadii[0] = innerRadius;
                rightRadii[1] = innerRadius;
                rightRadii[2] = outerRadius;
                rightRadii[3] = outerRadius;
                rightRadii[4] = outerRadius;
                rightRadii[5] = outerRadius;
                rightRadii[6] = innerRadius;
                rightRadii[7] = innerRadius;
                trackPath.reset();
                trackPath.addRoundRect(rect, rightRadii, Path.Direction.CW);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(rtl ? activeColor : inactiveColor);
                canvas.drawPath(trackPath, paint);

                // Material 3 end stop indicator dot inside the end of inactive track.
                if (!rtl) {
                    float stopDotX = trackRight - (trackHeight * 0.5f);
                    if (stopDotX > rightSegLeft + DOT_RADIUS_DP * density * 2f) {
                        paint.setColor(enabled ? activeColor : blendAlpha(colors.textPrimary, 0.24f));
                        canvas.drawCircle(stopDotX, centerY, DOT_RADIUS_DP * density, paint);
                    }
                }
            }

            // Optional default-value reference tick dot inside the track.
            Integer defaultValue = model.getDefaultValue();
            if (defaultValue != null
                    && defaultValue.intValue() > model.getMin()
                    && defaultValue.intValue() < model.getMax()) {
                float defaultFraction = fractionOf(defaultValue.intValue());
                float dotX = xForFraction(defaultFraction, trackLeft, trackRight);
                float minClearance = (thumbWidth * 0.5f) + gap + (DOT_RADIUS_DP * density * 1.5f);
                if (Math.abs(dotX - thumbX) > minClearance) {
                    boolean inActive = rtl ? (dotX > thumbX) : (dotX < thumbX);
                    int dotColor;
                    if (!enabled) {
                        dotColor = blendAlpha(colors.surface, 0.55f);
                    } else if (inActive) {
                        dotColor = blendAlpha(colors.onAccent, 0.72f);
                    } else {
                        dotColor = blendAlpha(colors.accent, 0.55f);
                    }
                    paint.setColor(dotColor);
                    canvas.drawCircle(dotX, centerY, DOT_RADIUS_DP * density, paint);
                }
            }

            // Pressed state halo around handle.
            if (enabled && pressedProgress > 0.01f) {
                paint.setColor(blendAlpha(colors.accent, 0.14f * pressedProgress));
                canvas.drawCircle(thumbX, centerY, HALO_RADIUS_DP * density, paint);
            }

            // Vertical pill handle (thumb).
            rect.set(
                    thumbX - thumbWidth * 0.5f,
                    centerY - thumbHeight * 0.5f,
                    thumbX + thumbWidth * 0.5f,
                    centerY + thumbHeight * 0.5f);
            float thumbRadius = thumbWidth * 0.5f;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(activeColor);
            canvas.drawRoundRect(rect, thumbRadius, thumbRadius, paint);
        }

        private static float lerp(float a, float b, float t) {
            return a + (b - a) * t;
        }
    }
}
