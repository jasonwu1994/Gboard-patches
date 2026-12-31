package dev.jason.gboardpatches.extension.toprowswipe;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import dev.jason.gboardpatches.extension.R;
import dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi.FilterTab;
import dev.jason.gboardpatches.extension.settings.GboardPatchesFeatureAvailability;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract.FeatureHost;

public final class GboardTopRowExamplesFeature implements GboardPatchesSettingsContract.Feature {
    private final QuickJsGuideUi.State state = new QuickJsGuideUi.State();
    private final GboardTopRowSwipeStrings entryStrings;
    private final int focus;

    public GboardTopRowExamplesFeature() { this(null); }
    public GboardTopRowExamplesFeature(Context context) { this(context, 0); }

    GboardTopRowExamplesFeature(Context context, int focus) {
        entryStrings = GboardTopRowSwipeStrings.from(context);
        this.focus = focus;
        if (focus != 0) state.expanded.add(Integer.toString(focus));
    }

    @Override public String getEntryTitle() { return entryStrings.javaScriptGuideExamplesTitle; }
    @Override public String getEntrySummary() { return entryStrings.javaScriptGuideExamplesSummary; }

    static String guideSummary(Context context, GboardTopRowSwipeStrings s) {
        return s.examplesCountLabel(QuickJsTemplate.all(context).size()) + " · " + s.javaScriptGuideExamplesSummary;
    }

    @Override public boolean isAvailable(Context context) {
        return GboardPatchesFeatureAvailability.hasFeature(
                context, GboardPatchesFeatureAvailability.FEATURE_TOP_ROW_SWIPE);
    }

    @Override public GboardPatchesSettingsContract.Screen buildScreen(FeatureHost host) {
        Context context = host == null ? null : host.getContext();
        var strings = GboardTopRowSwipeStrings.from(context);
        if (context == null) return GboardTopRowSwipeScreenBuilder.buildErrorScreen(strings);
        var items = QuickJsTemplate.all(context);
        return QuickJsGuideUi.screen(strings.javaScriptGuideExamplesTitle, strings.headerBadge,
                focus == 0 ? strings.javaScriptGuideExamplesSummary : "",
                owner -> buildView(owner != null ? owner : host, strings, items));
    }

    static List<QuickJsTemplate> filterExamples(List<QuickJsTemplate> examples, String category, String query) {
        String key = query.trim().toLowerCase(Locale.ROOT);
        List<QuickJsTemplate> visible = new ArrayList<>();
        for (var item : examples) {
            if (("all".equals(category) || String.valueOf(item.category).equals(category))
                    && (key.isEmpty() || item.matches(key))) visible.add(item);
        }
        return visible;
    }

    View buildView(FeatureHost host, GboardTopRowSwipeStrings s, List<QuickJsTemplate> items) {
        QuickJsGuideUi ui = new QuickJsGuideUi(host.getContext(), state);
        if (focus != 0) {
            for (var item : items) if (item.id == focus) return card(host, ui, s, item);
        }
        Map<Integer, Integer> counts = new LinkedHashMap<>();
        for (var item : items) counts.merge(item.category, 1, Integer::sum);
        List<FilterTab> tabs = new ArrayList<>();
        tabs.add(new FilterTab("all", s.hostApiCatAll + " (" + items.size() + ")"));
        counts.forEach((id, count) -> tabs.add(new FilterTab(String.valueOf(id), ui.text(id) + " (" + count + ")")));
        return ui.list(s.examplesSearchHint, tabs, s.examplesNoMatches, s::examplesCountLabel,
                (category, query) -> filterExamples(items, category, query),
                item -> card(host, ui, s, item));
    }

    private LinearLayout card(FeatureHost host, QuickJsGuideUi ui, GboardTopRowSwipeStrings s,
            QuickJsTemplate item) {
        LinearLayout card = ui.card(item.title, item.summary, false);
        String effects = item.category == R.string.gboard_patches_top_row_examples_cat_network
                ? (item.clipboard() ? s.hostApiCatClipboard : "")
                : QuickJsTemplateTrial.effects(ui, item);
        String meta = ui.text(item.category);
        if (item.apis.contains("requestChoice") || item.apis.contains("requestConfirmation")) {
            meta += "  ·  " + s.jsInteraction;
        }
        if (!effects.isEmpty() && !meta.contains(effects)) meta += "  ·  " + effects;
        card.addView(ui.label(meta, 13, ui.palette.accent), ui.space(8));
        ui.actions(card, ui.button(ui.text(R.string.gboard_js_try), false, () -> {
            if (ui.context instanceof Activity activity) tryTemplate(activity, item, s);
        }), ui.button(ui.text(R.string.gboard_js_add_action), true, () -> add(host, item, s)));
        ui.disclosure(card, Integer.toString(item.id), ui.text(R.string.gboard_js_code_links),
                item.code, item.title, ui.text(R.string.gboard_patches_interactive_copy), details -> {
            if (!item.sample.isBlank()) {
                details.addView(ui.label(ui.text(R.string.gboard_js_sample) + "\n" + item.sample,
                        14, ui.palette.secondaryText), ui.space(4));
            }
            String settings = item.timeoutMs + " ms" + (item.autoInput ? "  ·  " + s.editorAutoUseAllInputLabel : "");
            details.addView(ui.label(settings, 13, ui.palette.secondaryText), ui.space(6));
            if (!item.apis.isEmpty()) {
                ui.section(details, R.string.gboard_js_used_apis);
                for (String name : item.apis) {
                    ui.link(details, name, () -> GboardPatchesSettingsContract.openFeature(host,
                            new GboardTopRowHostApiDocsFeature(ui.context, name)));
                }
            }
            ui.code(details, item.code);
        });
        return card;
    }

    private static void tryTemplate(Activity activity, QuickJsTemplate item, GboardTopRowSwipeStrings s) {
        var limits = GboardTopRowSwipeSettings.readJavaScriptRuntimeLimits(activity);
        QuickJsTemplateTrial.show(activity, item, (sample, start, end) -> {
            String input = GboardTopRowSwipeSlotEditorDialog.testInputFromSelection(
                    sample, start, end, item.autoInput);
            return GboardTopRowSwipeSlotEditorDialog.testScript(activity, s, item.title,
                    item.code, input, Math.min(item.timeoutMs, limits.timeoutMaxMs),
                    new QuickJsGlobals(List.of()), limits, sample, start, end);
        });
    }

    private static void add(FeatureHost host, QuickJsTemplate item, GboardTopRowSwipeStrings s) {
        if (!(host.getContext() instanceof Activity activity) || activity.isFinishing()) return;
        var groups = GboardTopRowSwipeSettings.readGroups(activity);
        String[] names = new String[groups.size()];
        for (int i = 0; i < groups.size(); i++) names[i] = s.groupDisplayName(groups.get(i));
        new AlertDialog.Builder(activity)
                .setTitle(s.editorGroupLabel)
                .setItems(names, GboardTopRowSwipeUiSafety.dialogClick("Add action from template",
                        (dialog, i) -> new GboardTopRowSwipeSlotActions.ShowAddActionDialogAction(
                                host, s, groups.get(i).id, item).run()))
                .setNegativeButton(s.cancelButton, null)
                .show();
    }
}
