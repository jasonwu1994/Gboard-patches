package dev.jason.gboardpatches.extension.toprowswipe;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
import static dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi.rippleBox;
import static dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi.roundedBox;
import static dev.jason.gboardpatches.extension.toprowswipe.GboardTopRowFloatingPanelRuntime.runSafely;

import android.app.Activity;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.inputmethodservice.InputMethodService;
import android.view.Gravity;
import android.view.Window;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.IntConsumer;

import dev.jason.gboardpatches.extension.R;
import dev.jason.gboardpatches.extension.floatingpanel.GboardFloatingPanelHost;
import dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi;
import dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi.Palette;
import dev.jason.gboardpatches.extension.settings.GboardSettingsText;

/** Result and interaction panels share layout. Only the latter can resume a script. */
final class QuickJsResultPanel extends LinearLayout {
    private final Palette colors;
    private final BooleanSupplier active;
    private final Predicate<String> apply;
    private final Runnable close;
    private final TextView warning;
    private final IntConsumer answer;
    private boolean answered;
    private Runnable unregisterBack;

    static boolean show(InputMethodService service, long generation, QuickJsSession.Panel data,
            BooleanSupplier active, Predicate<String> apply) {
        return attach(service, generation, data, active, apply, null) != null;
    }

    static Runnable ask(InputMethodService service, long generation, QuickJsSession.Panel data,
            BooleanSupplier active, IntConsumer reply) {
        return attach(service, generation, data, active, null, reply);
    }

    private static Runnable attach(InputMethodService service, long generation, QuickJsSession.Panel data,
            BooleanSupplier active, Predicate<String> apply, IntConsumer reply) {
        FrameLayout host = GboardFloatingPanelHost.resolveInputAreaHost(service);
        if (host == null || !host.isAttachedToWindow() || !active.getAsBoolean()
                || generation != GboardTopRowFloatingPanelRuntime.currentGeneration()) return null;
        FrameLayout root = new FrameLayout(service);
        root.setClickable(true);
        root.setElevation(GboardInteractiveCardsUi.dp(service, 32));
        Runnable close = () -> GboardFloatingPanelHost.detach(root);
        QuickJsResultPanel panel = new QuickJsResultPanel(service, generation, data, active, apply, close, reply);
        root.setOnClickListener(v -> runSafely(panel::cancel));
        FrameLayout.LayoutParams inner = new FrameLayout.LayoutParams(MATCH_PARENT,
                data.confirmation() ? WRAP_CONTENT : MATCH_PARENT, Gravity.CENTER_VERTICAL);
        root.setBackgroundColor(panel.colors.codeBackground);
        int margin = panel.dp(6);
        root.setPadding(margin, margin, margin, margin);
        root.addView(panel, inner);
        GboardFloatingPanelHost.mount(host, root);
        return close;
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (getContext() instanceof InputMethodService && answer != null && !answered
                && android.os.Build.VERSION.SDK_INT >= 33) {
            runSafely(this::registerBack);
        }
    }

    @android.annotation.TargetApi(33)
    private void registerBack() {
        try {
            var dispatcher = findOnBackInvokedDispatcher();
            if (dispatcher == null) return;
            android.window.OnBackInvokedCallback callback = () -> runSafely(this::cancel);
            dispatcher.registerOnBackInvokedCallback(
                    android.window.OnBackInvokedDispatcher.PRIORITY_OVERLAY, callback);
            unregisterBack = () -> dispatcher.unregisterOnBackInvokedCallback(callback);
        } catch (Throwable unavailable) {
            // Closing the keyboard still aborts a pending interaction.
        }
    }

    static Runnable ask(Activity activity, QuickJsSession.Panel data, IntConsumer reply) {
        if (activity.isDestroyed() || activity.isFinishing()) return null;
        // Deliver Back before Android detaches the panel. Detach alone means the host was lost.
        class QuestionDialog extends Dialog {
            final QuickJsResultPanel panel;
            QuestionDialog() {
                super(activity);
                requestWindowFeature(Window.FEATURE_NO_TITLE);
                panel = new QuickJsResultPanel(activity, 0, data,
                        () -> isShowing() && !activity.isDestroyed() && !activity.isFinishing(),
                        null, this::dismiss, reply);
                setContentView(panel);
            }
            @Override public void cancel() { runSafely(panel::cancel); }
        }
        Dialog dialog = new QuestionDialog();
        showDialog(dialog, activity);
        return dialog::dismiss;
    }

    static void preview(Activity activity, QuickJsSession.Panel data, Consumer<String> selected) {
        Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(new QuickJsResultPanel(activity, 0, data, dialog::isShowing,
                text -> { selected.accept(text); return true; }, dialog::dismiss));
        showDialog(dialog, activity);
    }

    private static void showDialog(Dialog dialog, Activity activity) {
        dialog.show();
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawableResource(android.R.color.transparent);
            int width = activity.getResources().getDisplayMetrics().widthPixels;
            int inset = GboardInteractiveCardsUi.dp(activity, 24);
            window.setLayout(Math.min(width - inset * 2, GboardInteractiveCardsUi.dp(activity, 480)),
                    WRAP_CONTENT);
        }
    }

    QuickJsResultPanel(Context context, long generation, QuickJsSession.Panel data,
            BooleanSupplier active, Predicate<String> apply, Runnable close) {
        this(context, generation, data, active, apply, close, null);
    }

    QuickJsResultPanel(Context context, long generation, QuickJsSession.Panel data,
            BooleanSupplier active, Predicate<String> apply, Runnable close, IntConsumer answer) {
        super(context);
        this.answer = answer;
        this.active = active;
        this.apply = apply;
        this.close = close;
        colors = Palette.from(context);
        setOrientation(VERTICAL);
        setClickable(true);
        setPadding(dp(12), dp(4), dp(12), dp(6));
        setBackground(roundedBox(colors.surface, colors.stroke, dp(1), dp(22)));
        LinearLayout header = new LinearLayout(context);
        header.setGravity(Gravity.CENTER_VERTICAL);
        String title = data.title().isBlank() ? title(context, data) : data.title();
        TextView heading = label(title, 17, colors.primaryText);
        heading.setTypeface(Typeface.DEFAULT_BOLD);
        heading.setSingleLine();
        heading.setEllipsize(android.text.TextUtils.TruncateAt.END);
        header.addView(heading, new LayoutParams(0, WRAP_CONTENT, 1));
        if (!data.confirmation()) {
            header.addView(button(R.string.gboard_patches_dialog_cancel, false, this::cancel));
        }
        addView(header);

        ScrollView scroll = new ScrollView(context);
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(VERTICAL);
        scroll.addView(content, new ScrollView.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        addView(scroll, new LayoutParams(MATCH_PARENT, WRAP_CONTENT, 1));
        if (data.preview()) {
            content.addView(label(text(R.string.gboard_js_original), 13, colors.secondaryText));
            content.addView(block(data.original()));
            content.addView(label(text(R.string.gboard_js_revised), 13, colors.accent));
        }
        for (int i = 0; i < data.items().size(); i++) {
            int index = i;
            String item = data.items().get(i);
            TextView row = block(item);
            if (data.picker() || data.choice()) {
                row.setMinHeight(dp(48));
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setBackground(rippleBox(colors.surfaceAlt, 0, 0, dp(14), colors.ripple));
                row.setOnClickListener(v -> runSafely(() -> {
                    if (data.choice()) answer(index);
                    else submit(item);
                }));
            }
            content.addView(row);
        }
        warning = label(text(R.string.gboard_js_changed), 13, colors.dangerText);
        warning.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
        warning.setVisibility(GONE);
        addView(warning);
        if (data.confirmation()) {
            LinearLayout footer = new LinearLayout(context);
            Button cancel = button(R.string.gboard_patches_dialog_cancel, false, this::cancel);
            Button confirm = button(R.string.gboard_js_confirm, true, () -> answer(0));
            if (!data.cancelText().isBlank()) cancel.setText(data.cancelText());
            if (!data.confirmText().isBlank()) confirm.setText(data.confirmText());
            footer.addView(cancel, new LayoutParams(0, WRAP_CONTENT, 1));
            footer.addView(confirm, new LayoutParams(0, WRAP_CONTENT, 1));
            addView(footer);
        } else if (!data.picker() && !data.choice()) {
            String value = data.items().get(0);
            LinearLayout footer = new LinearLayout(context);
            footer.setPadding(0, dp(4), 0, 0);
            footer.addView(button(R.string.gboard_patches_interactive_copy, false, () -> {
                if (!isActive() || copy(context, value)) finishResult();
            }), new LayoutParams(0, WRAP_CONTENT, 1));
            footer.addView(button(data.preview() ? R.string.gboard_patches_hide_long_press_accents_presets_apply
                    : R.string.gboard_js_insert, true, () -> submit(value)),
                    new LayoutParams(0, WRAP_CONTENT, 1));
            addView(footer);
        }
    }

    private void cancel() {
        if (answer == null) finishResult();
        else answer(QuickJsRun.CANCEL);
    }

    private boolean isActive() {
        try {
            return active.getAsBoolean();
        } catch (Throwable unavailable) {
            return false;
        }
    }

    private void finishResult() {
        if (answered) return;
        answered = true;
        runSafely(close);
    }

    private void answer(int index) {
        if (answered) return;
        answered = true;
        int reply = isActive() ? index : QuickJsRun.ABORT;
        runSafely(() -> answer.accept(reply));
        runSafely(close);
    }

    @Override protected void onMeasure(int width, int height) {
        if (getContext() instanceof Activity) {
            int limit = (int) (getResources().getDisplayMetrics().heightPixels * 0.65f);
            height = MeasureSpec.makeMeasureSpec(Math.min(MeasureSpec.getSize(height), limit),
                    MeasureSpec.AT_MOST);
        }
        super.onMeasure(width, height);
    }

    @Override protected void onDetachedFromWindow() {
        if (unregisterBack != null) {
            runSafely(unregisterBack);
            unregisterBack = null;
        }
        if (!answered) {
            // The floating keyboard host can move this same view to another parent
            // during a layout pass. Only abandon it if it remains detached.
            if (getContext() instanceof Activity) abortDetached();
            else runSafely(() -> new android.os.Handler(android.os.Looper.getMainLooper())
                    .post(() -> runSafely(() -> {
                        if (!isAttachedToWindow()) abortDetached();
                    })));
        }
        super.onDetachedFromWindow();
    }

    private void abortDetached() {
        if (answered) return;
        answered = true;
        if (answer != null) runSafely(() -> answer.accept(QuickJsRun.ABORT));
    }

    private void submit(String value) {
        if (answered) return;
        try {
            if (!isActive() || apply.test(value)) {
                finishResult();
                return;
            }
        } catch (Throwable unavailable) {
            // Keep the result available to copy if the editor rejected the request.
        }
        warning.setVisibility(VISIBLE);
    }

    static boolean copy(Context context, String text) {
        try {
            ClipboardManager manager = context.getSystemService(ClipboardManager.class);
            if (manager == null) return false;
            manager.setPrimaryClip(ClipData.newPlainText("JavaScript", text));
            return true;
        } catch (Throwable unavailable) {
            return false;
        }
    }

    static String title(Context context, QuickJsSession.Panel data) {
        int id = data.choice() ? R.string.gboard_js_choice
                : data.confirmation() ? R.string.gboard_js_confirmation
                : data.picker() ? R.string.gboard_js_picker
                : data.preview() ? R.string.gboard_js_preview : R.string.gboard_js_result;
        return GboardSettingsText.get(context, id);
    }

    private TextView block(String value) {
        TextView block = label(value, 15, colors.primaryText);
        block.setBackground(roundedBox(colors.surfaceAlt, 0, 0, dp(14)));
        block.setPadding(dp(12), dp(10), dp(12), dp(10));
        LayoutParams params = new LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        params.bottomMargin = dp(6);
        block.setLayoutParams(params);
        return block;
    }

    private TextView label(String value, int size, int color) {
        TextView label = new TextView(getContext());
        label.setText(value);
        label.setTextSize(size);
        label.setTextColor(color);
        label.setPadding(dp(4), dp(3), dp(4), dp(3));
        return label;
    }

    private Button button(int id, boolean primary, Runnable action) {
        Button button = new Button(getContext(), null, android.R.attr.borderlessButtonStyle);
        button.setText(text(id));
        button.setAllCaps(false);
        button.setMinHeight(dp(48));
        button.setTextColor(primary ? colors.onAccentContainer : colors.accent);
        button.setBackground(rippleBox(primary ? colors.accentContainer : Color.TRANSPARENT,
                0, 0, dp(24), colors.ripple));
        button.setOnClickListener(v -> {
            if (!answered) runSafely(action);
        });
        return button;
    }

    private String text(int id) { return GboardSettingsText.get(getContext(), id); }
    private int dp(int size) { return GboardInteractiveCardsUi.dp(getContext(), size); }
}
