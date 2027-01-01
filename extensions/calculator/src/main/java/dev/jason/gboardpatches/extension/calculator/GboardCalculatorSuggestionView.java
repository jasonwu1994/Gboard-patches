package dev.jason.gboardpatches.extension.calculator;

import dev.jason.gboardpatches.extension.floatingpanel.GboardFloatingKeyboard;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Owns calculator suggestion placement and rendering. */
final class GboardCalculatorSuggestionView {
    static final String SUGGESTION_TAG = "gboard-patches-calculator-suggestion";
    private static final int SUGGESTION_HEIGHT_DP = 44;

    private static final int SURFACE_VERTICAL_INSET_DP = 2;
    private static final int SURFACE_CORNER_RADIUS_DP = 10;

    private GboardCalculatorSuggestionView() {
    }

    interface Actions {
        void accept(boolean insertEquation);

        void copy();

        void dismiss();

        void refreshPlacement();
    }

    static Placement resolvePlacement(View inputView) {
        if (!(inputView instanceof FrameLayout host)) {
            return null;
        }
        ViewGroup keys = GboardFloatingKeyboard.findKeys(GboardFloatingKeyboard.windowContent(host));
        if (keys != null) {
            View header = GboardFloatingKeyboard.header(keys);
            return header == null || !header.isShown() ? null
                    : new Placement(host, header, 0, header.getWidth());
        }
        int top = new PanelSearch(host).topMargin();
        Context context = host.getContext();
        int width = host.getWidth() - dp(context, 96);
        return top < 0 || width < GboardCalculatorRowLayout.minimumWidth(dp(context, 44), dp(context, 4))
                ? null : new Placement(host, null, top, width);
    }

    static Handle show(Placement placement,
            GboardCalculatorSuggestion.Candidate candidate, Actions actions) {
        FrameLayout host = placement.host;
        Context context = host.getContext();
        Palette palette = Palette.from(context);
        LinearLayout root = new LinearLayout(context);
        root.setTag(SUGGESTION_TAG);
        root.setOrientation(LinearLayout.HORIZONTAL);
        root.setGravity(Gravity.CENTER);
        root.setOutlineProvider(null);
        root.setElevation(dp(context, placement.header == null ? 24 : 12));
        Handle handle = new Handle(placement, root, actions);
        int gap = dp(context, 4);
        int buttonWidth = dp(context, 44);

        HorizontalScrollView equation = equationSuggestion(
                context, palette, candidate, handle);
        LinearLayout.LayoutParams equationParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        equationParams.setMarginEnd(gap);
        root.addView(equation, equationParams);

        TextView result = resultSuggestion(context, palette, candidate, handle);
        // Let long answers take space from the scrollable equation, keeping both tappable.
        int preferred = (int) Math.ceil(result.getPaint().measureText(candidate.getResult()))
                + result.getPaddingLeft() + result.getPaddingRight();
        int resultWidth = placement.header == null ? GboardCalculatorRowLayout.answerWidth(
                placement.width, buttonWidth, gap, preferred) : buttonWidth;
        LinearLayout.LayoutParams resultParams = new LinearLayout.LayoutParams(
                resultWidth, ViewGroup.LayoutParams.MATCH_PARENT);
        resultParams.setMarginStart(gap);
        root.addView(result, resultParams);

        ImageButton close = new CloseButton(context, palette);
        close.setContentDescription(GboardCalculatorText.dismiss());
        close.setOnClickListener(clicked -> handle.dismiss());
        LinearLayout.LayoutParams closeParams = new LinearLayout.LayoutParams(
                buttonWidth, ViewGroup.LayoutParams.MATCH_PARENT);
        closeParams.setMarginStart(gap);
        root.addView(close, closeParams);

        removeFrom(placement.overlayHost);
        try {
            if (placement.header != null) {
                GboardCalculatorRowLayout.mount(placement.overlayHost, root, placement.header, result,
                        buttonWidth, gap, dp(context, 48), preferred);
            } else {
                FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                        placement.width, dp(context, SUGGESTION_HEIGHT_DP));
                params.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
                params.topMargin = placement.topMargin;
                host.addView(root, params);
                root.bringToFront();
            }
            GboardCalculatorRowLayout.observeMode(host, root, placement.header,
                    () -> new PanelSearch(host).topMargin() >= 0, actions::refreshPlacement);
            return handle;
        } catch (Throwable failure) {
            handle.close();
            throw failure;
        }
    }

    static void removeFrom(FrameLayout host) {
        if (host == null) {
            return;
        }
        for (int index = host.getChildCount() - 1; index >= 0; index--) {
            View child = host.getChildAt(index);
            if (child != null && SUGGESTION_TAG.equals(child.getTag())) {
                host.removeViewAt(index);
            }
        }
    }

    private static HorizontalScrollView equationSuggestion(Context context, Palette palette,
            GboardCalculatorSuggestion.Candidate candidate, Handle handle) {
        HorizontalScrollView scroll = new HorizontalScrollView(context);
        scroll.setFillViewport(true);
        // A running initial scroll would consume the first tap.
        scroll.setSmoothScrollingEnabled(false);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        styleSuggestion(scroll, context, palette);
        scroll.setContentDescription(GboardCalculatorText.localized(
                "算式 " + candidate.getEquation() + "，可左右捲動，點擊輸入完整算式，長按複製答案",
                "Equation " + candidate.getEquation()
                        + ", scroll horizontally, tap to enter the complete equation, long press to copy the answer"));
        bindSuggestionActions(scroll, handle, true);

        TextView label = label(context, candidate.getEquation(), 17f, palette.primaryText);
        label.setGravity(Gravity.CENTER);
        label.setSingleLine(true);
        label.setPadding(dp(context, 14), 0, dp(context, 14), 0);
        bindSuggestionActions(label, handle, true);
        FrameLayout.LayoutParams labelParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT);
        scroll.addView(label, labelParams);
        scroll.post(() -> GboardCalculatorSafety.run(
                () -> scroll.fullScroll(View.FOCUS_RIGHT)));
        return scroll;
    }

    private static TextView resultSuggestion(Context context, Palette palette,
            GboardCalculatorSuggestion.Candidate candidate, Handle handle) {
        TextView result = label(context, candidate.getResult(), 18f, palette.primaryText);
        result.setGravity(Gravity.CENTER);
        result.setMaxLines(1);
        result.setHorizontallyScrolling(false);
        result.setPadding(dp(context, 4), 0, dp(context, 4), 0);
        result.setAutoSizeTextTypeUniformWithConfiguration(
                10, 18, 1, TypedValue.COMPLEX_UNIT_SP);
        styleSuggestion(result, context, palette);
        result.setContentDescription(GboardCalculatorText.localized(
                "答案 " + candidate.getResult() + "，點擊輸入答案，長按複製",
                "Answer " + candidate.getResult() + ", tap to enter the answer, long press to copy"));
        bindSuggestionActions(result, handle, false);
        return result;
    }

    private static void bindSuggestionActions(View view, Handle handle,
            boolean insertEquation) {
        view.setOnClickListener(clicked -> handle.accept(insertEquation));
        view.setOnLongClickListener(longClicked -> {
            handle.copy();
            return true;
        });
    }

    private static void styleSuggestion(View view, Context context, Palette palette) {
        int inset = dp(context, SURFACE_VERTICAL_INSET_DP);
        int left = view.getPaddingLeft();
        int right = view.getPaddingRight();
        view.setBackground(new InsetDrawable(
                rounded(palette.surface, dp(context, SURFACE_CORNER_RADIUS_DP)), 0, inset, 0, inset));
        // InsetDrawable reports padding. Keep the full height for text and touch.
        view.setPadding(left, 0, right, 0);
        view.setClickable(true);
        view.setFocusable(true);
    }

    /** One coordinate buffer and one set of bounds for the whole view tree. */
    private static final class PanelSearch {
        private final FrameLayout host;
        private final int[] location = new int[2];
        private final int hostTop;
        private final int minimumTop;
        private final int minimumBottom;
        private final int minimumWidth;
        private final int minimumHeight;
        private int bestTop = Integer.MAX_VALUE;

        PanelSearch(FrameLayout host) {
            this.host = host;
            host.getLocationOnScreen(location);
            hostTop = location[1];
            minimumTop = hostTop + host.getHeight() / 3;
            minimumBottom = hostTop + host.getHeight() - dp(host.getContext(), 48);
            minimumWidth = Math.round(host.getWidth() * 0.85f);
            minimumHeight = dp(host.getContext(), 160);
        }

        int topMargin() {
            visit(host, 0);
            return bestTop == Integer.MAX_VALUE ? -1 : bestTop - hostTop;
        }

        private void visit(View view, int depth) {
            if (depth > 16 || view == null || view.getVisibility() != View.VISIBLE
                    || !view.isAttachedToWindow()) return;
            if (view != host && view.getWidth() >= minimumWidth && view.getHeight() >= minimumHeight) {
                view.getLocationOnScreen(location);
                if (location[1] >= minimumTop && location[1] + view.getHeight() >= minimumBottom) {
                    bestTop = Math.min(bestTop, location[1]);
                }
            }
            if (view instanceof ViewGroup group) {
                for (int i = 0; i < group.getChildCount(); i++) {
                    visit(group.getChildAt(i), depth + 1);
                }
            }
        }
    }

    private static TextView label(Context context, String value, float sizeSp, int color) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        view.setTextColor(color);
        view.setTypeface(Typeface.DEFAULT);
        view.setSingleLine(false);
        return view;
    }

    private static GradientDrawable rounded(int color, int radiusPx) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(color);
        background.setCornerRadius(radiusPx);
        return background;
    }

    private static int dp(Context context, int value) {
        float density = context != null
                ? context.getResources().getDisplayMetrics().density : 1f;
        return Math.max(1, Math.round(value * density));
    }

    static final class Placement {
        private final FrameLayout host;
        private final int topMargin;
        private final int width;

        private final View header;
        private final FrameLayout overlayHost;

        private Placement(FrameLayout host, View header, int topMargin, int width) {
            this.host = host;
            this.header = header;
            this.overlayHost = GboardFloatingKeyboard.overlayHost(host, header);
            this.topMargin = topMargin;
            this.width = width;
        }

        FrameLayout host() {
            return host;
        }
    }

    static final class Handle {
        private final Placement placement;
        private final LinearLayout root;
        private final Actions actions;

        private Handle(Placement placement, LinearLayout root, Actions actions) {
            this.placement = placement;
            this.root = root;
            this.actions = actions;
        }

        private void accept(boolean insertEquation) {
            GboardCalculatorSafety.run(() -> {
                if (attached()) actions.accept(insertEquation);
            });
        }

        private void copy() {
            GboardCalculatorSafety.run(() -> {
                if (attached()) actions.copy();
            });
        }

        private void dismiss() {
            GboardCalculatorSafety.run(() -> {
                if (attached()) actions.dismiss();
            });
        }

        private boolean attached() {
            return root.getParent() == placement.overlayHost && root.isAttachedToWindow()
                    && root.getVisibility() == View.VISIBLE && root.getLayoutParams().width > 0;
        }

        boolean matches(Placement next) {
            return attached() && placement.host == next.host && placement.header == next.header
                    && placement.overlayHost == next.overlayHost && placement.width == next.width
                    && placement.topMargin == next.topMargin;
        }

        void close() {
            GboardFloatingKeyboard.removeOverlay(root);
        }
    }

    private static final class CloseButton extends ImageButton {
        private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int radius;

        CloseButton(Context context, Palette palette) {
            super(context);
            styleSuggestion(this, context, palette);
            stroke.setColor(palette.secondaryText);
            stroke.setStrokeWidth(dp(context, 2));
            stroke.setStrokeCap(Paint.Cap.ROUND);
            radius = dp(context, 8);
        }

        @Override protected void onDraw(Canvas canvas) {
            try {
                float x = getWidth() / 2f;
                float y = getHeight() / 2f;
                canvas.drawLine(x - radius, y - radius, x + radius, y + radius, stroke);
                canvas.drawLine(x - radius, y + radius, x + radius, y - radius, stroke);
            } catch (Throwable ignored) {
                // A detached surface must not interrupt keyboard drawing.
            }
        }
    }

    private static final class Palette {
        private final int surface;
        private final int primaryText;
        private final int secondaryText;

        private Palette(int surface, int primaryText, int secondaryText) {
            this.secondaryText = secondaryText;
            this.surface = surface;
            this.primaryText = primaryText;
        }

        private static Palette from(Context context) {
            boolean dark = context != null && (context.getResources().getConfiguration().uiMode
                    & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
            return dark
                    ? new Palette(0xff303134, Color.WHITE, 0xffbdc1c6)
                    : new Palette(0xfff1f3f4, 0xff202124, 0xff5f6368);
        }
    }
}
