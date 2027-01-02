package dev.jason.gboardpatches.extension.toprowswipe;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
import static dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi.rippleBox;
import static dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi.roundedBox;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.text.InputType;
import android.text.method.KeyListener;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import java.util.List;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.Consumer;

import dev.jason.gboardpatches.extension.R;
import dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi;
import dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi.Palette;
import dev.jason.gboardpatches.extension.settings.GboardPatchesIcons;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract.*;
import dev.jason.gboardpatches.extension.settings.GboardSettingsText;
import dev.jason.gboardpatches.extension.toprowswipe.QuickJsGlobals.Script;

/** A draft belongs to its navigation entry, including when returning from settings search. */
final class QuickJsGlobalEditor implements Feature, BackHandler {
    private final Activity activity;
    private final Script original;
    private final String id;
    private final String title;
    private final Consumer<Script> onSave;
    private final BiFunction<Script, String, QuickJsTestReport> evaluate;
    private final Palette colors;
    private final QuickJsSyntaxCheck.Compiler compiler;
    private boolean leaving;
    private boolean locked;
    private EditText name;
    private Switch enabled;
    private EditText code;
    private EditText testBody;
    private Button test;
    private TextView result;
    private QuickJsTestReport report;
    private LinearLayout toolsRow;

    QuickJsGlobalEditor(Activity activity, Script original, Consumer<Script> onSave,
            BiFunction<Script, String, QuickJsTestReport> evaluate, QuickJsSyntaxCheck.Compiler compiler) {
        this.compiler = compiler;
        this.activity = activity;
        this.original = original;
        this.onSave = onSave;
        this.evaluate = evaluate;
        colors = Palette.from(activity);
        id = original == null ? UUID.randomUUID().toString() : original.id;
        title = text(original == null ? R.string.gboard_patches_top_row_global_add
                : R.string.gboard_patches_top_row_global_edit);
        locked = original != null;
    }

    @Override public String getEntryTitle() { return title; }
    @Override public String getEntrySummary() { return ""; }
    @Override public boolean keepPrimaryActionAboveKeyboard() { return true; }

    @Override
    public Screen buildScreen(FeatureHost host) {
        Section form = new Section(null, null, SectionStyle.FULL_BLEED,
                List.of(new CustomViewRow(ignored -> buildForm())));
        return new Screen(title, null, title, null, List.of(), List.of(form),
                RefreshPolicy.none(), PanelStyle.FLAT, new CommandRow(
                        text(R.string.gboard_patches_dialog_save), null, true, this::save));
    }

    private View buildForm() {
        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(0, 0, 0, dp(12));

        LinearLayout identity = line();
        TextView nameLabel = heading(text(R.string.gboard_patches_top_row_global_name));
        identity.addView(nameLabel, weight());
        boolean active = enabled != null ? enabled.isChecked() : original == null || original.enabled;
        enabled = new Switch(activity);
        enabled.setMinHeight(dp(48));
        enabled.setMaxWidth(activity.getResources().getDisplayMetrics().widthPixels / 2);
        enabled.setText(text(R.string.gboard_patches_top_row_enabled_title));
        enabled.setTextSize(15);
        enabled.setTextColor(colors.primaryText);
        enabled.setSwitchPadding(dp(10));
        enabled.setChecked(active);
        identity.addView(enabled);
        content.addView(identity);
        name = field(name, original == null ? "" : original.name, false);
        nameLabel.setLabelFor(name.getId());
        name.setHint(text(R.string.gboard_patches_top_row_global_name));
        content.addView(name);

        LinearLayout tools = line();
        TextView codeLabel = heading(text(R.string.gboard_patches_top_row_editor_script_label));
        tools.addView(codeLabel, weight());
        Button clear = button(text(R.string.gboard_patches_top_row_clear_button));
        clear.setOnClickListener(
                GboardTopRowSwipeUiSafety.click("Edit global script", v -> code.setText("")));
        clear.setTextColor(colors.dangerText);
        tools.addView(clear);
        Button lock = button("");
        lock.setTextSize(13f);
        lock.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        lock.setTextColor(colors.primaryText);
        tools.addView(lock);
        content.addView(tools, spaced(12));
        code = field(code, original == null ? "" : original.code, true);
        codeLabel.setLabelFor(code.getId());
        code.setHint(text(R.string.gboard_patches_top_row_global_javascript_hint));
        code.setMinLines(8);
        content.addView(code);
        content.addView(new QuickJsSyntaxCheck(activity, code, name, () -> draft(true), compiler));
        KeyListener editable = code.getKeyListener();
        Runnable update = () -> {
            lock.setText(locked
                    ? "\uD83D\uDD12 " + text(R.string.gboard_patches_top_row_editor_locked_state)
                    : "\uD83D\uDD13 " + text(R.string.gboard_patches_top_row_editor_unlocked_state));
            clear.setVisibility(locked ? View.GONE : View.VISIBLE);
            code.setKeyListener(locked ? null : editable);
            code.setCursorVisible(!locked);
            code.setShowSoftInputOnFocus(!locked);
            code.setFocusableInTouchMode(true);
            code.setLongClickable(true);
        };
        lock.setOnClickListener(
                GboardTopRowSwipeUiSafety.click("Edit global script", v -> {
                    locked = !locked;
                    update.run();
                    if (locked) {
                        hideKeyboard();
                        code.clearFocus();
                    } else {
                        code.requestFocus();
                        code.post(
                                GboardTopRowSwipeUiSafety.runnable("Edit global script", () -> {
                                    InputMethodManager ime = activity.getSystemService(InputMethodManager.class);
                                    if (ime != null) ime.showSoftInput(code, InputMethodManager.SHOW_IMPLICIT);
                                }));
                    }
                }));
        update.run();

        LinearLayout testRow = line();
        TextView testLabel = heading(text(R.string.gboard_patches_top_row_global_test_label));
        testRow.addView(testLabel, weight());
        test = button(text(R.string.gboard_patches_top_row_editor_test_button));
        test.setCompoundDrawablesRelativeWithIntrinsicBounds(
                GboardPatchesIcons.create(
                        GboardPatchesIcons.PLAY,
                        colors.onAccentContainer, activity.getResources().getDisplayMetrics().density),
                null, null, null);
        test.setCompoundDrawablePadding(dp(4));
        test.setBackground(rippleBox(colors.accentContainer, 0, 0, dp(24), colors.ripple));
        test.setTextColor(colors.onAccentContainer);
        test.setOnClickListener(
                GboardTopRowSwipeUiSafety.click("Edit global script", v -> runTest()));
        testRow.addView(test);
        content.addView(testRow, spaced(16));
        testBody = field(testBody, "", true);
        testLabel.setLabelFor(testBody.getId());
        testBody.setMinLines(2);
        testBody.setHint(text(R.string.gboard_patches_top_row_global_test_hint));
        content.addView(testBody, spaced(8));
        toolsRow = line();
        toolsRow.setVisibility(View.GONE);
        content.addView(toolsRow);
        result = new TextView(activity);
        result.setTextIsSelectable(true);
        result.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        result.setVisibility(View.GONE);
        if (report != null) report.render(activity, result, toolsRow);
        content.addView(result, spaced(12));
        TextView note = new TextView(activity);
        note.setTextColor(colors.secondaryText);
        note.setTextSize(14);
        note.setLineSpacing(dp(3), 1);
        note.setText(text(R.string.gboard_patches_top_row_global_test_note));
        content.addView(note, spaced(12));
        return content;
    }

    private EditText field(EditText previous, String initial, boolean source) {
        EditText input = new EditText(activity);
        input.setId(View.generateViewId());
        input.setMinHeight(dp(52));
        input.setTextSize(source ? 13 : 16);
        input.setTextColor(source ? colors.codeText : colors.primaryText);
        input.setHintTextColor(colors.secondaryText);
        input.setPadding(dp(14), dp(14), dp(14), dp(14));
        input.setBackground(roundedBox(source ? colors.codeBackground : colors.surface,
                colors.stroke, dp(1), dp(16)));
        if (source) {
            input.setGravity(Gravity.TOP | Gravity.START);
            input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                    | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            input.setTypeface(Typeface.MONOSPACE);
            input.setTextDirection(View.TEXT_DIRECTION_LTR);
            // Use the page's single vertical scroll area. Soft wrapping never edits the source.
            input.setHorizontallyScrolling(false);
        } else {
            input.setSingleLine();
        }
        input.setText(previous != null ? previous.getText() : initial);
        input.setSelection(previous == null ? 0 : Math.max(0, previous.getSelectionStart()));
        input.setOnFocusChangeListener(
                GboardTopRowSwipeUiSafety.focus("Edit global script", (v, focused) -> v.setBackground(roundedBox(
                        source ? colors.codeBackground : colors.surface,
                        focused ? colors.accent : colors.stroke, dp(focused ? 2 : 1), dp(16)))));
        return input;
    }

    private Script draft(boolean forTest) {
        String label = name.getText().toString().trim();
        try {
            return new Script(id, forTest && label.isEmpty() ? title : label,
                    code.getText().toString(), enabled.isChecked());
        } catch (IllegalArgumentException invalid) {
            name.setError(text(R.string.gboard_patches_top_row_global_name_error));
            name.requestFocus();
            return null;
        }
    }

    private void runTest() {
        Script script = draft(true);
        if (!test.isEnabled() || script == null) return;
        String body = testBody.getText().toString();
        report = null;
        toolsRow.removeAllViews();
        result.setVisibility(View.GONE);
        test.setText(text(R.string.gboard_patches_top_row_editor_test_running));
        hideKeyboard();
        Button owner = test;
        QuickJsTestReport.startTest(owner, () -> evaluate.apply(script, body), completed -> {
            if (owner != test || activity.isDestroyed() || activity.isFinishing() || leaving) return;
            test.setText(text(R.string.gboard_patches_top_row_editor_test_button));
            report = completed;
            report.render(activity, result, toolsRow);
            toolsRow.post(GboardTopRowSwipeUiSafety.runnable("Edit global script",
                    () -> toolsRow.requestRectangleOnScreen(new Rect(0, 0, toolsRow.getWidth(),
                            toolsRow.getHeight() + Math.min(dp(180), result.getHeight())))));
        }, "quickjs-global-test");
    }

    private void save() {
        if (leaving || code == null) return;
        Script draft = draft(false);
        if (draft == null) return;
        onSave.accept(draft);
        leave();
    }

    @Override
    public boolean interceptBack(FeatureHost host) {
        if (leaving || code == null) return false;
        hideKeyboard();
        boolean changed = !name.getText().toString().equals(original == null ? "" : original.name)
                || !code.getText().toString().equals(original == null ? "" : original.code)
                || enabled.isChecked() != (original == null || original.enabled);
        if (!changed) return false;
        // If the window token has expired, keep the draft and consume Back.
        GboardTopRowSwipeUiSafety.run("Confirm draft discard", () -> new AlertDialog.Builder(activity)
                .setMessage(text(R.string.gboard_patches_top_row_global_discard_confirm))
                .setNegativeButton(text(R.string.gboard_patches_dialog_cancel), null)
                .setPositiveButton(text(R.string.gboard_patches_top_row_global_discard),
                        GboardTopRowSwipeUiSafety.dialogClick("Edit global script", (dialog, which) -> leave()))
                .show());
        return true;
    }

    @SuppressWarnings("deprecation")
    private void leave() {
        leaving = true;
        hideKeyboard();
        activity.onBackPressed();
    }

    private void hideKeyboard() {
        GboardTopRowSwipeUiSafety.run("Hide script keyboard", () -> {
            InputMethodManager ime = activity.getSystemService(InputMethodManager.class);
            if (ime != null) ime.hideSoftInputFromWindow(code.getWindowToken(), 0);
        });
    }

    private LinearLayout line() {
        LinearLayout row = new LinearLayout(activity);
        row.setGravity(Gravity.CENTER_VERTICAL);
        return row;
    }

    private LinearLayout.LayoutParams weight() {
        return new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1);
    }

    private LinearLayout.LayoutParams spaced(int margin) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        params.topMargin = dp(margin);
        return params;
    }

    private TextView heading(String value) {
        TextView label = new TextView(activity);
        label.setText(value);
        label.setTextSize(16);
        label.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        label.setTextColor(colors.primaryText);
        return label;
    }

    private Button button(String label) {
        Button button = new Button(activity, null, android.R.attr.borderlessButtonStyle);
        button.setMinHeight(dp(48));
        button.setMinWidth(dp(48));
        button.setMaxWidth(activity.getResources().getDisplayMetrics().widthPixels / 2);
        button.setTextSize(14);
        button.setTextColor(colors.accent);
        button.setAllCaps(false);
        button.setText(label);
        button.setBackground(rippleBox(Color.TRANSPARENT, 0, 0, dp(24), colors.ripple));
        button.setPadding(dp(12), dp(6), dp(12), dp(6));
        return button;
    }

    private String text(int id) {
        return GboardSettingsText.get(activity, id);
    }

    private int dp(int value) {
        return GboardInteractiveCardsUi.dp(activity, value);
    }
}
