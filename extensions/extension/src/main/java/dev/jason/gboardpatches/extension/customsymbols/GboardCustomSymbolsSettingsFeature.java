package dev.jason.gboardpatches.extension.customsymbols;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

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

    private static void guard(Runnable callback) {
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
        general.add(new ToggleRow(getEntryTitle(), "", ready, config.enabled, value -> {
            var updated = config.copy();
            updated.enabled = value;
            save(host, config, updated);
        }).setMasterToggle(true));
        general.add(new ActionRow(text(R.string.gboard_patches_top_row_panel_columns_title),
                String.valueOf(config.columns), ready, () -> guard(() -> chooseColumns(host, config))));

        List<Row> groups = new ArrayList<>();
        for (int i = 0; i < config.groups.size(); i++) {
            int index = i;
            var group = config.groups.get(i);
            groups.add(new ActionRow(group.name(), String.join("  ", group.items().subList(
                    0, Math.min(10, group.items().size()))), true, () -> guard(() -> edit(host, config, index))));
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
        try {
            Context owner = host.getContext();
            SharedPreferences preferences = GboardPatchesSettings.preferencesOrNull(owner);
            if (preferences == null || !original.save(preferences, updated, () -> sync.test(owner))) {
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
                String.valueOf(config.columns), null, null, value -> guard(() -> {
                    var updated = config.copy();
                    updated.columns = Integer.parseInt(value);
                    save(host, config, updated);
                }));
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
            LinearLayout body = container(ctx);
            EditText name = new EditText(ctx);
            name.setHint(text(R.string.gboard_patches_top_row_group_name_hint));
            name.setSingleLine();
            body.addView(name);
            EditText items = new EditText(ctx);
            items.setHint("€ £ ¥ ₹  ( )  →");
            items.setMinLines(2);
            items.setMaxLines(5);
            items.setGravity(Gravity.START | Gravity.TOP);
            items.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                    | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
                    | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            body.addView(items);
            TextView hint = new TextView(ctx);
            hint.setText(text(R.string.gboard_patches_symbols_hint));
            body.addView(hint);
            if (existing) {
                var group = config.groups.get(index);
                name.setText(group.name());
                items.setText(String.join(" ", group.items()));
            }
            ScrollView viewport = new ScrollView(ctx);
            viewport.addView(body);
            AlertDialog.Builder builder = dialog(ctx, viewport, dismissed)
                    .setTitle(text(existing ? R.string.gboard_patches_top_row_editor_group_label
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
            AlertDialog dialog = builder.show();
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                try {
                    var updated = config.copy();
                    updated.edit(index, name.getText().toString(), items.getText().toString());
                    if (save(host, config, updated)) dialog.dismiss();
                } catch (Throwable invalid) {
                    guard(() -> items.setError(text(R.string.gboard_patches_symbols_invalid)));
                }
            });
            return true;
        });
    }

    private AlertDialog.Builder dialog(Context ctx, View content, Runnable dismissed) {
        return new AlertDialog.Builder(ctx).setView(content)
                .setNegativeButton(text(R.string.gboard_patches_dialog_cancel), null)
                .setPositiveButton(text(R.string.gboard_patches_dialog_save), null)
                .setOnDismissListener(d -> guard(dismissed));
    }

    private static LinearLayout container(Context ctx) {
        int padding = (int) (ctx.getResources().getDisplayMetrics().density * 18);
        LinearLayout view = new LinearLayout(ctx);
        view.setOrientation(LinearLayout.VERTICAL);
        view.setPadding(padding, padding / 2, padding, padding);
        return view;
    }

    private void reorder(FeatureHost host, GboardCustomSymbolsConfig config) {
        List<String> names = new ArrayList<>();
        for (var group : config.groups) names.add(group.name());
        orderDialog.show(host.getContext(), names, sorted ->
                guard(() -> save(host, config, config.withGroupOrder(sorted))));
    }
}
