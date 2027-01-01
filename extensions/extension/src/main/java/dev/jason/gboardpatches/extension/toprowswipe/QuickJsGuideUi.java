package dev.jason.gboardpatches.extension.toprowswipe;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
import static dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi.*;
import static dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract.*;

import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntFunction;

import dev.jason.gboardpatches.extension.R;
import dev.jason.gboardpatches.extension.settings.GboardSettingsText;

/** Shared catalog controls. State holds only identifiers and filters, never an Activity or View. */
final class QuickJsGuideUi {
    static final class State {
        String category = "all";
        String query = "";
        final Set<String> expanded = new HashSet<>();
    }

    final Context context;
    final Palette palette;
    final State state;

    QuickJsGuideUi(Context context, State state) {
        this.context = context;
        this.palette = Palette.from(context);
        this.state = state;
    }

    <T> View list(String hint, List<FilterTab> tabs, String empty, IntFunction<String> caption,
            BiFunction<String, String, List<T>> filter, Function<T, View> card) {
        LinearLayout root = column();
        root.setPadding(0, 0, 0, dp(context, 60));
        HorizontalScrollView scroll = createChipScrollView(context);
        LinearLayout chips = new LinearLayout(context);
        chips.setGravity(Gravity.CENTER_VERTICAL);
        scroll.addView(chips);
        TextView count = buildCountCaption(context, palette);
        count.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        LinearLayout cards = column();
        Runnable render = GboardTopRowSwipeUiSafety.runnable("Render script guide", () -> {
            var items = filter.apply(state.category, state.query);
            count.setText(caption.apply(items.size()));
            cards.removeAllViews();
            if (items.isEmpty()) cards.addView(buildEmptyState(context, empty, palette));
            for (T item : items) cards.addView(card.apply(item), space(10));
        });
        root.addView(buildSearchBar(context, hint, state.query, palette, value -> {
            state.query = value;
            render.run();
        }));
        root.addView(scroll, space(10));
        root.addView(count, space(8));
        root.addView(cards);
        class Filter implements TabListener {
            void populate() {
                populateFilterChips(context, scroll, chips, tabs, state.category, palette, this);
                for (int i = 0; i < chips.getChildCount(); i++) {
                    View chip = chips.getChildAt(i);
                    chip.setMinimumHeight(dp(context, 48));
                    chip.setSelected(tabs.get(i).id.equals(state.category));
                }
            }
            @Override public void onTabSelected(String id) {
                state.category = id;
                GboardTopRowSwipeUiSafety.run("Filter script guide", () -> {
                    populate();
                    render.run();
                });
            }
        }
        new Filter().populate();
        render.run();
        return root;
    }

    static Screen screen(String title, String badge, String summary, CustomViewFactory content) {
        return new Screen(title, badge, title, summary, List.of(), List.of(
                new Section(null, null, SectionStyle.FULL_BLEED, List.of(new CustomViewRow(content)))),
                RefreshPolicy.none(), PanelStyle.FLAT);
    }

    LinearLayout column() {
        LinearLayout view = new LinearLayout(context);
        view.setOrientation(LinearLayout.VERTICAL);
        return view;
    }

    LinearLayout.LayoutParams space(int top) {
        var params = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        params.topMargin = dp(context, top);
        return params;
    }

    TextView label(String value, int size, int color) {
        TextView text = new TextView(context);
        text.setText(value);
        text.setTextColor(color);
        text.setTextSize(size);
        text.setLineSpacing(0, 1.12f);
        return text;
    }

    LinearLayout card(String title, String summary, boolean api) {
        LinearLayout card = buildCard(context, palette);
        TextView heading = label(title, api ? 14 : 17, api ? palette.accent : palette.primaryText);
        heading.setTypeface(api ? Typeface.MONOSPACE : Typeface.DEFAULT, Typeface.BOLD);
        if (android.os.Build.VERSION.SDK_INT >= 28) heading.setAccessibilityHeading(true);
        heading.setTextIsSelectable(api);
        card.addView(heading);
        card.addView(label(summary, 14, palette.secondaryText), space(6));
        return card;
    }

    void section(LinearLayout parent, int labelId) {
        TextView title = label(text(labelId), 13, palette.accent);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        if (android.os.Build.VERSION.SDK_INT >= 28) title.setAccessibilityHeading(true);
        parent.addView(title, space(12));
    }

    String text(int id) { return GboardSettingsText.get(context, id); }

    TextView button(String title, boolean primary, Runnable click) {
        TextView button = buildActionPill(context, title, primary, palette);
        button.setSingleLine(false);
        button.setEllipsize(null);
        button.setMinHeight(dp(context, 48));
        button.setTextSize(14);
        button.setOnClickListener(
                GboardTopRowSwipeUiSafety.click("Script guide", v -> click.run()));
        return button;
    }

    void actions(LinearLayout parent, TextView first, TextView second) {
        LinearLayout row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        var left = new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1);
        left.setMarginEnd(dp(context, 8));
        row.addView(first, left);
        row.addView(second, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1.6f));
        parent.addView(row, space(6));
    }

    void link(LinearLayout parent, String title, Runnable click) {
        TextView link = button(title + "   ›", false, click);
        link.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        link.setTextColor(palette.accent);
        parent.addView(link, space(4));
    }

    void disclosure(LinearLayout parent, String id, String title, String source, String label,
            String copyTitle, Consumer<LinearLayout> fill) {
        LinearLayout content = column();
        TextView toggle = label("", 14, palette.accent);
        toggle.setMinHeight(dp(context, 48));
        toggle.setGravity(Gravity.CENTER_VERTICAL);
        toggle.setBackground(rippleBox(0, 0, 0, dp(context, 10), palette.ripple));
        TextView copy = button(copyTitle, false, () -> copyToClipboard(context, label, source,
                GboardSettingsText.format(context, R.string.gboard_patches_top_row_js_guide_examples_copied_format, label),
                text(R.string.gboard_patches_top_row_js_guide_examples_clipboard_unavailable)));
        copy.setContentDescription(copyTitle + " · " + label);
        copy.setBackground(rippleBox(0, 0, 0, dp(context, 10), palette.ripple));
        copy.setTextColor(palette.accent);
        copy.setPadding(dp(context, 8), 0, dp(context, 8), 0);
        LinearLayout row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(toggle, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1.8f));
        row.addView(copy, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f));
        parent.addView(row, space(4));
        parent.addView(content);
        Runnable update = () -> {
            boolean expanded = state.expanded.contains(id);
            if (expanded && content.getChildCount() == 0) fill.accept(content);
            content.setVisibility(expanded ? View.VISIBLE : View.GONE);
            String verb = text(expanded ? R.string.gboard_patches_top_row_js_guide_examples_collapse_button
                    : R.string.gboard_patches_top_row_js_guide_examples_expand_button);
            toggle.setText((expanded ? "−   " : "+   ") + title);
            toggle.setContentDescription(verb + " · " + title + " · " + label);
        };
        toggle.setOnClickListener(
                GboardTopRowSwipeUiSafety.click("Script guide", v -> {
                    if (!state.expanded.remove(id)) state.expanded.add(id);
                    update.run();
                }));
        update.run();
    }

    void code(LinearLayout parent, String source) {
        parent.addView(buildCodeBlock(context, source, palette, null), space(8));
    }
}
