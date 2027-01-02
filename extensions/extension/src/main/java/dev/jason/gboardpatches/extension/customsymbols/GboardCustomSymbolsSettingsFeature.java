package dev.jason.gboardpatches.extension.customsymbols;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Rect;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

import dev.jason.gboardpatches.extension.R;
import dev.jason.gboardpatches.extension.settings.GboardPatchesIcons;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettings;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract.*;
import dev.jason.gboardpatches.extension.settings.GboardSettingsText;

public final class GboardCustomSymbolsSettingsFeature implements Feature {
    public interface GroupOrderDialog {
        void show(Context context, List<String> names, Consumer<List<String>> onSave);
    }

    private final GroupOrderDialog orderDialog;
    private final Context context;
    private final Predicate<Context> available;
    private final Predicate<Context> sync;

    public GboardCustomSymbolsSettingsFeature(Context context, Predicate<Context> available,
            Predicate<Context> sync, GroupOrderDialog orderDialog) {
        this.orderDialog = orderDialog;
        this.context = context;
        this.available = available;
        this.sync = sync;
    }

    private String text(int id) { return GboardSettingsText.get(context, id); }
    @Override public String getEntryTitle() { return text(R.string.gboard_patches_symbol_tab_custom_symbols); }
    @Override public String getEntrySummary() { return text(R.string.gboard_patches_symbols_summary); }
    @Override public int getEntryIcon() { return GboardPatchesIcons.SPARKLE; }
    @Override public boolean isAvailable(Context owner) { try { return available.test(owner); } catch (Throwable failure) { return false; } }

    // A drag in the keyboard preview changes the order captured by the settings rows.
    @Override public boolean updatesDuringKeyboardPreview() { return true; }

    static void guard(Runnable callback) {
        try { callback.run(); } catch (Throwable ignored) {
            // A dialog may outlive its host.
        }
    }

    @Override public Screen buildScreen(FeatureHost host) {
        try {
            return build(host);
        } catch (Throwable unavailable) {
            return new Screen("", "", "", "", List.of(), List.of());
        }
    }

    private Screen build(FeatureHost host) {
        Context owner = host.getContext();
        SharedPreferences preferences = GboardPatchesSettings.preferencesOrNull(owner);
        var config = preferences == null ? GboardCustomSymbolsConfig.defaults()
                : GboardCustomSymbolsConfig.read(preferences);
        boolean ready = preferences != null && config.readable();
        List<Row> general = new ArrayList<>();
        general.add(new ToggleRow(getEntryTitle(), "", ready, config.enabled, value -> guard(() -> {
            var updated = config.copy();
            updated.enabled = value;
            save(host, config, updated);
        })).setMasterToggle(true));
        general.add(new ActionRow(text(R.string.gboard_patches_top_row_panel_columns_title),
                String.valueOf(config.columns), ready, () -> guard(() -> chooseColumns(host, config))));

        List<Row> groups = new ArrayList<>();
        for (int i = 0; i < config.groups.size(); i++) {
            int index = i;
            var group = config.groups.get(i);
            String summary = group.items().stream().limit(10).map(config::display)
                    .collect(java.util.stream.Collectors.joining("  "));
            groups.add(new ActionRow(group.name(), summary, true, () -> guard(() -> edit(host, config, index))));
        }
        groups.add(new ActionRow(text(R.string.gboard_patches_top_row_group_add_button),
                text(R.string.gboard_patches_symbols_hint),
                ready && config.groups.size() < GboardCustomSymbolsConfig.MAX_GROUPS,
                () -> guard(() -> edit(host, config, config.groups.size()))));
        if (config.groups.size() > 1) {
            groups.add(new ActionRow(text(R.string.gboard_patches_top_row_group_reorder_button),
                    text(R.string.gboard_patches_top_row_group_reorder_message), true,
                    () -> guard(() -> reorder(host, config))));
        }
        List<Row> files = List.of(
                new ActionRow(text(R.string.gboard_patches_top_row_import_title),
                        config.readable() ? "JSON" : text(R.string.gboard_patches_symbols_invalid),
                        preferences != null, () -> guard(() ->
                                GboardPatchesSettingsContract.openBinaryDocument(host,
                                        new String[]{"application/json", "text/plain"},
                                        GboardCustomSymbolsConfig.MAX_BYTES,
                                        document -> importPreset(host, config, document)))),
                new ActionRow(text(R.string.gboard_patches_top_row_export_title), "JSON", ready,
                        () -> {
                            try {
                                GboardPatchesSettingsContract.createTextDocument(host,
                                        "custom-symbols.json", "application/json", config.json(),
                                        () -> message(host, R.string.gboard_patches_top_row_export_done));
                            } catch (Throwable invalid) {
                                message(host, R.string.gboard_patches_symbols_invalid);
                            }
                        }));
        return new Screen(getEntryTitle(), text(R.string.gboard_patches_header_badge),
                getEntryTitle(), getEntrySummary(), List.of(), List.of(
                        new Section(getEntryTitle(), general),
                        new Section(text(R.string.gboard_patches_top_row_manage_groups_title), groups),
                        new Section("JSON", files)));
    }

    private void importPreset(FeatureHost host, GboardCustomSymbolsConfig config,
            BinaryDocument document) {
        try {
            var bytes = java.nio.ByteBuffer.wrap(document.getData());
            var json = java.nio.charset.StandardCharsets.UTF_8.newDecoder().decode(bytes);
            var imported = GboardCustomSymbolsConfig.parse(json.toString());
            postResult(host, () -> confirm(host, text(R.string.gboard_patches_symbols_replace),
                    () -> save(host, config, imported)));
        } catch (Throwable invalid) {
            postResult(host, () -> message(host, R.string.gboard_patches_top_row_import_failed_title));
        }
    }

    private static void postResult(FeatureHost host, Runnable action) {
        guard(() -> new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> guard(() -> {
            Context owner = host.getContext();
            if (owner == null || (owner instanceof android.app.Activity activity
                    && (activity.isFinishing() || activity.isDestroyed()))) return;
            action.run();
        })));
    }

    private void message(FeatureHost host, int id) {
        guard(() -> GboardPatchesSettingsContract.showMessage(host, text(id)));
    }

    private boolean save(FeatureHost host, GboardCustomSymbolsConfig original,
            GboardCustomSymbolsConfig updated) {
        return save(host, (preferences, mirror) -> original.save(preferences, updated, mirror));
    }

    private interface LayoutChange {
        boolean apply(SharedPreferences preferences, java.util.function.BooleanSupplier mirror)
                throws org.json.JSONException;
    }

    private boolean save(FeatureHost host, LayoutChange change) {
        try {
            Context owner = host.getContext();
            SharedPreferences preferences = GboardPatchesSettings.preferencesOrNull(owner);
            if (preferences == null || !change.apply(preferences, () -> sync.test(owner))) {
                message(host, R.string.gboard_patches_dialog_error_save_failed);
                return false;
            }
            return true;
        } catch (Throwable invalid) {
            message(host, R.string.gboard_patches_symbols_invalid);
            return false;
        } finally {
            guard(() -> GboardPatchesSettingsContract.refresh(host));
        }
    }

    private void chooseColumns(FeatureHost host, GboardCustomSymbolsConfig config) {
        String[] values = {"4", "5", "6", "7", "8", "9", "10"};
        GboardPatchesSettingsContract.showChoiceDialog(host,
                text(R.string.gboard_patches_top_row_panel_columns_title), values, values,
                String.valueOf(config.columns), null, null, value -> guard(() ->
                        save(host, (prefs, mirror) -> config.saveColumns(prefs, Integer.parseInt(value), mirror))));
    }

    private void confirm(FeatureHost host, String title, Runnable action) {
        GboardPatchesSettingsContract.showManagedDialog(host, dismissed -> {
            new AlertDialog.Builder(host.getContext()).setTitle(title)
                    .setNegativeButton(text(R.string.gboard_patches_dialog_cancel), null)
                    .setPositiveButton(text(R.string.gboard_patches_confirm_action), (d, w) -> guard(action))
                    .setOnDismissListener(d -> guard(dismissed)).show();
            return true;
        });
    }

    private void edit(FeatureHost host, GboardCustomSymbolsConfig config, int index) {
        GboardPatchesSettingsContract.showManagedDialog(host, dismissed -> {
            Context ctx = host.getContext();
            boolean existing = index < config.groups.size();
            var editor = new GboardCustomSymbolsEditor(ctx);
            EditText name = editor.field(editor.body, R.string.gboard_patches_top_row_group_name_hint, "");
            var draft = config.copy();
            var values = new ArrayList<String>();
            if (existing) {
                var group = config.groups.get(index);
                name.setText(group.name());
                values.addAll(group.items());
            }
            var batch = editor.new Batch(values);
            Button add = editor.singleEntry();
            LinearLayout rows = new LinearLayout(ctx);
            rows.setOrientation(LinearLayout.VERTICAL);
            editor.body.addView(rows);
            Runnable refresh = new Runnable() {
                @Override public void run() {
                    batch.update();
                    add.setEnabled(values.size() < GboardCustomSymbolsConfig.MAX_ITEMS);
                    rows.removeAllViews();
                    if (!values.isEmpty()) editor.listTitle(rows);
                    for (int i = 0; i < values.size(); i++) {
                        int position = i;
                        String value = values.get(i);
                        editor.item(rows, value, draft.display(value)).setOnClickListener(v ->
                                guard(() -> editItem(host, draft, values, position, this)));
                    }
                }
            };
            batch.onAppend(() -> {
                if (batch.apply()) refresh.run();
            });
            add.setOnClickListener(v -> guard(() ->
                    editItem(host, draft, values, values.size(), refresh)));
            refresh.run();
            ScrollView viewport = new ScrollView(ctx);
            viewport.addView(editor.body);
            AlertDialog.Builder builder = dialog(ctx, viewport, dismissed, R.string.gboard_patches_symbols_save_group)
                    .setTitle(text(existing ? R.string.gboard_patches_top_row_group_rename_title
                            : R.string.gboard_patches_top_row_group_add_button));
            if (existing) {
                builder.setNeutralButton(text(R.string.gboard_patches_top_row_group_delete_button),
                        (dialog, w) -> guard(() -> confirm(host, text(R.string.gboard_patches_top_row_group_delete_button)
                                + " · " + config.groups.get(index).name(), () -> {
                                    var updated = config.copy();
                                    updated.groups.remove(index);
                                    save(host, config, updated);
                                })));
            }
            AlertDialog dialog = showEditor(builder, viewport);
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                try {
                    if (!batch.apply()) return;
                    refresh.run();
                    draft.edit(index, name.getText().toString(), values);
                    if (save(host, config, draft)) dialog.dismiss();
                } catch (Throwable invalid) {
                    guard(() -> name.setError(text(R.string.gboard_patches_symbols_invalid)));
                }
            });
            return true;
        });
    }

    private void editItem(FeatureHost host, GboardCustomSymbolsConfig draft,
            List<String> values, int index, Runnable refresh) {
        GboardPatchesSettingsContract.showManagedDialog(host, dismissed -> {
            Context ctx = host.getContext();
            boolean existing = index < values.size();
            String original = existing ? values.get(index) : "";
            var editor = new GboardCustomSymbolsEditor(ctx);
            var item = editor.new Symbol(draft, original);
            ScrollView viewport = new ScrollView(ctx);
            viewport.addView(editor.body);
            var builder = dialog(ctx, viewport, dismissed, existing
                    ? R.string.gboard_patches_dialog_save : R.string.gboard_patches_symbols_join_group)
                    .setTitle(existing ? draft.display(original) : text(R.string.gboard_patches_symbols_add));
            if (existing) {
                builder.setNeutralButton(text(R.string.gboard_patches_custom_theme_delete),
                        (d, w) -> guard(() -> {
                            values.remove(index);
                            try {
                                refresh.run();
                            } catch (Throwable detached) {
                                values.add(index, original);
                            }
                        }));
            }
            AlertDialog dialog = showEditor(builder, viewport);
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> guard(() -> {
                String value = item.value();
                if (value == null || (!value.equals(original) && values.contains(value))
                        || (!existing && values.size() >= GboardCustomSymbolsConfig.MAX_ITEMS)) {
                    item.input.setError(text(R.string.gboard_patches_symbols_invalid_item));
                    return;
                }
                String title = item.title();
                String previousLabel = draft.label(value);
                try {
                    if (value.equals(original) || !title.isEmpty()) draft.setLabel(value, title);
                } catch (IllegalArgumentException invalid) {
                    item.label.setError(text(R.string.gboard_patches_symbols_invalid));
                    return;
                }
                try {
                    if (existing) values.set(index, value);
                    else values.add(value);
                    refresh.run();
                } catch (Throwable detached) {
                    draft.setLabel(value, previousLabel);
                    if (existing) values.set(index, original);
                    else if (values.size() > index) values.remove(index);
                    return;
                }
                dialog.dismiss();
            }));
            return true;
        });
    }

    @SuppressWarnings("deprecation")
    private static AlertDialog showEditor(AlertDialog.Builder builder, ScrollView viewport) {
        AlertDialog dialog = builder.create();
        var window = dialog.getWindow();
        window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        dialog.show();
        // A floating dialog can move above the IME without remeasuring its contents.
        // The host window also receives frame changes before the first keystroke.
        if (viewport.getContext() instanceof android.app.Activity activity) {
            View host = activity.getWindow().getDecorView();
            Rect frame = new Rect();
            ViewTreeObserver.OnGlobalLayoutListener resize = () -> guard(() -> {
                host.getWindowVisibleDisplayFrame(frame);
                fitEditor(window, viewport, frame.height());
            });
            host.getViewTreeObserver().addOnGlobalLayoutListener(resize);
            viewport.getViewTreeObserver().addOnGlobalLayoutListener(resize);
            viewport.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                @Override public void onViewAttachedToWindow(View view) {}
                @Override public void onViewDetachedFromWindow(View view) {
                    guard(() -> host.getViewTreeObserver().removeOnGlobalLayoutListener(resize));
                    guard(() -> view.getViewTreeObserver().removeOnGlobalLayoutListener(resize));
                }
            });
        }
        return dialog;
    }

    static void fitEditor(Window window, ScrollView viewport, int available) {
        if (available <= 0 || viewport.getHeight() == 0) return;
        int chrome = window.getDecorView().getHeight() - viewport.getHeight();
        int content = viewport.getChildAt(0).getHeight();
        int height = chrome + content > available ? available : ViewGroup.LayoutParams.WRAP_CONTENT;
        var params = window.getAttributes();
        if (params.height != height) window.setLayout(params.width, height);
    }

    private AlertDialog.Builder dialog(Context ctx, View content, Runnable dismissed, int action) {
        return new AlertDialog.Builder(ctx).setView(content)
                .setNegativeButton(text(R.string.gboard_patches_dialog_cancel), null)
                .setPositiveButton(text(action), null)
                .setOnDismissListener(d -> guard(dismissed));
    }

    private void reorder(FeatureHost host, GboardCustomSymbolsConfig config) {
        List<String> names = new ArrayList<>();
        for (var group : config.groups) names.add(group.name());
        orderDialog.show(host.getContext(), names, sorted ->
                guard(() -> save(host, config, config.withGroupOrder(sorted))));
    }
}
