package dev.jason.gboardpatches.extension.toprowswipe;

import android.app.Activity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import dev.jason.gboardpatches.extension.R;
import dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi;
import dev.jason.gboardpatches.extension.settings.GboardSettingsText;

/** Test output belongs to the editor, not to the persistent error log. */
final class QuickJsTestReport {
    private final String message;
    private final String console;
    private final QuickJsSession.Panel panel;
    private final String httpDetails;

    QuickJsTestReport(String message, String console, QuickJsSession.Panel panel, String httpDetails) {
        this.message = message;
        this.console = console;
        this.panel = panel;
        this.httpDetails = httpDetails;
    }

    QuickJsTestReport(String message, String console, QuickJsSession.Panel panel) {
        this(message, console, panel, "");
    }

    static void startTest(View owner, java.util.function.Supplier<QuickJsTestReport> evaluate,
            java.util.function.Consumer<QuickJsTestReport> display, String name) {
        runAttached(owner, evaluate, report -> display.accept(report != null ? report : new QuickJsTestReport(
                GboardSettingsText.get(owner.getContext(),
                        R.string.gboard_patches_top_row_test_result_failed_generic), "", null)), name);
    }

    static <T> void runAttached(View owner, java.util.function.Supplier<T> evaluate,
            java.util.function.Consumer<T> display, String name) {
        runAttached(owner, evaluate, display, task -> new Thread(task, name), true);
    }

    static <T> void runAttached(View owner, java.util.function.Supplier<T> evaluate,
            java.util.function.Consumer<T> display, java.util.concurrent.ThreadFactory threads,
            boolean disableOwner) {
        class TestOwner implements View.OnAttachStateChangeListener, Runnable {
            Thread thread;
            boolean detached;

            void start() {
                try {
                    thread = threads.newThread(this);
                    thread.setDaemon(true);
                    owner.addOnAttachStateChangeListener(this);
                    if (disableOwner) owner.setEnabled(false);
                    thread.start();
                } catch (Throwable unavailable) {
                    finish(null);
                }
            }

            @Override public void run() {
                T report = null;
                try {
                    report = evaluate.get();
                } catch (Throwable unavailable) {
                    // Report a generic error without exposing settings or script data.
                }
                T completed = report;
                GboardTopRowSwipeUiSafety.run("Post script test", () ->
                        new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> finish(completed)));
            }

            void finish(T report) {
                GboardTopRowSwipeUiSafety.run("Remove script listener",
                        () -> owner.removeOnAttachStateChangeListener(this));
                GboardTopRowSwipeUiSafety.run("Script test report", () -> {
                    if (detached) return;
                    if (disableOwner) owner.setEnabled(true);
                    if (!owner.isAttachedToWindow()) return;
                    display.accept(report);
                });
            }

            @Override public void onViewAttachedToWindow(View view) {}
            @Override public void onViewDetachedFromWindow(View view) {
                detached = true;
                GboardTopRowSwipeUiSafety.run("Cancel script test", () -> thread.interrupt());
                if (disableOwner) GboardTopRowSwipeUiSafety.run("Reset test button", () -> view.setEnabled(true));
                GboardTopRowSwipeUiSafety.run("Remove script listener",
                        () -> view.removeOnAttachStateChangeListener(this));
            }
        }
        new TestOwner().start();
    }

    void render(Activity activity, TextView result, LinearLayout tools) {
        String text = message + (httpDetails.isEmpty() ? "" : "\n\n"
                + GboardSettingsText.get(activity, R.string.gboard_js_http_details) + "\n" + httpDetails)
                + (console.isEmpty() ? "" : "\n\nConsole\n" + console);
        var colors = GboardInteractiveCardsUi.Palette.from(activity);
        int pad = GboardInteractiveCardsUi.dp(activity, 14);
        result.setTextColor(colors.primaryText);
        result.setTextSize(14);
        result.setLineSpacing(0, 1.12f);
        result.setBackground(GboardInteractiveCardsUi.roundedBox(colors.surfaceAlt, 0, 0, pad));
        result.setPadding(pad, pad, pad, pad);
        result.setText(text);
        result.setVisibility(View.VISIBLE);
        tools.removeAllViews();
        tools.setVisibility(View.VISIBLE);
        tools.setOrientation(LinearLayout.VERTICAL);
        LinearLayout actions = row(activity, tools);
        if (panel != null) {
            add(activity, actions, QuickJsResultPanel.title(activity, panel),
                    () -> QuickJsResultPanel.preview(activity, panel, selected ->
                            result.setText(text + "\n\n" + GboardSettingsText.format(activity,
                                    R.string.gboard_patches_top_row_test_result_output, selected))));
        }
        add(activity, actions, GboardSettingsText.get(activity, R.string.gboard_patches_interactive_copy),
                () -> QuickJsResultPanel.copy(activity, result.getText().toString()));
        if (httpDetails.isEmpty() && console.isEmpty()) return;
        LinearLayout logs = row(activity, tools);
        if (!console.isEmpty()) {
            add(activity, logs, GboardSettingsText.get(activity,
                    R.string.gboard_js_copy_console), () -> QuickJsResultPanel.copy(activity, console));
        }
        if (!httpDetails.isEmpty()) {
            add(activity, logs, GboardSettingsText.get(activity, R.string.gboard_js_copy_http),
                    () -> QuickJsResultPanel.copy(activity, httpDetails));
        }
    }

    private static LinearLayout row(Activity activity, LinearLayout tools) {
        LinearLayout row = new LinearLayout(activity);
        tools.addView(row, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        return row;
    }

    private static void add(Activity activity, LinearLayout tools, String title, Runnable action) {
        Button button = new Button(activity, null, android.R.attr.borderlessButtonStyle);
        button.setText(title);
        button.setAllCaps(false);
        button.setTextSize(14);
        button.setTextColor(GboardInteractiveCardsUi.Palette.from(activity).accent);
        button.setMinHeight(GboardInteractiveCardsUi.dp(activity, 48));
        button.setOnClickListener(
                GboardTopRowSwipeUiSafety.click("Script test report", v -> action.run()));
        tools.addView(button, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
    }
}
