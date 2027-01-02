package dev.jason.gboardpatches.extension.customsymbols;

import static dev.jason.gboardpatches.extension.customsymbols.GboardCustomSymbolsSettingsFeature.guard;
import static dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi.rippleBox;
import static dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi.roundedBox;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.InputType;
import android.text.SpannableString;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

import dev.jason.gboardpatches.extension.R;
import dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi;
import dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi.Palette;
import dev.jason.gboardpatches.extension.settings.GboardPatchesIcons;
import dev.jason.gboardpatches.extension.settings.GboardSettingsText;

/** Views and local input state for one group or symbol dialog. */
final class GboardCustomSymbolsEditor {
    private final Context context;
    private final Palette colors;
    final LinearLayout body;

    GboardCustomSymbolsEditor(Context context) {
        this.context = context;
        colors = Palette.from(context);
        body = new LinearLayout(context);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(18), dp(10), dp(18), dp(8));
    }

    private int dp(int n) { return GboardInteractiveCardsUi.dp(context, n); }
    private String text(int id) { return GboardSettingsText.get(context, id); }

    private TextView caption(LinearLayout parent, String title) {
        var view = new TextView(context);
        view.setTextSize(14);
        view.setTextColor(colors.secondaryText);
        view.setText(title);
        parent.addView(view);
        return view;
    }

    private LinearLayout card() {
        var card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(roundedBox(colors.surfaceAlt, 0, 0, dp(16)));
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        spaced(card);
        return card;
    }

    private void spaced(View view) {
        var params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(12);
        body.addView(view, params);
    }

    EditText field(LinearLayout parent, int title, String initial) {
        var caption = caption(parent, text(title));
        var input = new EditText(context);
        input.setId(View.generateViewId());
        caption.setLabelFor(input.getId());
        caption.setTag(input.getId());
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setSingleLine();
        input.setText(initial);
        parent.addView(input);
        return input;
    }

    private static void watch(EditText input, Runnable update) {
        input.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            public void onTextChanged(CharSequence s, int start, int before, int count) {}
            public void afterTextChanged(Editable s) { guard(update); }
        });
    }

    private Button button() {
        var button = new Button(context, null, android.R.attr.borderlessButtonStyle);
        button.setAllCaps(false);
        button.setMinHeight(dp(48));
        button.setTextSize(15);
        button.setTextColor(colors.primaryText);
        return button;
    }

    private void chevron(Button button) {
        var icon = GboardPatchesIcons.create(GboardPatchesIcons.CHEVRON_RIGHT,
                colors.secondaryText, context.getResources().getDisplayMetrics().density);
        button.setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, icon, null);
        button.setCompoundDrawablePadding(dp(6));
        button.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
    }

    Button singleEntry() {
        var add = button();
        String title = text(R.string.gboard_patches_symbols_add);
        var lines = new SpannableString(title + "\n" + text(R.string.gboard_patches_symbols_add_hint));
        lines.setSpan(new StyleSpan(Typeface.BOLD), 0, title.length(), 0);
        lines.setSpan(new RelativeSizeSpan(.86f), title.length() + 1, lines.length(), 0);
        lines.setSpan(new ForegroundColorSpan(colors.secondaryText), title.length() + 1, lines.length(), 0);
        add.setText(lines);
        add.setSingleLine(false);
        add.setTypeface(Typeface.DEFAULT, Typeface.NORMAL);
        add.setLineSpacing(dp(3), 1);
        chevron(add);
        var plus = context.getDrawable(android.R.drawable.ic_input_add);
        if (plus != null) {
            plus.mutate().setTint(colors.accent);
            plus.setBounds(0, 0, dp(22), dp(22));
            add.setCompoundDrawablesRelative(plus, null, add.getCompoundDrawablesRelative()[2], null);
        }
        add.setCompoundDrawablePadding(dp(10));
        add.setBackground(rippleBox(colors.surfaceAlt, 0, 0, dp(16), colors.ripple));
        add.setPaddingRelative(dp(14), dp(14), dp(10), dp(14));
        spaced(add);
        return add;
    }

    void listTitle(LinearLayout rows) {
        var title = caption(rows, text(R.string.gboard_patches_symbols_added)
                + "   ·   " + text(R.string.gboard_patches_symbols_tap_edit));
        title.setTextColor(colors.accent);
        title.setPadding(0, dp(18), 0, dp(6));
    }

    Button item(LinearLayout rows, String value, String display) {
        var row = button();
        String codes = GboardCustomSymbolsConfig.codePoints(value);
        var line = new SpannableString(display + "     " + codes);
        line.setSpan(new ForegroundColorSpan(colors.secondaryText), display.length(), line.length(), 0);
        line.setSpan(new RelativeSizeSpan(.87f), display.length(), line.length(), 0);
        row.setText(line);
        row.setSingleLine();
        row.setEllipsize(TextUtils.TruncateAt.END);
        chevron(row);
        rows.addView(row);
        return row;
    }

    final class Batch {
        private final List<String> values;
        private final EditText input;
        private final Button append;
        private List<String> additions = List.of();

        Batch(List<String> values) {
            this.values = values;
            var area = card();
            input = field(area, R.string.gboard_patches_symbols_batch, "");
            input.setHint("≤ ≥ ≈ ±");
            input.setSingleLine(false);
            input.setMaxLines(4);
            input.setGravity(Gravity.START | Gravity.TOP);
            var actions = new LinearLayout(context);
            actions.setGravity(Gravity.CENTER_VERTICAL);
            area.addView(actions);
            var hint = caption(actions, text(R.string.gboard_patches_symbols_separate));
            hint.setTextSize(13);
            hint.setPaddingRelative(0, 0, dp(6), 0);
            hint.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
            append = button();
            append.setBackground(rippleBox(colors.accentContainer, 0, 0, dp(24), colors.ripple));
            append.setTextColor(colors.onAccentContainer);
            append.setPadding(dp(9), dp(6), dp(9), dp(6));
            append.setSingleLine(false);
            actions.addView(append, new LinearLayout.LayoutParams(0, -2, 1.25f));
            watch(input, this::update);
        }

        void onAppend(Runnable action) { append.setOnClickListener(v -> guard(action)); }

        private boolean canApply() {
            return additions != null && values.size() + additions.size() <= GboardCustomSymbolsConfig.MAX_ITEMS;
        }

        void update() {
            additions = null;
            try {
                String raw = input.getText().toString();
                var pending = new ArrayList<String>();
                if (!raw.isBlank()) {
                    pending.addAll(GboardCustomSymbolsConfig.tokens(raw));
                    pending.removeAll(values);
                }
                additions = pending;
            } catch (IllegalArgumentException invalid) {
                additions = null;
            }
            boolean invalid = !canApply();
            int count = invalid ? 0 : additions.size();
            append.setEnabled(count > 0);
            append.setAlpha(count > 0 ? 1f : .48f);
            append.setText(GboardSettingsText.quantity(context, R.plurals.gboard_patches_symbols_add_count, count));
            input.setError(invalid ? text(R.string.gboard_patches_symbols_invalid) : null);
        }

        boolean apply() {
            if (input.length() == 0) return true;
            if (!canApply()) {
                input.requestFocus();
                input.setError(text(R.string.gboard_patches_symbols_invalid));
                return false;
            }
            values.addAll(additions);
            input.setText("");
            return true;
        }
    }

    private RadioButton segment(RadioGroup modes, int title) {
        var choice = new RadioButton(context);
        choice.setId(View.generateViewId());
        choice.setButtonDrawable(null);
        choice.setText(text(title));
        choice.setContentDescription(text(title));
        choice.setTextSize(14);
        choice.setGravity(Gravity.CENTER);
        choice.setPadding(dp(5), dp(5), dp(5), dp(5));
        choice.setMinHeight(dp(48));
        modes.addView(choice, new RadioGroup.LayoutParams(0, -1, 1));
        return choice;
    }

    private void styleMode(RadioButton choice) {
        boolean selected = choice.isChecked();
        choice.setText(choice.getContentDescription() + (selected ? "  ✓" : ""));
        choice.setTypeface(Typeface.DEFAULT, selected ? Typeface.BOLD : Typeface.NORMAL);
        choice.setTextColor(selected ? colors.onAccentContainer : colors.primaryText);
        choice.setBackground(rippleBox(selected ? colors.accentContainer : Color.TRANSPARENT,
                0, 0, dp(26), colors.ripple));
    }

    final class Symbol {
        final EditText input;
        final EditText label;
        private final RadioButton unicode;
        private String inactive;
        private boolean switching;

        Symbol(GboardCustomSymbolsConfig draft, String original) {
            caption(body, text(R.string.gboard_patches_symbols_mode));
            var modes = new RadioGroup(context);
            modes.setOrientation(LinearLayout.HORIZONTAL);
            modes.setBackground(roundedBox(Color.TRANSPARENT, colors.secondaryText, dp(1), dp(26)));
            modes.setPadding(dp(2), dp(2), dp(2), dp(2));
            spaced(modes);
            RadioButton direct = segment(modes, R.string.gboard_patches_symbols_direct);
            unicode = segment(modes, R.string.gboard_patches_symbols_unicode);
            direct.setChecked(true);
            styleMode(direct);
            styleMode(unicode);

            var fields = new LinearLayout(context);
            fields.setOrientation(LinearLayout.VERTICAL);
            spaced(fields);
            input = field(fields, R.string.gboard_patches_top_row_editor_commit_label, original);
            TextView inputCaption = fields.findViewWithTag(input.getId());
            label = field(fields, R.string.gboard_patches_symbols_display_name, draft.label(original));
            caption(body, text(R.string.gboard_patches_symbols_label_hint)).setTextSize(13);

            var preview = card();
            caption(preview, text(R.string.gboard_patches_symbols_preview)).setTextColor(colors.accent);
            var line = new LinearLayout(context);
            line.setGravity(Gravity.CENTER_VERTICAL);
            line.setPadding(0, dp(8), 0, 0);
            preview.addView(line);
            var key = caption(line, "");
            key.setLayoutParams(new LinearLayout.LayoutParams(dp(74), dp(54)));
            key.setGravity(Gravity.CENTER);
            key.setSingleLine();
            key.setTextColor(colors.primaryText);
            key.setAutoSizeTextTypeUniformWithConfiguration(9, 20, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
            key.setBackground(roundedBox(colors.neutralBg, colors.stroke, dp(1), dp(10)));
            var detail = new LinearLayout(context);
            detail.setOrientation(LinearLayout.VERTICAL);
            detail.setPaddingRelative(dp(12), 0, 0, 0);
            line.addView(detail);
            caption(detail, text(R.string.gboard_patches_symbols_inserts)).setTextSize(13);
            var output = caption(detail, "");
            output.setTextColor(colors.primaryText);
            output.setTextIsSelectable(true);

            Runnable update = () -> {
                String value = value();
                String fallback = value == null ? "" : value.equals(original)
                        ? GboardCustomSymbolsConfig.defaultDisplay(value) : draft.display(value);
                label.setHint(fallback);
                String name = title();
                key.setText(value == null || name.length() > 32 ? "—" : name.isEmpty() ? fallback : name);
                output.setText(value == null ? "—" : describe(value));
            };
            watch(input, update);
            watch(label, update);
            // Both modes own their text. Never parse a literal "U+200B" on the user's behalf.
            inactive = original.codePointCount(0, original.length()) == 1
                    ? GboardCustomSymbolsConfig.codePoints(original) : "";
            modes.setOnCheckedChangeListener((group, id) -> guard(() -> {
                // A detached input can fail halfway through swapping the two drafts.
                // Never interpret the old text using the newly selected mode.
                if (switching) return;
                switching = true;
                styleMode(direct);
                styleMode(unicode);
                inputCaption.setText(text(unicode.isChecked() ? R.string.gboard_patches_symbols_unicode
                        : R.string.gboard_patches_top_row_editor_commit_label));
                input.setHint(unicode.isChecked() ? "U+200B" : "");
                String previous = input.getText().toString();
                input.setError(null);
                input.setText(inactive);
                inactive = previous;
                input.setSelection(input.length());
                switching = false;
                update.run();
            }));
            update.run();
        }

        String title() { return label.getText().toString().trim(); }

        String value() {
            if (switching) return null;
            String value = input.getText().toString();
            if (unicode.isChecked()) {
                String code = value.trim();
                if (!code.matches("(?i)(U\\+)?[0-9a-f]{1,6}")) return null;
                int point = Integer.parseInt(code.substring(code.indexOf('+') + 1), 16);
                if (!Character.isValidCodePoint(point)) return null;
                value = new String(Character.toChars(point));
            }
            return GboardCustomSymbolsConfig.validSymbol(value) ? value : null;
        }
    }

    private String describe(String value) {
        String name = switch (value) {
            case "\u00a0" -> text(R.string.gboard_patches_symbols_nbsp);
            case "\u200b" -> text(R.string.gboard_patches_symbols_zwsp);
            case "\u200e" -> text(R.string.gboard_patches_symbols_lrm);
            case "\u200f" -> text(R.string.gboard_patches_symbols_rlm);
            default -> GboardCustomSymbolsConfig.defaultDisplay(value);
        };
        String codes = GboardCustomSymbolsConfig.codePoints(value);
        return name.equals(codes) ? codes : name + "\n" + codes;
    }
}
