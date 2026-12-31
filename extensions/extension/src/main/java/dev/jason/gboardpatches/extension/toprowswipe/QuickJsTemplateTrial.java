package dev.jason.gboardpatches.extension.toprowswipe;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.text.InputType;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

import dev.jason.gboardpatches.extension.R;
import dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi;

/** The sample editor is disposable. Running never creates or updates an action. */
final class QuickJsTemplateTrial {
    interface Runner {
        QuickJsTestReport run(String sample, int start, int end);
    }

    static String effects(QuickJsGuideUi ui, QuickJsTemplate item) {
        List<String> effects = new ArrayList<>();
        if (item.network()) effects.add(ui.text(R.string.gboard_patches_top_row_host_api_cat_http));
        if (item.clipboard()) effects.add(ui.text(R.string.gboard_patches_top_row_host_api_cat_clipboard));
        if (item.storage()) effects.add(ui.text(R.string.gboard_patches_top_row_host_api_cat_storage));
        return String.join(" · ", effects);
    }

    static void show(Activity activity, QuickJsTemplate item, Runner runner) {
        QuickJsGuideUi ui = new QuickJsGuideUi(activity, new QuickJsGuideUi.State());
        ScrollView scroll = new ScrollView(activity);
        LinearLayout content = ui.column();
        int pad = GboardInteractiveCardsUi.dp(activity, 20);
        content.setPadding(pad, pad / 2, pad, pad);
        scroll.addView(content);
        String effects = effects(ui, item);
        boolean demo = item.id == R.string.gboard_js_tpl_translate
                || item.id == R.string.gboard_js_tpl_ai_reply
                || item.id == R.string.gboard_patches_top_row_js_example_openai_title;
        content.addView(ui.label(item.summary, 14, ui.palette.secondaryText));
        if (demo || !effects.isEmpty()) {
            String message = demo ? ui.text(R.string.gboard_js_demo)
                    : effects + "\n" + ui.text(R.string.gboard_js_trial_warning);
            content.addView(ui.label(message, 14, ui.palette.warningText), ui.space(10));
        }
        EditText sample = new EditText(activity);
        sample.setHint(ui.text(R.string.gboard_patches_top_row_editor_test_input_hint));
        sample.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        sample.setMaxLines(5);
        sample.setMinHeight(GboardInteractiveCardsUi.dp(activity, 48));
        sample.setText(item.sample);
        if (!item.autoInput && (item.apis.contains("input")
                || item.apis.contains("insertTextAndSelect"))) sample.selectAll();
        else sample.setSelection(item.sample.length());
        content.addView(sample, ui.space(12));
        LinearLayout tools = new LinearLayout(activity);
        TextView result = ui.label("", 14, ui.palette.primaryText);
        result.setTextIsSelectable(true);
        result.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        result.setVisibility(View.GONE);
        content.addView(tools, ui.space(8));
        content.addView(result, ui.space(8));
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(item.title).setView(scroll)
                .setNegativeButton(ui.text(R.string.gboard_patches_dialog_close), null)
                .setPositiveButton(ui.text(R.string.gboard_patches_top_row_editor_test_button), null)
                .create();
        dialog.setOnShowListener(
                GboardTopRowSwipeUiSafety.show("Try script template", ignored -> {
                    var run = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
                    run.setOnClickListener(
                            GboardTopRowSwipeUiSafety.click("Try script template", v -> {
                                String text = sample.getText().toString();
                                int start = sample.getSelectionStart();
                                int end = sample.getSelectionEnd();
                                var keyboard = (InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE);
                                if (keyboard != null) keyboard.hideSoftInputFromWindow(sample.getWindowToken(), 0);
                                tools.removeAllViews();
                                result.setVisibility(View.VISIBLE);
                                result.setText(ui.text(R.string.gboard_patches_top_row_editor_test_running));
                                QuickJsTestReport.startTest(run, () -> runner.run(text, start, end), report -> {
                                    if (!dialog.isShowing() || activity.isDestroyed() || activity.isFinishing()) return;
                                    report.render(activity, result, tools);
                                    scroll.post(GboardTopRowSwipeUiSafety.runnable("Try script template",
                                            () -> scroll.smoothScrollTo(0, tools.getTop())));
                                }, "quickjs-template-trial");
                            }));
                }));
        dialog.show();
    }
}
