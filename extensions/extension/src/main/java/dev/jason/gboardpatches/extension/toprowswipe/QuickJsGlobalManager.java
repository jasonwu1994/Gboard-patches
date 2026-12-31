package dev.jason.gboardpatches.extension.toprowswipe;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
import static dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi.rippleBox;
import static dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi.roundedBox;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.Switch;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import dev.jason.gboardpatches.extension.R;
import dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi;
import dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi.Palette;
import dev.jason.gboardpatches.extension.settings.GboardPatchesIcons;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract.*;
import dev.jason.gboardpatches.extension.settings.GboardSettingsText;
import dev.jason.gboardpatches.extension.toprowswipe.QuickJsGlobals.Script;

/** List state belongs to the navigation entry. Only the rendered view owns widgets. */
final class QuickJsGlobalManager implements Feature {
    interface Editor {
        QuickJsGlobals load();
        void save(QuickJsGlobals globals);
        void edit(Script script, Consumer<Script> onSave);
        void reorder(List<Script> scripts, Consumer<List<String>> onSave);
    }

    private static final Pattern FUNCTION = Pattern.compile(
            "(?m)^[\\t ]*(?:async\\s+)?function\\s+([\\p{L}_$][\\p{L}\\p{N}_$]*)\\s*\\(");
    private final String title;
    private final String summary;
    private final Function<FeatureHost, Editor> factory;
    private String query = "";
    private int filter;
    private String revealId;

    QuickJsGlobalManager(String title, String summary, Function<FeatureHost, Editor> factory) {
        this.title = title;
        this.summary = summary;
        this.factory = factory;
    }

    @Override public String getEntryTitle() { return title; }
    @Override public String getEntrySummary() { return summary; }
    @Override public boolean keepPrimaryActionAboveKeyboard() { return true; }
    @Override public int getEntryIcon() { return GboardPatchesIcons.CODE; }

    @Override
    public Screen buildScreen(FeatureHost host) {
        Editor editor = factory.apply(host);
        Section section = new Section(null, null, SectionStyle.FULL_BLEED,
                List.of(new CustomViewRow(viewHost ->
                        new Page((Activity) viewHost.getContext(), editor).build())));
        String add = GboardSettingsText.get(host.getContext(), R.string.gboard_patches_top_row_global_add);
        return new Screen(title, null, title, null, List.of(), List.of(section),
                RefreshPolicy.none(), PanelStyle.FLAT,
                new CommandRow(add, null, true, () -> edit(editor, null, true)));
    }

    private void edit(Editor editor, Script script, boolean added) {
        editor.edit(script, saved -> {
            editor.save(editor.load().with(saved));
            if (added) {
                query = "";
                filter = 0;
                revealId = saved.id;
            }
        });
    }

    private final class Page {
        private final Activity activity;
        private final Editor editor;
        private final Palette colors;
        private final LinearLayout rows;
        private final LinearLayout tabs;
        private final TextView count;
        private final Button order;
        private QuickJsGlobals globals;

        Page(Activity activity, Editor editor) {
            this.activity = activity;
            this.editor = editor;
            colors = Palette.from(activity);
            globals = editor.load();
            rows = new LinearLayout(activity);
            rows.setOrientation(LinearLayout.VERTICAL);
            tabs = new LinearLayout(activity);
            count = GboardInteractiveCardsUi.buildCountCaption(activity, colors);
            count.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            order = button(text(R.string.gboard_patches_top_row_global_order));
        }

        View build() {
            LinearLayout content = new LinearLayout(activity);
            content.setOrientation(LinearLayout.VERTICAL);
            content.setPadding(0, dp(4), 0, dp(12));
            content.addView(searchBar());
            HorizontalScrollView filters = GboardInteractiveCardsUi.createChipScrollView(activity);
            filters.addView(tabs);
            LinearLayout.LayoutParams strip = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
            strip.topMargin = dp(12);
            content.addView(filters, strip);
            int[] labels = {R.string.gboard_patches_top_row_host_api_cat_all,
                    R.string.gboard_patches_top_row_global_enabled,
                    R.string.gboard_patches_top_row_global_disabled};
            for (int index = 0; index < labels.length; index++) {
                final int selected = index;
                Button tab = button(text(labels[index]));
                tab.setOnClickListener(
                        GboardTopRowSwipeUiSafety.click("Manage global scripts", v -> {
                            filter = selected;
                            updateTabs();
                            render();
                        }));
                LinearLayout.LayoutParams chip = new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
                if (index > 0) chip.setMarginStart(dp(8));
                tabs.addView(tab, chip);
            }
            updateTabs();
            LinearLayout controls = new LinearLayout(activity);
            controls.setGravity(Gravity.CENTER_VERTICAL);
            controls.setPaddingRelative(dp(6), dp(4), 0, dp(4));
            count.setTextColor(colors.secondaryText);
            controls.addView(count, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
            order.setTextColor(colors.accent);
            order.setMaxWidth((int) (activity.getResources().getDisplayMetrics().widthPixels * 0.45f));
            order.setBackground(rippleBox(Color.TRANSPARENT, 0, 0, dp(24), colors.ripple));
            order.setOnClickListener(
                    GboardTopRowSwipeUiSafety.click("Manage global scripts", v -> editor.reorder(globals.scripts,
                            ids -> save(editor.load().reordered(ids)))));
            controls.addView(order);
            content.addView(controls);
            content.addView(rows);
            render();
            return content;
        }

        private View searchBar() {
            LinearLayout bar = new LinearLayout(activity);
            bar.setGravity(Gravity.CENTER_VERTICAL);
            bar.setPaddingRelative(dp(16), dp(2), dp(4), dp(2));
            bar.setBackground(roundedBox(colors.surfaceAlt, 0, 0, dp(28)));
            ImageView icon = new ImageView(activity);
            icon.setImageDrawable(GboardPatchesIcons.create(GboardPatchesIcons.SEARCH,
                    colors.secondaryText, activity.getResources().getDisplayMetrics().density));
            icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            bar.addView(icon);
            EditText search = new EditText(activity);
            search.setBackground(null);
            search.setSingleLine();
            search.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
            search.setHint(text(R.string.gboard_patches_top_row_global_search));
            search.setHintTextColor(colors.secondaryText);
            search.setTextColor(colors.primaryText);
            search.setTextSize(16);
            search.setPaddingRelative(dp(12), 0, dp(6), 0);
            search.setMinHeight(dp(48));
            search.setText(query);
            search.setSelection(query.length());
            search.setOnEditorActionListener(
                    GboardTopRowSwipeUiSafety.editorAction("Manage global scripts", (v, action, event) -> {
                        if (action != EditorInfo.IME_ACTION_SEARCH) return false;
                        InputMethodManager keyboard = activity.getSystemService(InputMethodManager.class);
                        if (keyboard != null) keyboard.hideSoftInputFromWindow(v.getWindowToken(), 0);
                        return true;
                    }));
            bar.addView(search, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
            ImageButton clear = iconButton(GboardPatchesIcons.CLOSE,
                    text(R.string.gboard_patches_search_clear));
            clear.setVisibility(query.isEmpty() ? View.GONE : View.VISIBLE);
            clear.setOnClickListener(
                    GboardTopRowSwipeUiSafety.click("Manage global scripts", v -> search.setText("")));
            bar.addView(clear, dp(48), dp(48));
            search.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
                @Override public void afterTextChanged(Editable value) {
                    GboardTopRowSwipeUiSafety.run("Filter global scripts", () -> {
                        query = value.toString();
                        clear.setVisibility(query.isEmpty() ? View.GONE : View.VISIBLE);
                        render();
                    });
                }
            });
            return bar;
        }

        private void updateTabs() {
            for (int i = 0; i < tabs.getChildCount(); i++) {
                Button tab = (Button) tabs.getChildAt(i);
                boolean active = i == filter;
                tab.setSelected(active);
                tab.setTextColor(active ? colors.onAccentContainer : colors.secondaryText);
                tab.setBackground(rippleBox(active ? colors.accentContainer : colors.surface,
                        active ? 0 : colors.stroke, active ? 0 : dp(1), dp(24), colors.ripple));
                tab.setTypeface(Typeface.DEFAULT, active ? Typeface.BOLD : Typeface.NORMAL);
            }
        }

        private void save(QuickJsGlobals next) {
            editor.save(next);
            globals = next;
            render();
        }

        private void render() {
            order.setEnabled(globals.scripts.size() > 1);
            order.setAlpha(order.isEnabled() ? 1f : 0.45f);
            rows.removeAllViews();
            List<Integer> matches = new ArrayList<>();
            for (int i = 0; i < globals.scripts.size(); i++) {
                Script script = globals.scripts.get(i);
                if ((filter == 1 && !script.enabled) || (filter == 2 && script.enabled)
                        || !script.matches(query)) continue;
                matches.add(i);
            }
            boolean filtered = filter != 0 || !query.trim().isEmpty();
            count.setText(GboardSettingsText.format(activity,
                    filtered ? R.string.gboard_patches_top_row_global_matches
                            : R.string.gboard_patches_top_row_global_javascript_configured_summary,
                    filtered ? matches.size() : globals.enabledCount, globals.scripts.size()));
            for (int i = 0; i < matches.size(); i++) {
                int index = matches.get(i);
                Script script = globals.scripts.get(index);
                View row = row(script, index, i == 0, i == matches.size() - 1);
                LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
                if (i > 0) layout.topMargin = dp(3);
                rows.addView(row, layout);
                if (script.id.equals(revealId)) {
                    row.post(
                            GboardTopRowSwipeUiSafety.runnable("Manage global scripts", () -> row.requestRectangleOnScreen(
                                    new android.graphics.Rect(0, 0, row.getWidth(), row.getHeight() + dp(64)))));
                    revealId = null;
                }
            }
            if (matches.isEmpty()) {
                String message = text(globals.scripts.isEmpty()
                        ? R.string.gboard_patches_top_row_global_javascript_empty_summary
                        : R.string.gboard_patches_top_row_global_no_match);
                if (globals.scripts.isEmpty()) message += "\n" + summary;
                rows.addView(GboardInteractiveCardsUi.buildEmptyState(activity, message, colors));
            }
        }

        private View row(Script script, int index, boolean first, boolean last) {
            LinearLayout row = new LinearLayout(activity);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(dp(80));
            row.setPaddingRelative(dp(14), dp(6), dp(4), dp(6));
            GradientDrawable surface = new GradientDrawable();
            surface.setColor(colors.surface);
            float top = dp(first ? 22 : 6);
            float bottom = dp(last ? 22 : 6);
            surface.setCornerRadii(new float[]{top, top, top, top, bottom, bottom, bottom, bottom});
            row.setBackground(surface);
            row.setClipToOutline(true);
            row.setForeground(rippleBox(Color.TRANSPARENT, 0, 0, 0, colors.ripple));
            row.setOnClickListener(
                    GboardTopRowSwipeUiSafety.click("Manage global scripts", v -> edit(editor, script, false)));

            TextView number = new TextView(activity);
            number.setText(String.format(java.util.Locale.ROOT, "%02d", index + 1));
            number.setGravity(Gravity.CENTER);
            number.setTextSize(13);
            number.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            number.setTextColor(script.enabled ? colors.onAccentContainer : colors.secondaryText);
            number.setBackground(roundedBox(script.enabled ? colors.accentContainer
                    : colors.surfaceAlt, 0, 0, dp(12)));
            number.setMinWidth(dp(36));
            number.setMinHeight(dp(36));
            number.setPadding(dp(4), dp(4), dp(4), dp(4));
            row.addView(number);

            LinearLayout label = new LinearLayout(activity);
            label.setOrientation(LinearLayout.VERTICAL);
            label.setPaddingRelative(dp(12), dp(6), dp(6), dp(6));
            TextView name = new TextView(activity);
            name.setTextSize(17);
            name.setTextColor(script.enabled ? colors.primaryText : colors.secondaryText);
            name.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            name.setText(script.name);
            label.addView(name);
            // A function name is useful here. Initializer values may contain credentials.
            Matcher function = FUNCTION.matcher(script.code);
            if (function.find()) {
                TextView hint = new TextView(activity);
                hint.setText(function.group(1) + "(…)");
                hint.setTypeface(Typeface.MONOSPACE);
                hint.setTextSize(13);
                hint.setTextColor(colors.secondaryText);
                hint.setSingleLine();
                hint.setEllipsize(TextUtils.TruncateAt.END);
                label.addView(hint);
            } else if (script.code.isBlank()) {
                TextView blank = new TextView(activity);
                blank.setText(text(R.string.gboard_patches_top_row_global_blank));
                blank.setTextColor(colors.secondaryText);
                blank.setTextSize(13);
                label.addView(blank);
            }
            row.addView(label, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
            Switch toggle = new Switch(activity);
            toggle.setContentDescription(script.name);
            toggle.setMinHeight(dp(48));
            toggle.setMinWidth(dp(48));
            toggle.setChecked(script.enabled);
            toggle.setOnCheckedChangeListener(
                    GboardTopRowSwipeUiSafety.checkedChange("Manage global scripts", (view, value) -> {
                        QuickJsGlobals current = editor.load();
                        Script item = current.find(script.id);
                        if (item != null) save(current.with(item.enabled(value)));
                    }));
            row.addView(toggle);
            ImageButton more = iconButton(GboardPatchesIcons.MORE,
                    text(R.string.gboard_patches_top_row_global_more) + " " + script.name);
            more.setRotation(90);
            more.setOnClickListener(
                    GboardTopRowSwipeUiSafety.click("Manage global scripts", v -> menu(v, script)));
            row.addView(more, dp(48), dp(48));
            return row;
        }

        private ImageButton iconButton(int icon, String description) {
            ImageButton button = new ImageButton(activity);
            button.setContentDescription(description);
            button.setImageDrawable(GboardPatchesIcons.create(icon, colors.secondaryText,
                    activity.getResources().getDisplayMetrics().density));
            button.setBackground(rippleBox(Color.TRANSPARENT, 0, 0, dp(24), colors.ripple));
            return button;
        }

        private Button button(String title) {
            Button button = new Button(activity, null, android.R.attr.borderlessButtonStyle);
            button.setAllCaps(false);
            button.setMinWidth(dp(56));
            button.setMinHeight(dp(48));
            button.setTextSize(14);
            button.setText(title);
            button.setPaddingRelative(dp(16), dp(6), dp(16), dp(6));
            return button;
        }

        private int dp(int value) {
            return GboardInteractiveCardsUi.dp(activity, value);
        }

        private String text(int id) {
            return GboardSettingsText.get(activity, id);
        }

        private void menu(View anchor, Script script) {
            PopupMenu menu = new PopupMenu(activity, anchor);
            menu.getMenu().add(0, R.string.gboard_patches_top_row_global_duplicate, 0,
                    text(R.string.gboard_patches_top_row_global_duplicate))
                    .setOnMenuItemClickListener(
                            GboardTopRowSwipeUiSafety.menu("Manage global scripts", item -> {
                                edit(editor, globals.copyAsDraft(script), true);
                                return true;
                            }));
            String delete = text(R.string.gboard_patches_custom_theme_delete);
            menu.getMenu().add(0, R.string.gboard_patches_custom_theme_delete, 0, delete)
                    .setOnMenuItemClickListener(
                            GboardTopRowSwipeUiSafety.menu("Manage global scripts", item -> {
                                new AlertDialog.Builder(activity)
                                        .setMessage(GboardSettingsText.format(activity,
                                                R.string.gboard_patches_top_row_global_confirm, script.name))
                                        .setNegativeButton(text(R.string.gboard_patches_dialog_cancel), null)
                                        .setPositiveButton(delete,
                                                GboardTopRowSwipeUiSafety.dialogClick("Manage global scripts", (dialog, button) -> {
                                            List<Script> next = new ArrayList<>(editor.load().scripts);
                                            next.removeIf(entry -> entry.id.equals(script.id));
                                            save(new QuickJsGlobals(next));
                                        })).show();
                                return true;
                            }));
            menu.show();
        }
    }
}
