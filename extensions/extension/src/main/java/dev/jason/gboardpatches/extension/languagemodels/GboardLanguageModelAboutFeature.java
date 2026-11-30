package dev.jason.gboardpatches.extension.languagemodels;

import android.content.Context;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import dev.jason.gboardpatches.extension.R;
import dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi;
import dev.jason.gboardpatches.extension.settings.GboardPatchesFeatureAvailability;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract;
import dev.jason.gboardpatches.extension.settings.GboardSettingsText;

/**
 * Interactive reference screen for the 9 Gboard language model families.
 * Moves the 9 long explanation rows off the main Language Models settings screen into a
 * searchable, group-filterable Material 3 card reference page.
 */
final class GboardLanguageModelAboutFeature implements GboardPatchesSettingsContract.Feature {
    static final String GROUP_ALL = "all";
    static final String GROUP_SUGGESTIONS = "suggestions";
    static final String GROUP_CORRECTION = "correction";
    static final String GROUP_AUXILIARY = "auxiliary";

    private final Context context;

    GboardLanguageModelAboutFeature(Context context) {
        this.context = context;
    }

    @Override
    public String getEntryTitle() {
        return text(context, R.string.language_models_about);
    }

    @Override
    public String getEntrySummary() {
        return text(context, R.string.language_models_about_summary);
    }

    @Override
    public boolean isAvailable(Context ctx) {
        return GboardPatchesFeatureAvailability.hasFeature(
                ctx, GboardPatchesFeatureAvailability.FEATURE_LANGUAGE_MODELS);
    }

    @Override
    public GboardPatchesSettingsContract.Screen buildScreen(
            GboardPatchesSettingsContract.FeatureHost host) {
        Context activeContext = host != null && host.getContext() != null
                ? host.getContext() : context;
        List<ModelAboutEntry> entries = buildCatalog(activeContext);
        List<GboardPatchesSettingsContract.Row> rows = Collections.singletonList(
                new GboardPatchesSettingsContract.CustomViewRow(
                        viewHost -> buildInteractiveView(
                                viewHost != null && viewHost.getContext() != null
                                        ? viewHost.getContext() : activeContext,
                                entries)));
        return new GboardPatchesSettingsContract.Screen(
                getEntryTitle(),
                "",
                getEntryTitle(),
                getEntrySummary(),
                Collections.emptyList(),
                Collections.singletonList(new GboardPatchesSettingsContract.Section(
                        null,
                        null,
                        GboardPatchesSettingsContract.SectionStyle.FULL_BLEED,
                        rows)),
                GboardPatchesSettingsContract.RefreshPolicy.none(),
                GboardPatchesSettingsContract.PanelStyle.FLAT);
    }

    static List<ModelAboutEntry> buildCatalog(Context ctx) {
        String suggestions = text(ctx, R.string.language_models_group_suggestions);
        String correction = text(ctx, R.string.language_models_group_correction);
        String auxiliary = text(ctx, R.string.language_models_group_auxiliary);
        List<ModelAboutEntry> list = new ArrayList<ModelAboutEntry>(9);
        list.add(new ModelAboutEntry(
                GROUP_SUGGESTIONS, suggestions,
                text(ctx, R.string.language_models_hmm_about_title),
                text(ctx, R.string.language_models_hmm_help),
                text(ctx, R.string.language_models_hmm_about)));
        list.add(new ModelAboutEntry(
                GROUP_SUGGESTIONS, suggestions,
                text(ctx, R.string.language_models_delight_about_title),
                text(ctx, R.string.language_models_delight_help),
                text(ctx, R.string.language_models_delight_about)));
        list.add(new ModelAboutEntry(
                GROUP_SUGGESTIONS, suggestions,
                text(ctx, R.string.language_models_nwp_about_title),
                text(ctx, R.string.language_models_nwp_help),
                text(ctx, R.string.language_models_nwp_about)));
        list.add(new ModelAboutEntry(
                GROUP_SUGGESTIONS, suggestions,
                text(ctx, R.string.language_models_mozc_about_title),
                text(ctx, R.string.language_models_mozc_help),
                text(ctx, R.string.language_models_mozc_about)));
        list.add(new ModelAboutEntry(
                GROUP_CORRECTION, correction,
                text(ctx, R.string.language_models_key_correction_about_title),
                text(ctx, R.string.language_models_key_correction_help),
                text(ctx, R.string.language_models_key_correction_about)));
        list.add(new ModelAboutEntry(
                GROUP_CORRECTION, correction,
                text(ctx, R.string.language_models_mozc_spell_about_title),
                text(ctx, R.string.language_models_mozc_spell_help),
                text(ctx, R.string.language_models_mozc_spell_about)));
        list.add(new ModelAboutEntry(
                GROUP_CORRECTION, correction,
                text(ctx, R.string.language_models_grammar_about_title),
                text(ctx, R.string.language_models_grammar_help),
                text(ctx, R.string.language_models_grammar_about)));
        list.add(new ModelAboutEntry(
                GROUP_AUXILIARY, auxiliary,
                text(ctx, R.string.language_models_saft_about_title),
                text(ctx, R.string.language_models_saft_help),
                text(ctx, R.string.language_models_saft_about)));
        list.add(new ModelAboutEntry(
                GROUP_AUXILIARY, auxiliary,
                text(ctx, R.string.language_models_langid_about_title),
                text(ctx, R.string.language_models_langid_help),
                text(ctx, R.string.language_models_langid_about)));
        return Collections.unmodifiableList(list);
    }

    static List<ModelAboutEntry> filterCatalog(
            List<ModelAboutEntry> entries,
            String groupId,
            String query) {
        if (entries == null || entries.isEmpty()) {
            return Collections.emptyList();
        }
        String normalizedGroup = groupId != null ? groupId : GROUP_ALL;
        String needle = query != null ? query.trim().toLowerCase(Locale.ROOT) : "";
        List<ModelAboutEntry> filtered = new ArrayList<ModelAboutEntry>();
        for (ModelAboutEntry entry : entries) {
            if (!GROUP_ALL.equals(normalizedGroup) && !normalizedGroup.equals(entry.groupId)) {
                continue;
            }
            if (!needle.isEmpty() && !entry.matches(needle)) {
                continue;
            }
            filtered.add(entry);
        }
        return filtered;
    }

    private View buildInteractiveView(Context ctx, List<ModelAboutEntry> allEntries) {
        GboardInteractiveCardsUi.Palette palette = GboardInteractiveCardsUi.Palette.from(ctx);
        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);

        final String[] selectedGroup = { GROUP_ALL };
        final String[] currentQuery = { "" };
        final Runnable[] renderHolder = new Runnable[1];

        LinearLayout searchBar = GboardInteractiveCardsUi.buildSearchBar(
                ctx,
                text(ctx, R.string.language_models_about_search_hint),
                "",
                palette,
                query -> {
                    currentQuery[0] = query;
                    if (renderHolder[0] != null) {
                        renderHolder[0].run();
                    }
                });
        root.addView(searchBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        HorizontalScrollView chipsScroll = GboardInteractiveCardsUi.createChipScrollView(ctx);
        LinearLayout chipsRow = new LinearLayout(ctx);
        chipsRow.setOrientation(LinearLayout.HORIZONTAL);
        chipsRow.setGravity(Gravity.CENTER_VERTICAL);
        chipsScroll.addView(chipsRow, new HorizontalScrollView.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams chipsParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        chipsParams.topMargin = GboardInteractiveCardsUi.dp(ctx, 12);
        root.addView(chipsScroll, chipsParams);

        TextView countLabel = GboardInteractiveCardsUi.buildCountCaption(ctx, palette);
        LinearLayout.LayoutParams countParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        countParams.topMargin = GboardInteractiveCardsUi.dp(ctx, 10);
        countParams.bottomMargin = GboardInteractiveCardsUi.dp(ctx, 6);
        countParams.setMarginStart(GboardInteractiveCardsUi.dp(ctx, 4));
        root.addView(countLabel, countParams);

        LinearLayout cardsContainer = new LinearLayout(ctx);
        cardsContainer.setOrientation(LinearLayout.VERTICAL);
        root.addView(cardsContainer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        List<GboardInteractiveCardsUi.FilterTab> tabs = Arrays.asList(
                new GboardInteractiveCardsUi.FilterTab(
                        GROUP_ALL,
                        text(ctx, R.string.gboard_patches_interactive_all) + " (9)"),
                new GboardInteractiveCardsUi.FilterTab(
                        GROUP_SUGGESTIONS,
                        text(ctx, R.string.language_models_group_suggestions) + " (4)"),
                new GboardInteractiveCardsUi.FilterTab(
                        GROUP_CORRECTION,
                        text(ctx, R.string.language_models_group_correction) + " (3)"),
                new GboardInteractiveCardsUi.FilterTab(
                        GROUP_AUXILIARY,
                        text(ctx, R.string.language_models_group_auxiliary) + " (2)"));

        renderHolder[0] = () -> {
            GboardInteractiveCardsUi.populateFilterChips(
                    ctx,
                    chipsScroll,
                    chipsRow,
                    tabs,
                    selectedGroup[0],
                    palette,
                    tabId -> {
                        selectedGroup[0] = tabId;
                        renderHolder[0].run();
                    });
            List<ModelAboutEntry> visible = filterCatalog(
                    allEntries, selectedGroup[0], currentQuery[0]);
            countLabel.setText(format(ctx, R.string.language_models_about_count, visible.size()));
            renderAboutCards(ctx, cardsContainer, visible, palette);
        };

        renderHolder[0].run();
        return root;
    }

    private static void renderAboutCards(
            Context ctx,
            LinearLayout container,
            List<ModelAboutEntry> entries,
            GboardInteractiveCardsUi.Palette palette) {
        container.removeAllViews();
        if (entries.isEmpty()) {
            container.addView(
                    GboardInteractiveCardsUi.buildEmptyState(
                            ctx, text(ctx, R.string.language_models_about_no_matches), palette),
                    new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT));
            return;
        }
        for (int index = 0; index < entries.size(); index++) {
            LinearLayout card = buildAboutCard(ctx, entries.get(index), palette);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (index > 0) {
                params.topMargin = GboardInteractiveCardsUi.dp(ctx, 10);
            }
            container.addView(card, params);
        }
    }

    private static LinearLayout buildAboutCard(
            Context ctx,
            ModelAboutEntry entry,
            GboardInteractiveCardsUi.Palette palette) {
        LinearLayout card = GboardInteractiveCardsUi.buildCard(ctx, palette);

        // Header: Model title + group badge
        LinearLayout headerRow = new LinearLayout(ctx);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView titleView = new TextView(ctx);
        titleView.setText(entry.title);
        titleView.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        titleView.setTextColor(palette.accent);
        headerRow.addView(titleView, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        int badgeBg = badgeBgForGroup(entry.groupId, palette);
        int badgeText = badgeTextForGroup(entry.groupId, palette);
        TextView groupBadge = GboardInteractiveCardsUi.buildBadge(
                ctx, entry.groupLabel, badgeBg, badgeText, false);
        LinearLayout.LayoutParams badgeParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        badgeParams.setMarginStart(GboardInteractiveCardsUi.dp(ctx, 8));
        headerRow.addView(groupBadge, badgeParams);
        card.addView(headerRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Short summary pill / subtitle
        if (!entry.summary.isEmpty()) {
            TextView summaryView = new TextView(ctx);
            summaryView.setText(entry.summary);
            summaryView.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            summaryView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            summaryView.setTextColor(palette.secondaryText);
            LinearLayout.LayoutParams summaryParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            summaryParams.topMargin = GboardInteractiveCardsUi.dp(ctx, 5);
            card.addView(summaryView, summaryParams);
        }

        // Full details
        TextView detailsView = new TextView(ctx);
        detailsView.setText(entry.details);
        detailsView.setTextColor(palette.primaryText);
        detailsView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        detailsView.setLineSpacing(0f, 1.22f);
        LinearLayout.LayoutParams detailsParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        detailsParams.topMargin = GboardInteractiveCardsUi.dp(ctx, 8);
        card.addView(detailsView, detailsParams);

        return card;
    }

    private static int badgeBgForGroup(String groupId, GboardInteractiveCardsUi.Palette palette) {
        if (GROUP_CORRECTION.equals(groupId)) {
            return palette.warningBg;
        }
        if (GROUP_AUXILIARY.equals(groupId)) {
            return palette.neutralBg;
        }
        return palette.accentContainer;
    }

    private static int badgeTextForGroup(String groupId, GboardInteractiveCardsUi.Palette palette) {
        if (GROUP_CORRECTION.equals(groupId)) {
            return palette.warningText;
        }
        if (GROUP_AUXILIARY.equals(groupId)) {
            return palette.neutralText;
        }
        return palette.onAccentContainer;
    }

    private static String text(Context ctx, int resId) {
        return GboardSettingsText.get(ctx, resId);
    }

    private static String format(Context ctx, int resId, Object... args) {
        return GboardSettingsText.format(ctx, resId, args);
    }

    static final class ModelAboutEntry {
        final String groupId;
        final String groupLabel;
        final String title;
        final String summary;
        final String details;

        ModelAboutEntry(String groupId, String groupLabel, String title,
                String summary, String details) {
            this.groupId = groupId != null ? groupId : "";
            this.groupLabel = groupLabel != null ? groupLabel : "";
            this.title = title != null ? title : "";
            this.summary = summary != null ? summary : "";
            this.details = details != null ? details : "";
        }

        boolean matches(String lowerQuery) {
            return title.toLowerCase(Locale.ROOT).contains(lowerQuery)
                    || summary.toLowerCase(Locale.ROOT).contains(lowerQuery)
                    || details.toLowerCase(Locale.ROOT).contains(lowerQuery)
                    || groupLabel.toLowerCase(Locale.ROOT).contains(lowerQuery);
        }
    }
}
