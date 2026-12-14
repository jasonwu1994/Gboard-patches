package dev.jason.gboardpatches.extension.toprowswipe;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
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

import dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi;
import dev.jason.gboardpatches.extension.settings.GboardPatchesFeatureAvailability;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract;

/**
 * Mobile-first interactive sub-screen for Custom Top Row JavaScript examples.
 * Provides live keyword search, category filter chips, collapsible horizontally-scrollable
 * code blocks, one-tap copy, and direct "Apply to slot" overwrite flow.
 */
public final class GboardTopRowExamplesFeature
        implements GboardPatchesSettingsContract.Feature {
    static final String CATEGORY_ALL = "all";
    static final String CATEGORY_BASICS = "basics";
    static final String CATEGORY_HOST_APIS = "host_apis";
    static final String CATEGORY_NETWORK = "network";
    static final String CATEGORY_UTILS = "utils";
    private static final int CODE_COLLAPSED_MAX_LINES = 3;

    private final GboardTopRowSwipeStrings entryStrings;

    public GboardTopRowExamplesFeature() {
        this(null);
    }

    public GboardTopRowExamplesFeature(Context context) {
        this.entryStrings = GboardTopRowSwipeStrings.from(context);
    }

    @Override
    public String getEntryTitle() {
        return entryStrings.javaScriptGuideExamplesTitle;
    }

    @Override
    public String getEntrySummary() {
        return entryStrings.javaScriptGuideExamplesSummary;
    }

    @Override
    public boolean isAvailable(Context context) {
        return GboardPatchesFeatureAvailability.hasFeature(
                context,
                GboardPatchesFeatureAvailability.FEATURE_TOP_ROW_SWIPE);
    }

    @Override
    public GboardPatchesSettingsContract.Screen buildScreen(
            GboardPatchesSettingsContract.FeatureHost host) {
        Context context = host != null ? host.getContext() : null;
        GboardTopRowSwipeStrings strings = GboardTopRowSwipeStrings.from(context);
        if (context == null) {
            return GboardTopRowSwipeScreenBuilder.buildErrorScreen(strings);
        }
        List<GboardTopRowSwipeSlotActions.JavaScriptExampleSnippet> allExamples =
                GboardTopRowSwipeSlotActions.buildJavaScriptExamples(strings);
        List<GboardPatchesSettingsContract.Row> rows = Collections.singletonList(
                new GboardPatchesSettingsContract.CustomViewRow(
                        viewHost -> buildInteractiveExamplesView(
                                viewHost != null && viewHost.getContext() != null
                                        ? viewHost.getContext() : context,
                                viewHost != null ? viewHost : host,
                                strings,
                                allExamples)));
        return new GboardPatchesSettingsContract.Screen(
                strings.javaScriptGuideExamplesDialogTitle,
                strings.headerBadge,
                strings.javaScriptGuideExamplesDialogTitle,
                strings.javaScriptGuideExamplesSummary,
                Collections.emptyList(),
                Collections.singletonList(new GboardPatchesSettingsContract.Section(
                        null,
                        null,
                        GboardPatchesSettingsContract.SectionStyle.FULL_BLEED,
                        rows)),
                GboardPatchesSettingsContract.RefreshPolicy.none(),
                GboardPatchesSettingsContract.PanelStyle.FLAT);
    }

    static List<GboardTopRowSwipeSlotActions.JavaScriptExampleSnippet> filterExamples(
            List<GboardTopRowSwipeSlotActions.JavaScriptExampleSnippet> examples,
            String category,
            String query) {
        if (examples == null || examples.isEmpty()) {
            return Collections.emptyList();
        }
        String normalizedCategory = category != null ? category : CATEGORY_ALL;
        String normalizedQuery = query != null ? query.trim().toLowerCase(Locale.ROOT) : "";
        List<GboardTopRowSwipeSlotActions.JavaScriptExampleSnippet> filtered =
                new ArrayList<GboardTopRowSwipeSlotActions.JavaScriptExampleSnippet>();
        for (GboardTopRowSwipeSlotActions.JavaScriptExampleSnippet example : examples) {
            if (!CATEGORY_ALL.equals(normalizedCategory)
                    && !normalizedCategory.equals(example.category)) {
                continue;
            }
            if (!normalizedQuery.isEmpty() && !matchesQuery(example, normalizedQuery)) {
                continue;
            }
            filtered.add(example);
        }
        return filtered;
    }

    private static boolean matchesQuery(
            GboardTopRowSwipeSlotActions.JavaScriptExampleSnippet example,
            String lowerQuery) {
        return example.title.toLowerCase(Locale.ROOT).contains(lowerQuery)
                || example.summary.toLowerCase(Locale.ROOT).contains(lowerQuery)
                || example.code.toLowerCase(Locale.ROOT).contains(lowerQuery)
                || example.category.toLowerCase(Locale.ROOT).contains(lowerQuery);
    }

    private View buildInteractiveExamplesView(
            Context context,
            GboardPatchesSettingsContract.FeatureHost host,
            GboardTopRowSwipeStrings strings,
            List<GboardTopRowSwipeSlotActions.JavaScriptExampleSnippet> allExamples) {
        GboardInteractiveCardsUi.Palette palette = GboardInteractiveCardsUi.Palette.from(context);
        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);

        final String[] selectedCategory = { CATEGORY_ALL };
        final String[] currentQuery = { "" };
        final Runnable[] renderHolder = new Runnable[1];

        // 1. Live search bar
        LinearLayout searchBar = GboardInteractiveCardsUi.buildSearchBar(
                context,
                strings.examplesSearchHint,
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

        // 2. Category filter chips
        HorizontalScrollView chipsScroll = GboardInteractiveCardsUi.createChipScrollView(context);
        LinearLayout chipsRow = new LinearLayout(context);
        chipsRow.setOrientation(LinearLayout.HORIZONTAL);
        chipsRow.setGravity(Gravity.CENTER_VERTICAL);
        chipsScroll.addView(chipsRow, new HorizontalScrollView.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams chipsParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        chipsParams.topMargin = GboardInteractiveCardsUi.dp(context, 12);
        root.addView(chipsScroll, chipsParams);

        // 3. Result count caption
        TextView countLabel = GboardInteractiveCardsUi.buildCountCaption(context, palette);
        LinearLayout.LayoutParams countParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        countParams.topMargin = GboardInteractiveCardsUi.dp(context, 10);
        countParams.bottomMargin = GboardInteractiveCardsUi.dp(context, 6);
        countParams.setMarginStart(GboardInteractiveCardsUi.dp(context, 4));
        root.addView(countLabel, countParams);

        // 4. Cards container
        LinearLayout cardsContainer = new LinearLayout(context);
        cardsContainer.setOrientation(LinearLayout.VERTICAL);
        root.addView(cardsContainer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        List<GboardInteractiveCardsUi.FilterTab> tabs = buildCategoryTabs(allExamples, strings);

        renderHolder[0] = () -> {
            GboardInteractiveCardsUi.populateFilterChips(
                    context,
                    chipsScroll,
                    chipsRow,
                    tabs,
                    selectedCategory[0],
                    palette,
                    tabId -> {
                        selectedCategory[0] = tabId;
                        renderHolder[0].run();
                    });
            List<GboardTopRowSwipeSlotActions.JavaScriptExampleSnippet> visible =
                    filterExamples(allExamples, selectedCategory[0], currentQuery[0]);
            countLabel.setText(strings.examplesCountLabel(visible.size()));
            renderExampleCards(context, host, cardsContainer, visible, strings, palette);
        };

        renderHolder[0].run();
        return root;
    }

    private static List<GboardInteractiveCardsUi.FilterTab> buildCategoryTabs(
            List<GboardTopRowSwipeSlotActions.JavaScriptExampleSnippet> allExamples,
            GboardTopRowSwipeStrings strings) {
        int basics = 0;
        int hostApis = 0;
        int network = 0;
        int utils = 0;
        for (GboardTopRowSwipeSlotActions.JavaScriptExampleSnippet item : allExamples) {
            if (CATEGORY_BASICS.equals(item.category)) {
                basics++;
            } else if (CATEGORY_HOST_APIS.equals(item.category)) {
                hostApis++;
            } else if (CATEGORY_NETWORK.equals(item.category)) {
                network++;
            } else if (CATEGORY_UTILS.equals(item.category)) {
                utils++;
            }
        }
        return Arrays.asList(
                new GboardInteractiveCardsUi.FilterTab(
                        CATEGORY_ALL, strings.hostApiCatAll + " (" + allExamples.size() + ")"),
                new GboardInteractiveCardsUi.FilterTab(
                        CATEGORY_BASICS, strings.examplesCatBasics + " (" + basics + ")"),
                new GboardInteractiveCardsUi.FilterTab(
                        CATEGORY_HOST_APIS, strings.examplesCatHostApis + " (" + hostApis + ")"),
                new GboardInteractiveCardsUi.FilterTab(
                        CATEGORY_NETWORK, strings.examplesCatNetwork + " (" + network + ")"),
                new GboardInteractiveCardsUi.FilterTab(
                        CATEGORY_UTILS, strings.examplesCatUtils + " (" + utils + ")"));
    }

    private static void renderExampleCards(
            Context context,
            GboardPatchesSettingsContract.FeatureHost host,
            LinearLayout container,
            List<GboardTopRowSwipeSlotActions.JavaScriptExampleSnippet> examples,
            GboardTopRowSwipeStrings strings,
            GboardInteractiveCardsUi.Palette palette) {
        container.removeAllViews();
        if (examples.isEmpty()) {
            container.addView(
                    GboardInteractiveCardsUi.buildEmptyState(
                            context, strings.examplesNoMatches, palette),
                    new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT));
            return;
        }
        for (int index = 0; index < examples.size(); index++) {
            LinearLayout card = buildExampleCard(
                    context, host, examples.get(index), strings, palette);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (index > 0) {
                params.topMargin = GboardInteractiveCardsUi.dp(context, 10);
            }
            container.addView(card, params);
        }
    }

    private static LinearLayout buildExampleCard(
            Context context,
            GboardPatchesSettingsContract.FeatureHost host,
            GboardTopRowSwipeSlotActions.JavaScriptExampleSnippet example,
            GboardTopRowSwipeStrings strings,
            GboardInteractiveCardsUi.Palette palette) {
        LinearLayout card = GboardInteractiveCardsUi.buildCard(context, palette);

        // Header: Title + category badge
        LinearLayout headerRow = new LinearLayout(context);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView titleView = new TextView(context);
        titleView.setText(example.title);
        titleView.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        titleView.setTextColor(palette.primaryText);
        headerRow.addView(titleView, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView categoryBadge = GboardInteractiveCardsUi.buildBadge(
                context,
                categoryLabel(example.category, strings),
                palette.accentContainer,
                palette.onAccentContainer,
                false);
        LinearLayout.LayoutParams badgeParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        badgeParams.setMarginStart(GboardInteractiveCardsUi.dp(context, 8));
        headerRow.addView(categoryBadge, badgeParams);
        card.addView(headerRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Summary
        if (!TextUtils.isEmpty(example.summary)) {
            TextView summaryView = new TextView(context);
            summaryView.setText(example.summary);
            summaryView.setTextColor(palette.secondaryText);
            summaryView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
            summaryView.setLineSpacing(0f, 1.18f);
            LinearLayout.LayoutParams summaryParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            summaryParams.topMargin = GboardInteractiveCardsUi.dp(context, 6);
            card.addView(summaryView, summaryParams);
        }

        // Code block (collapsible if > 3 lines)
        TextView[] codeTextHolder = new TextView[1];
        HorizontalScrollView codeScroll = GboardInteractiveCardsUi.buildCodeBlock(
                context, example.code, palette, codeTextHolder);
        LinearLayout.LayoutParams codeParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        codeParams.topMargin = GboardInteractiveCardsUi.dp(context, 10);
        card.addView(codeScroll, codeParams);

        TextView codeView = codeTextHolder[0];
        boolean collapsible = example.codeLineCount() > CODE_COLLAPSED_MAX_LINES;
        if (collapsible && codeView != null) {
            codeView.setMaxLines(CODE_COLLAPSED_MAX_LINES);
            TextView toggleLink = new TextView(context);
            toggleLink.setText(strings.javaScriptGuideExamplesExpandButton);
            toggleLink.setTextColor(palette.accent);
            toggleLink.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            toggleLink.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            toggleLink.setPadding(
                    GboardInteractiveCardsUi.dp(context, 4),
                    GboardInteractiveCardsUi.dp(context, 6),
                    GboardInteractiveCardsUi.dp(context, 8),
                    GboardInteractiveCardsUi.dp(context, 2));
            toggleLink.setBackground(GboardInteractiveCardsUi.rippleBox(
                    Color.TRANSPARENT, Color.TRANSPARENT, 0,
                    GboardInteractiveCardsUi.dp(context, 8), palette.ripple));
            toggleLink.setOnClickListener(GboardTopRowSwipeUiSafety.click("GboardTopRowExamplesFeature setOnClickListener", view -> {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                boolean expanded = codeView.getMaxLines() > CODE_COLLAPSED_MAX_LINES;
                if (expanded) {
                    codeView.setMaxLines(CODE_COLLAPSED_MAX_LINES);
                    toggleLink.setText(strings.javaScriptGuideExamplesExpandButton);
                } else {
                    codeView.setMaxLines(Integer.MAX_VALUE);
                    toggleLink.setText(strings.javaScriptGuideExamplesCollapseButton);
                }
            }));
            LinearLayout.LayoutParams toggleParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            toggleParams.topMargin = GboardInteractiveCardsUi.dp(context, 4);
            card.addView(toggleLink, toggleParams);
        }

        // Action pills: Copy to clipboard + Apply to slot
        LinearLayout actionRow = new LinearLayout(context);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        actionRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams actionRowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        actionRowParams.topMargin = GboardInteractiveCardsUi.dp(context, 10);

        TextView copyPill = GboardInteractiveCardsUi.buildActionPill(
                context, strings.javaScriptGuideExamplesCopyButton, false, palette);
        copyPill.setMinimumHeight(GboardInteractiveCardsUi.dp(context, 38));
        copyPill.setOnClickListener(GboardTopRowSwipeUiSafety.click("GboardTopRowExamplesFeature setOnClickListener", view -> {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            GboardInteractiveCardsUi.copyToClipboard(
                    context,
                    example.title,
                    example.code,
                    String.format(strings.javaScriptGuideExamplesCopiedFormat, example.title),
                    strings.javaScriptGuideExamplesClipboardUnavailable);
        }));
        actionRow.addView(copyPill, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView applyPill = GboardInteractiveCardsUi.buildActionPill(
                context, strings.javaScriptGuideExamplesApplyButton, true, palette);
        applyPill.setMinimumHeight(GboardInteractiveCardsUi.dp(context, 38));
        applyPill.setOnClickListener(GboardTopRowSwipeUiSafety.click("GboardTopRowExamplesFeature setOnClickListener", view -> {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            Activity activity = context instanceof Activity ? (Activity) context : null;
            if (activity != null) {
                GboardTopRowSwipeSlotActions.showApplyExampleToSlotDialog(
                        activity, host, example, strings);
            }
        }));
        LinearLayout.LayoutParams applyParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        applyParams.setMarginStart(GboardInteractiveCardsUi.dp(context, 8));
        actionRow.addView(applyPill, applyParams);
        card.addView(actionRow, actionRowParams);

        return card;
    }

    private static String categoryLabel(String category, GboardTopRowSwipeStrings strings) {
        if (CATEGORY_BASICS.equals(category)) {
            return strings.examplesCatBasics;
        }
        if (CATEGORY_HOST_APIS.equals(category)) {
            return strings.examplesCatHostApis;
        }
        if (CATEGORY_NETWORK.equals(category)) {
            return strings.examplesCatNetwork;
        }
        if (CATEGORY_UTILS.equals(category)) {
            return strings.examplesCatUtils;
        }
        return strings.hostApiCatAll;
    }
}
