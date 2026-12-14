package dev.jason.gboardpatches.extension.settings;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

/**
 * Shared Material 3 day/night UI kit for interactive searchable/filterable card pages
 * (Host APIs docs, JS examples, dictionary language catalog, language model reference,
 * backup/restore and Flag Store diff viewers).
 */
public final class GboardInteractiveCardsUi {
    public static final int DEFAULT_BATCH_SIZE = 60;

    private GboardInteractiveCardsUi() {
    }

    public static final class Palette {
        public final boolean night;
        public final int surface;
        public final int surfaceAlt;
        public final int stroke;
        public final int primaryText;
        public final int secondaryText;
        public final int accent;
        public final int accentContainer;
        public final int onAccentContainer;
        public final int codeBackground;
        public final int codeText;
        public final int ripple;
        public final int positiveBg;
        public final int positiveText;
        public final int warningBg;
        public final int warningText;
        public final int dangerBg;
        public final int dangerText;
        public final int neutralBg;
        public final int neutralText;

        private Palette(
                boolean night,
                int surface,
                int surfaceAlt,
                int stroke,
                int primaryText,
                int secondaryText,
                int accent,
                int accentContainer,
                int onAccentContainer,
                int codeBackground,
                int codeText,
                int ripple,
                int positiveBg,
                int positiveText,
                int warningBg,
                int warningText,
                int dangerBg,
                int dangerText,
                int neutralBg,
                int neutralText) {
            this.night = night;
            this.surface = surface;
            this.surfaceAlt = surfaceAlt;
            this.stroke = stroke;
            this.primaryText = primaryText;
            this.secondaryText = secondaryText;
            this.accent = accent;
            this.accentContainer = accentContainer;
            this.onAccentContainer = onAccentContainer;
            this.codeBackground = codeBackground;
            this.codeText = codeText;
            this.ripple = ripple;
            this.positiveBg = positiveBg;
            this.positiveText = positiveText;
            this.warningBg = warningBg;
            this.warningText = warningText;
            this.dangerBg = dangerBg;
            this.dangerText = dangerText;
            this.neutralBg = neutralBg;
            this.neutralText = neutralText;
        }

        public static Palette from(Context context) {
            boolean night = context != null
                    && context.getResources() != null
                    && (context.getResources().getConfiguration().uiMode
                    & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
            return forNightMode(night);
        }

        public static Palette forNightMode(boolean night) {
            if (night) {
                return new Palette(
                        true,
                        0xFF1D2126,
                        0xFF2A2E34,
                        0x24E2E2E6,
                        0xFFE2E2E6,
                        0xFFC4C6D0,
                        0xFFA8C7FA,
                        0xFF435174,
                        0xFFD6E2FF,
                        0xFF13171C,
                        0xFFE6EDF3,
                        0x26A8C7FA,
                        0xFF1E3A29,
                        0xFFA8E6BE,
                        0xFF443218,
                        0xFFFFD599,
                        0xFF4C1F1D,
                        0xFFFFDAD6,
                        0xFF2A2E34,
                        0xFFC4C6D0);
            }
            return new Palette(
                    false,
                    0xFFFFFFFF,
                    0xFFE3E7EE,
                    0x1F44474E,
                    0xFF191C20,
                    0xFF44474E,
                    0xFF0B57D0,
                    0xFFD3E3FD,
                    0xFF0842A0,
                    0xFFF3F5F8,
                    0xFF1F2328,
                    0x1A0B57D0,
                    0xFFD7F5E3,
                    0xFF146C2E,
                    0xFFFFE8C2,
                    0xFF8C4A00,
                    0xFFFFDAD6,
                    0xFF8C1D18,
                    0xFFE3E7EE,
                    0xFF44474E);
        }
    }

    public static final class FilterTab {
        public final String id;
        public final String label;

        public FilterTab(String id, String label) {
            this.id = id != null ? id : "";
            this.label = label != null ? label : "";
        }
    }

    public interface QueryListener {
        void onQueryChanged(String query);
    }

    public interface TabListener {
        void onTabSelected(String tabId);
    }

    public static LinearLayout buildSearchBar(
            Context context,
            String hint,
            String initialQuery,
            Palette palette,
            QueryListener listener) {
        LinearLayout searchBox = new LinearLayout(context);
        searchBox.setOrientation(LinearLayout.HORIZONTAL);
        searchBox.setGravity(Gravity.CENTER_VERTICAL);
        searchBox.setMinimumHeight(dp(context, 46));
        searchBox.setPadding(dp(context, 16), dp(context, 4), dp(context, 10), dp(context, 4));
        searchBox.setBackground(roundedBox(
                palette.surface, palette.stroke, dp(context, 1), dp(context, 999)));

        EditText searchInput = new EditText(context);
        searchInput.setBackground(null);
        searchInput.setSingleLine(true);
        searchInput.setHint(hint);
        searchInput.setHintTextColor(palette.secondaryText);
        searchInput.setTextColor(palette.primaryText);
        searchInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        if (!TextUtils.isEmpty(initialQuery)) {
            searchInput.setText(initialQuery);
            searchInput.setSelection(initialQuery.length());
        }
        searchBox.addView(searchInput, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView clearButton = new TextView(context);
        clearButton.setText("\u2715");
        clearButton.setTextColor(palette.secondaryText);
        clearButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        clearButton.setGravity(Gravity.CENTER);
        clearButton.setPadding(dp(context, 8), dp(context, 6), dp(context, 8), dp(context, 6));
        clearButton.setVisibility(TextUtils.isEmpty(initialQuery) ? View.GONE : View.VISIBLE);
        clearButton.setOnClickListener(v -> searchInput.setText(""));
        searchBox.addView(clearButton, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        searchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                String value = s != null ? s.toString() : "";
                clearButton.setVisibility(value.isEmpty() ? View.GONE : View.VISIBLE);
                if (listener != null) {
                    listener.onQueryChanged(value);
                }
            }
        });
        return searchBox;
    }

    public static HorizontalScrollView createChipScrollView(Context context) {
        HorizontalScrollView scroll = new HorizontalScrollView(context);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setHorizontalFadingEdgeEnabled(true);
        scroll.setFadingEdgeLength(dp(context, 16));
        scroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        scroll.setClipToPadding(true);
        scroll.setClipChildren(true);
        return scroll;
    }

    public static void populateFilterChips(
            Context context,
            HorizontalScrollView chipsScroll,
            LinearLayout chipsRow,
            List<FilterTab> tabs,
            String selectedId,
            Palette palette,
            TabListener listener) {
        chipsRow.removeAllViews();
        View activeChip = null;
        for (int index = 0; index < tabs.size(); index++) {
            FilterTab tab = tabs.get(index);
            boolean active = tab.id.equals(selectedId);
            TextView chip = new TextView(context);
            chip.setText(tab.label);
            chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
            chip.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            chip.setSingleLine(true);
            chip.setGravity(Gravity.CENTER);
            chip.setTextColor(active ? palette.onAccentContainer : palette.secondaryText);
            chip.setPadding(dp(context, 14), dp(context, 8), dp(context, 14), dp(context, 8));
            chip.setBackground(rippleBox(
                    active ? palette.accentContainer : palette.surface,
                    active ? Color.TRANSPARENT : palette.stroke,
                    active ? 0 : dp(context, 1),
                    dp(context, 999),
                    palette.ripple));
            chip.setOnClickListener(view -> {
                if (!tab.id.equals(selectedId)) {
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                    if (listener != null) {
                        listener.onTabSelected(tab.id);
                    }
                }
            });
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (index > 0) {
                params.setMarginStart(dp(context, 8));
            }
            chipsRow.addView(chip, params);
            if (active) {
                activeChip = chip;
            }
        }
        if (chipsScroll != null && activeChip != null) {
            final View target = activeChip;
            chipsScroll.post(() -> centerChildInScroll(chipsScroll, chipsRow, target));
        }
    }

    private static void centerChildInScroll(
            HorizontalScrollView scroll, LinearLayout row, View child) {
        int viewportWidth = scroll.getWidth();
        int contentWidth = row.getWidth();
        if (viewportWidth <= 0 || contentWidth <= viewportWidth) {
            return;
        }
        int childCenter = child.getLeft() + (child.getWidth() / 2);
        int targetX = childCenter - (viewportWidth / 2);
        int maxScroll = Math.max(0, contentWidth - viewportWidth);
        int clamped = Math.max(0, Math.min(targetX, maxScroll));
        scroll.smoothScrollTo(clamped, 0);
    }

    public static TextView buildCountCaption(Context context, Palette palette) {
        TextView countLabel = new TextView(context);
        countLabel.setTextColor(palette.secondaryText);
        countLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        return countLabel;
    }

    public static LinearLayout buildCard(Context context, Palette palette) {
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(roundedBox(
                palette.surface, palette.stroke, dp(context, 1), dp(context, 18)));
        card.setPadding(dp(context, 16), dp(context, 14), dp(context, 16), dp(context, 14));
        return card;
    }

    public static TextView buildBadge(
            Context context,
            String text,
            int bgColor,
            int textColor,
            boolean monospace) {
        TextView badge = new TextView(context);
        badge.setText(text);
        if (monospace) {
            badge.setTypeface(Typeface.MONOSPACE);
        } else {
            badge.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        }
        badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        badge.setTextColor(textColor);
        badge.setSingleLine(true);
        badge.setPadding(dp(context, 8), dp(context, 3), dp(context, 8), dp(context, 3));
        badge.setBackground(roundedBox(bgColor, Color.TRANSPARENT, 0, dp(context, 999)));
        return badge;
    }

    public static HorizontalScrollView buildCodeBlock(
            Context context,
            String code,
            Palette palette,
            TextView[] outTextView) {
        HorizontalScrollView codeScroll = new HorizontalScrollView(context);
        codeScroll.setHorizontalScrollBarEnabled(true);
        codeScroll.setClipToPadding(true);
        codeScroll.setBackground(roundedBox(
                palette.codeBackground, palette.stroke, dp(context, 1), dp(context, 10)));
        codeScroll.setPadding(dp(context, 12), dp(context, 10), dp(context, 12), dp(context, 10));

        TextView codeView = new TextView(context);
        codeView.setText(code != null ? code : "");
        codeView.setTypeface(Typeface.MONOSPACE);
        codeView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        codeView.setTextColor(palette.codeText);
        codeView.setHorizontallyScrolling(true);
        codeView.setTextIsSelectable(true);
        codeScroll.addView(codeView, new HorizontalScrollView.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        if (outTextView != null && outTextView.length > 0) {
            outTextView[0] = codeView;
        }
        return codeScroll;
    }

    public static TextView buildActionPill(
            Context context,
            String text,
            boolean primary,
            Palette palette) {
        TextView pill = new TextView(context);
        pill.setText(text);
        pill.setGravity(Gravity.CENTER);
        pill.setSingleLine(true);
        pill.setEllipsize(TextUtils.TruncateAt.END);
        pill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        pill.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        pill.setPadding(dp(context, 14), dp(context, 8), dp(context, 14), dp(context, 8));
        pill.setClickable(true);
        if (primary) {
            pill.setTextColor(palette.onAccentContainer);
            pill.setBackground(rippleBox(
                    palette.accentContainer, Color.TRANSPARENT, 0, dp(context, 999),
                    palette.ripple));
        } else {
            pill.setTextColor(palette.primaryText);
            pill.setBackground(rippleBox(
                    palette.surface, palette.stroke, dp(context, 1), dp(context, 999),
                    palette.ripple));
        }
        return pill;
    }

    public static TextView buildShowMorePill(
            Context context,
            String label,
            Palette palette,
            Runnable onClick) {
        TextView pill = buildActionPill(context, label, true, palette);
        pill.setMinimumHeight(dp(context, 42));
        pill.setOnClickListener(view -> {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            if (onClick != null) {
                onClick.run();
            }
        });
        return pill;
    }

    public static TextView buildEmptyState(Context context, String message, Palette palette) {
        TextView empty = new TextView(context);
        empty.setText(message);
        empty.setTextColor(palette.secondaryText);
        empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        empty.setGravity(Gravity.CENTER);
        empty.setPadding(dp(context, 16), dp(context, 28), dp(context, 16), dp(context, 28));
        return empty;
    }

    public static void copyToClipboard(
            Context context,
            String label,
            String content,
            String copiedMessage,
            String unavailableMessage) {
        if (context == null) {
            return;
        }
        ClipboardManager cm = context.getSystemService(ClipboardManager.class);
        if (cm != null) {
            try {
                cm.setPrimaryClip(ClipData.newPlainText(
                        label != null ? label : "", content != null ? content : ""));
                if (!TextUtils.isEmpty(copiedMessage)) {
                    Toast.makeText(context, copiedMessage, Toast.LENGTH_SHORT).show();
                }
            } catch (RuntimeException ignored) {
                if (!TextUtils.isEmpty(unavailableMessage)) {
                    Toast.makeText(context, unavailableMessage, Toast.LENGTH_SHORT).show();
                }
            }
        } else if (!TextUtils.isEmpty(unavailableMessage)) {
            Toast.makeText(context, unavailableMessage, Toast.LENGTH_SHORT).show();
        }
    }

    public static Drawable roundedBox(int fillColor, int strokeColor,
            int strokeWidthPx, int radiusPx) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setColor(fillColor);
        drawable.setCornerRadius(radiusPx);
        if (strokeWidthPx > 0 && strokeColor != Color.TRANSPARENT) {
            drawable.setStroke(strokeWidthPx, strokeColor);
        }
        return drawable;
    }

    public static Drawable rippleBox(int fillColor, int strokeColor,
            int strokeWidthPx, int radiusPx, int rippleColor) {
        Drawable content = roundedBox(fillColor, strokeColor, strokeWidthPx, radiusPx);
        GradientDrawable mask = new GradientDrawable();
        mask.setShape(GradientDrawable.RECTANGLE);
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(radiusPx);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask);
    }

    public static int dp(Context context, int value) {
        float density = context != null && context.getResources() != null
                ? context.getResources().getDisplayMetrics().density : 1f;
        return Math.round(value * density);
    }
}
