package dev.jason.gboardpatches.extension.toprowswipe;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Typeface;
import android.os.PersistableBundle;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.StyleSpan;
import android.text.style.TypefaceSpan;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Predicate;

import dev.jason.gboardpatches.extension.R;
import dev.jason.gboardpatches.extension.settings.GboardSettingsText;
import dev.jason.gboardpatches.extension.toprowswipe.QuickJsErrorHistory.Entry;

public final class QuickJsErrorHistoryDialog {
    private final Activity activity;
    private final String title;
    private final Predicate<String> canEdit;
    private final Consumer<String> edit;
    private final int primaryColor;
    private final SimpleDateFormat timestamp =
            new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());

    private QuickJsErrorHistoryDialog(Activity activity, Predicate<String> canEdit,
            Consumer<String> edit) {
        this.canEdit = canEdit;
        this.edit = edit;
        this.activity = activity;
        TypedArray colors = activity.obtainStyledAttributes(new int[] {android.R.attr.textColorPrimary});
        try {
            primaryColor = colors.getColor(0, new TextView(activity).getCurrentTextColor());
        } finally {
            colors.recycle();
        }
        title = text(R.string.gboard_patches_top_row_errors_title);
    }

    public static void show(Context context) {
        show(context, id -> false, id -> {});
    }

    static void show(Context context, Predicate<String> canEdit, Consumer<String> edit) {
        if (context instanceof Activity activity && !activity.isFinishing()
                && !activity.isDestroyed()) {
            new QuickJsErrorHistoryDialog(activity, canEdit, edit).load(false);
        }
    }

    private String text(int id) {
        return GboardSettingsText.get(activity, id);
    }

    private void load(boolean clear) {
        boolean queued = QuickJsErrorHistory.execute(() -> {
            try {
                if (clear) {
                    QuickJsErrorHistory.clear(activity);
                }
                List<Entry> entries = QuickJsErrorHistory.read(activity);
                activity.runOnUiThread(
                        GboardTopRowSwipeUiSafety.runnable("Script diagnostics", () -> {
                            if (!activity.isFinishing() && !activity.isDestroyed()) {
                                showList(entries);
                            }
                        }));
            } catch (Throwable unavailable) {
                GboardTopRowSwipeUiSafety.run("Post diagnostic failure", () -> activity.runOnUiThread(
                        GboardTopRowSwipeUiSafety.runnable("Script diagnostics", this::showFailure)));
            }
        });
        if (!queued) showFailure();
    }

    private String heading(Entry entry) {
        String source = text(entry.test ? R.string.gboard_patches_top_row_editor_test_button
                : R.string.gboard_patches_top_row_errors_keyboard);
        return (entry.action.isBlank() ? source : entry.action + " · " + source)
                + "\n" + timestamp.format(new Date(entry.time));
    }

    private String report(Entry entry) {
        return heading(entry) + "\n" + GboardSettingsText.format(activity,
                R.string.gboard_patches_top_row_errors_timing, entry.elapsedMs, entry.timeoutMs)
                + "\n\n" + entry.error;
    }

    private void setReport(TextView view, Entry entry, boolean preview) {
        String content = preview ? heading(entry) + "\n" + QuickJsErrorDetails.preview(entry.error)
                : report(entry);
        SpannableString styled = new SpannableString(content);
        styled.setSpan(new StyleSpan(Typeface.BOLD), 0, content.indexOf('\n'),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        if (!preview) {
            styled.setSpan(new TypefaceSpan("monospace"), content.length() - entry.error.length(),
                    content.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        view.setTextColor(primaryColor);
        view.setTextSize(15);
        view.setLineSpacing(0, 1.12f);
        view.setText(styled);
    }

    private void showList(List<Entry> entries) {
        AlertDialog.Builder builder = new AlertDialog.Builder(activity)
                .setTitle(title)
                .setNegativeButton(text(R.string.gboard_patches_dialog_close), null);
        if (entries.isEmpty()) {
            builder.setMessage(text(R.string.gboard_patches_top_row_errors_empty)).show();
            return;
        }

        ListView list = new ListView(activity);
        list.setId(android.R.id.list);
        list.setAdapter(new ArrayAdapter<Entry>(activity, android.R.layout.simple_list_item_1,
                entries) {
            @Override
            public View getView(int position, View recycled, ViewGroup parent) {
                try {
                    TextView row = recycled instanceof TextView view ? view : new TextView(activity);
                    Entry entry = getItem(position);
                    int pad = Math.round(activity.getResources().getDisplayMetrics().density * 16);
                    row.setPaddingRelative(pad, pad, pad, pad);
                    row.setMaxLines(5);
                    row.setEllipsize(TextUtils.TruncateAt.END);
                    setReport(row, entry, true);
                    return row;
                } catch (Throwable unavailable) {
                    // Never return a recycled row containing a different diagnostic.
                    return new View(activity);
                }
            }
        });
        String clear = text(R.string.gboard_patches_top_row_js_storage_clear_all);
        AlertDialog dialog = builder.setView(list)
                .setNeutralButton(clear, null)
                .setPositiveButton(text(R.string.gboard_patches_top_row_errors_copy_all), null)
                .show();
        list.setOnItemClickListener(
                GboardTopRowSwipeUiSafety.itemClick("Script diagnostics", (parent, view, index, id) ->
                        showDetail(entries.get(index), dialog)));
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(
                GboardTopRowSwipeUiSafety.click("Script diagnostics", v -> copy(entries)));
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(
                GboardTopRowSwipeUiSafety.click("Script diagnostics", v ->
                        new AlertDialog.Builder(activity)
                                .setMessage(text(R.string.gboard_patches_top_row_errors_confirm))
                                .setNegativeButton(text(R.string.gboard_patches_dialog_cancel), null)
                                .setPositiveButton(clear,
                                        GboardTopRowSwipeUiSafety.dialogClick("Script diagnostics", (confirm, button) -> {
                                    dialog.dismiss();
                                    load(true);
                                })).show()));
    }

    private void showDetail(Entry entry, AlertDialog listDialog) {
        if (!entry.current(System.currentTimeMillis())) {
            return;
        }
        TextView body = new TextView(activity);
        int pad = Math.round(activity.getResources().getDisplayMetrics().density * 20);
        body.setPaddingRelative(pad, pad, pad, pad);
        body.setTextIsSelectable(true);
        setReport(body, entry, false);
        ScrollView scroll = new ScrollView(activity);
        scroll.addView(body);
        AlertDialog.Builder builder = new AlertDialog.Builder(activity)
                .setTitle(title)
                .setView(scroll)
                .setNegativeButton(text(R.string.gboard_patches_dialog_close), null)
                .setPositiveButton(text(R.string.gboard_patches_interactive_copy), null);
        if (!entry.globalId.isEmpty() && canEdit.test(entry.globalId)) {
            builder.setNeutralButton(text(R.string.gboard_patches_top_row_global_edit),
                    GboardTopRowSwipeUiSafety.dialogClick("Script diagnostics", (dialog, which) -> {
                        listDialog.dismiss();
                        edit.accept(entry.globalId);
                    }));
        }
        AlertDialog detail = builder.show();
        detail.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(
                GboardTopRowSwipeUiSafety.click("Script diagnostics", v -> copy(List.of(entry))));
    }

    private void copy(List<Entry> entries) {
        StringBuilder content = new StringBuilder();
        long now = System.currentTimeMillis();
        for (Entry entry : entries) {
            if (entry.current(now)) {
                if (content.length() != 0) {
                    content.append("\n\n────────\n\n");
                }
                content.append(report(entry));
            }
        }
        ClipboardManager clipboard = activity.getSystemService(ClipboardManager.class);
        if (content.length() == 0 || clipboard == null) {
            showFailure();
            return;
        }
        try {
            ClipData clip = ClipData.newPlainText(title, content.toString());
            PersistableBundle flags = new PersistableBundle();
            flags.putBoolean("android.content.extra.IS_SENSITIVE", true);
            clip.getDescription().setExtras(flags);
            clipboard.setPrimaryClip(clip);
            Toast.makeText(activity, GboardSettingsText.format(activity,
                    R.string.gboard_patches_interactive_copied, title), Toast.LENGTH_SHORT).show();
        } catch (RuntimeException unavailable) {
            showFailure();
        }
    }

    private void showFailure() {
        if (!activity.isFinishing() && !activity.isDestroyed()) {
            Toast.makeText(activity, text(R.string.gboard_patches_top_row_errors_failed),
                    Toast.LENGTH_SHORT).show();
        }
    }
}
