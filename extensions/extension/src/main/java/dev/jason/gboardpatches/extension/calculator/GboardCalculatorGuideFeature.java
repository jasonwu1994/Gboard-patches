package dev.jason.gboardpatches.extension.calculator;

import android.content.Context;
import android.graphics.Typeface;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import dev.jason.gboardpatches.extension.R;
import dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi;
import dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi.FilterTab;
import dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi.Palette;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract;
import dev.jason.gboardpatches.extension.settings.GboardSettingsText;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
import static dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi.dp;

/** Calculator reference inside the settings navigation stack. */
public final class GboardCalculatorGuideFeature implements GboardPatchesSettingsContract.Feature {
    private final String title;
    private final String summary;
    private final String error;

    public GboardCalculatorGuideFeature(Context context) {
        error = GboardSettingsText.get(context, R.string.gboard_patches_calculator_error_summary);
        title = GboardSettingsText.get(context, R.string.gboard_patches_calculator_limits_title);
        summary = GboardSettingsText.get(context, R.string.gboard_patches_calculator_limits_summary);
    }

    @Override public String getEntryTitle() { return title; }
    @Override public String getEntrySummary() { return summary; }

    @Override
    public GboardPatchesSettingsContract.Screen buildScreen(
            GboardPatchesSettingsContract.FeatureHost host) {
        try {
            Context context = host.getContext();
            GboardPatchesSettingsContract.CustomViewRow row =
                    new GboardPatchesSettingsContract.CustomViewRow(viewHost -> {
                        try {
                            return new GuideView(viewHost.getContext());
                        } catch (Throwable ignored) {
                            TextView fallback = new TextView(context);
                            fallback.setText(error);
                            return fallback;
                        }
                    });
            return new GboardPatchesSettingsContract.Screen(title,
                    GboardSettingsText.get(context, R.string.gboard_patches_header_badge),
                    title, summary, Collections.emptyList(),
                    Collections.singletonList(new GboardPatchesSettingsContract.Section(
                            null, null, GboardPatchesSettingsContract.SectionStyle.FULL_BLEED,
                            Collections.singletonList(row))));
        } catch (Throwable ignored) {
            return new GboardPatchesSettingsContract.Screen(title, null, title, error,
                    Collections.emptyList(), Collections.emptyList());
        }
    }

    private static final class GuideView extends LinearLayout {
        private static final String ALL = "all";
        private static final String DAILY = "daily";
        private static final String MATH = "math";
        private static final String INPUT = "input";
        private static final String LIMITS = "limits";
        private final Palette palette;
        private final HorizontalScrollView chips;
        private final LinearLayout chipRow;
        private final List<FilterTab> tabs = new ArrayList<>();
        private final List<Topic> topics = new ArrayList<>();
        private final TextView count;
        private final TextView empty;
        private String category = ALL;
        private String query = "";

        GuideView(Context context) {
            super(context);
            setOrientation(VERTICAL);
            palette = Palette.from(context);
            addView(GboardInteractiveCardsUi.buildSearchBar(context,
                    text(R.string.gboard_patches_calculator_search), "", palette, value -> {
                        try {
                            query = value.trim().toLowerCase(Locale.ROOT);
                            filter();
                        } catch (Throwable ignored) {
                            // Keep the guide open if its host has been detached.
                        }
                    }));
            chips = GboardInteractiveCardsUi.createChipScrollView(context);
            chipRow = new LinearLayout(context);
            chips.addView(chipRow, WRAP_CONTENT, WRAP_CONTENT);
            addView(chips, spaced(12));
            count = GboardInteractiveCardsUi.buildCountCaption(context, palette);
            addView(count, spaced(10));
            addTopics();
            addTab(ALL, R.string.gboard_patches_interactive_all);
            addTab(DAILY, R.string.gboard_patches_calculator_daily);
            addTab(MATH, R.string.gboard_patches_calculator_math);
            addTab(INPUT, R.string.gboard_patches_calculator_input);
            addTab(LIMITS, R.string.gboard_patches_calculator_limits);
            empty = GboardInteractiveCardsUi.buildEmptyState(context,
                    text(R.string.gboard_patches_calculator_empty), palette);
            addView(empty);
            select(ALL);
        }

        private void addTopics() {
            topic(DAILY, R.string.gboard_patches_calculator_basic_title,
                    R.string.gboard_patches_calculator_basic_body,
                    "2+3×4 → 14\n（５０＋３０）＊２ → 160\n5⋅6 → 30\n12÷3−1 → 3");
            topic(DAILY, R.string.gboard_patches_calculator_percent_title,
                    R.string.gboard_patches_calculator_percent_body,
                    "100-10%-10% → 81\n350*15% → 52.5\n50%+50% → 1");
            topic(DAILY, R.string.gboard_patches_calculator_groups_title,
                    R.string.gboard_patches_calculator_groups_body,
                    "1,000+0.5 → 1,000.5\n1000+200 → 1200");

            topic(MATH, R.string.gboard_patches_calculator_powers_title,
                    R.string.gboard_patches_calculator_powers_body,
                    "2**10 → 1024\n2^-3 → 0.125\n5² → 25\n3³ → 27");
            topic(MATH, R.string.gboard_patches_calculator_implicit_title,
                    R.string.gboard_patches_calculator_implicit_body,
                    "√16 → 4\n2π → 6.283185\n3(2+5)² → 147");
            topic(MATH, R.string.gboard_patches_calculator_scientific_title,
                    R.string.gboard_patches_calculator_scientific_body,
                    "1e3+4 → 1004\n1/10000000 → 1×10⁻⁷\n1×10⁻⁴*10000 → 1");

            topic(INPUT, R.string.gboard_patches_calculator_equals_title,
                    R.string.gboard_patches_calculator_equals_body,
                    "50%= → 0.5\nπ＝ → 3.141593\n2026/12/25= → 6.753333");
            topic(INPUT, R.string.gboard_patches_calculator_product_title,
                    R.string.gboard_patches_calculator_product_body,
                    "2 x 3 → 6\n2x3= → 6");
            topic(INPUT, R.string.gboard_patches_calculator_tail_title,
                    R.string.gboard_patches_calculator_tail_body,
                    "Total. 3+4 → 7\n1,23+4 → 27");

            topic(LIMITS, R.string.gboard_patches_calculator_size_title,
                    R.string.gboard_patches_calculator_size_body, "");
            topic(LIMITS, R.string.gboard_patches_calculator_precision_title,
                    R.string.gboard_patches_calculator_precision_body,
                    "1/3 → 0.333333\n1/800 → 0.00125");
        }

        private void addTab(String id, int label) {
            int size = 0;
            for (Topic topic : topics) {
                if (ALL.equals(id) || id.equals(topic.category)) size++;
            }
            tabs.add(new FilterTab(id, text(label) + " (" + size + ")"));
        }

        private void select(String id) {
            category = id;
            GboardInteractiveCardsUi.populateFilterChips(getContext(), chips, chipRow, tabs,
                    id, palette, selected -> {
                        try {
                            select(selected);
                        } catch (Throwable ignored) {
                            // A stale tab must not close the settings screen.
                        }
                    });
            filter();
        }

        private void filter() {
            int matches = 0;
            for (Topic topic : topics) {
                boolean visible = (ALL.equals(category) || category.equals(topic.category))
                        && topic.keywords.contains(query);
                topic.card.setVisibility(visible ? VISIBLE : GONE);
                if (visible) matches++;
            }
            count.setText(GboardSettingsText.format(getContext(),
                    R.string.gboard_patches_calculator_count, matches, topics.size()));
            empty.setVisibility(matches == 0 ? VISIBLE : GONE);
        }

        private void topic(String id, int titleId, int bodyId, String examples) {
            Context context = getContext();
            LinearLayout card = GboardInteractiveCardsUi.buildCard(context, palette);
            String heading = text(titleId);
            String body = text(bodyId);
            TextView title = new TextView(context);
            title.setText(heading);
            title.setTextSize(15);
            title.setTypeface(Typeface.DEFAULT_BOLD);
            title.setTextColor(palette.primaryText);
            card.addView(title);
            TextView explanation = new TextView(context);
            explanation.setText(body);
            explanation.setTextSize(13);
            explanation.setLineSpacing(0, 1.18f);
            explanation.setTextColor(palette.secondaryText);
            card.addView(explanation, spaced(6));
            if (!examples.isEmpty()) {
                card.addView(GboardInteractiveCardsUi.buildCodeBlock(
                        context, examples, palette, null), spaced(10));
            }
            addView(card, spaced(12));
            topics.add(new Topic(id, heading + "\n" + body + "\n" + examples, card));
        }

        private String text(int id) {
            return GboardSettingsText.get(getContext(), id);
        }

        private LayoutParams spaced(int marginDp) {
            LayoutParams params = new LayoutParams(MATCH_PARENT, WRAP_CONTENT);
            params.topMargin = dp(getContext(), marginDp);
            return params;
        }
    }

    private static final class Topic {
        final String category;
        final String keywords;
        final View card;

        Topic(String category, String keywords, View card) {
            this.category = category;
            this.keywords = keywords.toLowerCase(Locale.ROOT);
            this.card = card;
        }
    }
}
