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

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import dev.jason.gboardpatches.extension.R;
import dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract;
import dev.jason.gboardpatches.extension.settings.GboardSettingsText;

/**
 * Interactive dictionary language catalog with live keyword search, Pixel-newer vs APK-same
 * filter chips, and batched Material 3 version comparison cards (handles 890+ locales smoothly).
 */
final class GboardDictionaryLanguagesFeature implements GboardPatchesSettingsContract.Feature {
    static final String FILTER_ALL = "all";
    static final String FILTER_PIXEL_NEWER = "pixel_newer";
    static final String FILTER_SAME = "same";

    private final Context context;
    private final String initialQuery;

    GboardDictionaryLanguagesFeature(Context context, String query) {
        this.context = context;
        this.initialQuery = query != null ? query : "";
    }

    @Override
    public String getEntryTitle() {
        return text(context, R.string.language_models_dictionary_languages);
    }

    @Override
    public String getEntrySummary() {
        return text(context, R.string.language_models_dictionary_languages_help);
    }

    @Override
    public GboardPatchesSettingsContract.Screen buildScreen(
            GboardPatchesSettingsContract.FeatureHost host) {
        Context activeContext = host != null && host.getContext() != null
                ? host.getContext() : context;
        List<DictionaryEntry> entries = loadEntries(activeContext);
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

    static List<DictionaryEntry> loadEntries(Context context) {
        if (context == null) {
            return Collections.emptyList();
        }
        try {
            JSONArray list = GboardLanguageModelContentVersions.dictionaries(context);
            Locale uiLocale = context.getResources() != null
                    && context.getResources().getConfiguration() != null
                    && !context.getResources().getConfiguration().getLocales().isEmpty()
                    ? context.getResources().getConfiguration().getLocales().get(0)
                    : Locale.getDefault();
            List<DictionaryEntry> result = new ArrayList<DictionaryEntry>(list.length());
            for (int i = 0; i < list.length(); i++) {
                JSONObject item = list.getJSONObject(i);
                String tag = item.getString("locale");
                Locale language = Locale.forLanguageTag(tag);
                String display = language.getDisplayName(uiLocale);
                String english = language.getDisplayName(Locale.ENGLISH);
                long apkVersion = item.optLong("apk", -1L);
                long pixelVersion = item.optLong("pixel", -1L);
                result.add(new DictionaryEntry(
                        tag,
                        display,
                        english,
                        apkVersion >= 0 ? Long.toString(apkVersion) : String.valueOf(item.opt("apk")),
                        pixelVersion >= 0 ? Long.toString(pixelVersion) : String.valueOf(item.opt("pixel")),
                        pixelVersion > apkVersion));
            }
            return Collections.unmodifiableList(result);
        } catch (Exception unavailable) {
            return null;
        }
    }

    static List<DictionaryEntry> filterEntries(
            List<DictionaryEntry> entries,
            String filter,
            String query) {
        if (entries == null || entries.isEmpty()) {
            return Collections.emptyList();
        }
        String normalizedFilter = filter != null ? filter : FILTER_ALL;
        String needle = query != null ? query.trim().toLowerCase(Locale.ROOT) : "";
        List<DictionaryEntry> filtered = new ArrayList<DictionaryEntry>();
        for (DictionaryEntry entry : entries) {
            if (FILTER_PIXEL_NEWER.equals(normalizedFilter) && !entry.pixelNewer) {
                continue;
            }
            if (FILTER_SAME.equals(normalizedFilter) && entry.pixelNewer) {
                continue;
            }
            if (!needle.isEmpty() && !entry.matches(needle)) {
                continue;
            }
            filtered.add(entry);
        }
        return filtered;
    }

    private View buildInteractiveView(Context ctx, List<DictionaryEntry> allEntries) {
        GboardInteractiveCardsUi.Palette palette = GboardInteractiveCardsUi.Palette.from(ctx);
        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);

        if (allEntries == null) {
            root.addView(
                    GboardInteractiveCardsUi.buildEmptyState(
                            ctx, text(ctx, R.string.language_models_unavailable), palette),
                    new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT));
            return root;
        }

        int newerCount = 0;
        for (DictionaryEntry entry : allEntries) {
            if (entry.pixelNewer) {
                newerCount++;
            }
        }
        int sameCount = allEntries.size() - newerCount;

        final String[] selectedFilter = { FILTER_ALL };
        final String[] currentQuery = { initialQuery };
        final int[] renderedLimit = { GboardInteractiveCardsUi.DEFAULT_BATCH_SIZE };
        final Runnable[] renderHolder = new Runnable[1];

        // 1. Live search bar
        LinearLayout searchBar = GboardInteractiveCardsUi.buildSearchBar(
                ctx,
                text(ctx, R.string.language_models_search_hint),
                initialQuery,
                palette,
                query -> {
                    currentQuery[0] = query;
                    renderedLimit[0] = GboardInteractiveCardsUi.DEFAULT_BATCH_SIZE;
                    if (renderHolder[0] != null) {
                        renderHolder[0].run();
                    }
                });
        root.addView(searchBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // 2. Filter chips: All / Pixel newer / Same as APK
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

        // 3. Results count caption
        TextView countLabel = GboardInteractiveCardsUi.buildCountCaption(ctx, palette);
        LinearLayout.LayoutParams countParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        countParams.topMargin = GboardInteractiveCardsUi.dp(ctx, 10);
        countParams.bottomMargin = GboardInteractiveCardsUi.dp(ctx, 6);
        countParams.setMarginStart(GboardInteractiveCardsUi.dp(ctx, 4));
        root.addView(countLabel, countParams);

        // 4. Cards container
        LinearLayout cardsContainer = new LinearLayout(ctx);
        cardsContainer.setOrientation(LinearLayout.VERTICAL);
        root.addView(cardsContainer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        List<GboardInteractiveCardsUi.FilterTab> tabs = Arrays.asList(
                new GboardInteractiveCardsUi.FilterTab(
                        FILTER_ALL,
                        text(ctx, R.string.gboard_patches_interactive_all)
                                + " (" + allEntries.size() + ")"),
                new GboardInteractiveCardsUi.FilterTab(
                        FILTER_PIXEL_NEWER,
                        text(ctx, R.string.language_models_dict_filter_pixel_newer)
                                + " (" + newerCount + ")"),
                new GboardInteractiveCardsUi.FilterTab(
                        FILTER_SAME,
                        text(ctx, R.string.language_models_dict_filter_same)
                                + " (" + sameCount + ")"));

        String apkLabel = text(ctx, R.string.language_models_apk);
        String pixelNewerBadgeLabel = text(ctx, R.string.language_models_dict_filter_pixel_newer);

        renderHolder[0] = () -> {
            GboardInteractiveCardsUi.populateFilterChips(
                    ctx,
                    chipsScroll,
                    chipsRow,
                    tabs,
                    selectedFilter[0],
                    palette,
                    tabId -> {
                        selectedFilter[0] = tabId;
                        renderedLimit[0] = GboardInteractiveCardsUi.DEFAULT_BATCH_SIZE;
                        renderHolder[0].run();
                    });
            List<DictionaryEntry> visible = filterEntries(
                    allEntries, selectedFilter[0], currentQuery[0]);
            countLabel.setText(format(ctx, R.string.language_models_results_count, visible.size()));
            renderDictionaryCards(
                    ctx,
                    cardsContainer,
                    visible,
                    renderedLimit,
                    apkLabel,
                    pixelNewerBadgeLabel,
                    palette,
                    renderHolder[0]);
        };

        renderHolder[0].run();
        return root;
    }

    private static void renderDictionaryCards(
            Context ctx,
            LinearLayout container,
            List<DictionaryEntry> entries,
            int[] renderedLimit,
            String apkLabel,
            String pixelNewerBadgeLabel,
            GboardInteractiveCardsUi.Palette palette,
            Runnable onLoadMore) {
        container.removeAllViews();
        if (entries.isEmpty()) {
            container.addView(
                    GboardInteractiveCardsUi.buildEmptyState(
                            ctx, text(ctx, R.string.language_models_refine_search), palette),
                    new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT));
            return;
        }
        int count = Math.min(entries.size(), renderedLimit[0]);
        for (int index = 0; index < count; index++) {
            LinearLayout card = buildDictionaryCard(
                    ctx, entries.get(index), apkLabel, pixelNewerBadgeLabel, palette);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (index > 0) {
                params.topMargin = GboardInteractiveCardsUi.dp(ctx, 8);
            }
            container.addView(card, params);
        }
        int remaining = entries.size() - count;
        if (remaining > 0) {
            TextView showMore = GboardInteractiveCardsUi.buildShowMorePill(
                    ctx,
                    format(ctx, R.string.gboard_patches_interactive_show_more, remaining),
                    palette,
                    () -> {
                        renderedLimit[0] += GboardInteractiveCardsUi.DEFAULT_BATCH_SIZE;
                        if (onLoadMore != null) {
                            onLoadMore.run();
                        }
                    });
            LinearLayout.LayoutParams moreParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            moreParams.topMargin = GboardInteractiveCardsUi.dp(ctx, 12);
            container.addView(showMore, moreParams);
        }
    }

    private static LinearLayout buildDictionaryCard(
            Context ctx,
            DictionaryEntry entry,
            String apkLabel,
            String pixelNewerBadgeLabel,
            GboardInteractiveCardsUi.Palette palette) {
        LinearLayout card = GboardInteractiveCardsUi.buildCard(ctx, palette);

        // Header: Display Name + locale tag badge + optional Pixel newer badge
        LinearLayout headerRow = new LinearLayout(ctx);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView nameView = new TextView(ctx);
        nameView.setText(entry.displayName);
        nameView.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        nameView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        nameView.setTextColor(palette.primaryText);
        headerRow.addView(nameView, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView localeBadge = GboardInteractiveCardsUi.buildBadge(
                ctx, entry.localeTag, palette.neutralBg, palette.neutralText, true);
        LinearLayout.LayoutParams localeParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        localeParams.setMarginStart(GboardInteractiveCardsUi.dp(ctx, 8));
        headerRow.addView(localeBadge, localeParams);

        if (entry.pixelNewer) {
            TextView newerBadge = GboardInteractiveCardsUi.buildBadge(
                    ctx, pixelNewerBadgeLabel, palette.positiveBg, palette.positiveText, false);
            LinearLayout.LayoutParams newerParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            newerParams.setMarginStart(GboardInteractiveCardsUi.dp(ctx, 6));
            headerRow.addView(newerBadge, newerParams);
        }
        card.addView(headerRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Version comparison strip
        LinearLayout versionsBox = new LinearLayout(ctx);
        versionsBox.setOrientation(LinearLayout.HORIZONTAL);
        versionsBox.setGravity(Gravity.CENTER_VERTICAL);
        versionsBox.setBackground(GboardInteractiveCardsUi.roundedBox(
                palette.codeBackground,
                palette.stroke,
                GboardInteractiveCardsUi.dp(ctx, 1),
                GboardInteractiveCardsUi.dp(ctx, 10)));
        versionsBox.setPadding(
                GboardInteractiveCardsUi.dp(ctx, 12),
                GboardInteractiveCardsUi.dp(ctx, 8),
                GboardInteractiveCardsUi.dp(ctx, 12),
                GboardInteractiveCardsUi.dp(ctx, 8));

        versionsBox.addView(
                buildVersionColumn(ctx, apkLabel, entry.apkVersion, false, palette),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        versionsBox.addView(
                buildVersionColumn(ctx, "Pixel", entry.pixelVersion, entry.pixelNewer, palette),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout.LayoutParams versionsParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        versionsParams.topMargin = GboardInteractiveCardsUi.dp(ctx, 8);
        card.addView(versionsBox, versionsParams);

        return card;
    }

    private static LinearLayout buildVersionColumn(
            Context ctx,
            String label,
            String version,
            boolean highlight,
            GboardInteractiveCardsUi.Palette palette) {
        LinearLayout col = new LinearLayout(ctx);
        col.setOrientation(LinearLayout.VERTICAL);

        TextView labelView = new TextView(ctx);
        labelView.setText(label);
        labelView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        labelView.setTextColor(palette.secondaryText);
        col.addView(labelView);

        TextView versionView = new TextView(ctx);
        versionView.setText(version);
        versionView.setTypeface(Typeface.MONOSPACE, highlight ? Typeface.BOLD : Typeface.NORMAL);
        versionView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        versionView.setTextColor(highlight ? palette.positiveText : palette.codeText);
        versionView.setTextIsSelectable(true);
        col.addView(versionView);

        return col;
    }

    private static String text(Context ctx, int resId) {
        return GboardSettingsText.get(ctx, resId);
    }

    private static String format(Context ctx, int resId, Object... args) {
        return GboardSettingsText.format(ctx, resId, args);
    }

    static final class DictionaryEntry {
        final String localeTag;
        final String displayName;
        final String englishName;
        final String apkVersion;
        final String pixelVersion;
        final boolean pixelNewer;

        DictionaryEntry(String localeTag, String displayName, String englishName,
                String apkVersion, String pixelVersion, boolean pixelNewer) {
            this.localeTag = localeTag != null ? localeTag : "";
            this.displayName = displayName != null ? displayName : "";
            this.englishName = englishName != null ? englishName : "";
            this.apkVersion = apkVersion != null ? apkVersion : "";
            this.pixelVersion = pixelVersion != null ? pixelVersion : "";
            this.pixelNewer = pixelNewer;
        }

        boolean matches(String lowerQuery) {
            return localeTag.toLowerCase(Locale.ROOT).contains(lowerQuery)
                    || displayName.toLowerCase(Locale.ROOT).contains(lowerQuery)
                    || englishName.toLowerCase(Locale.ROOT).contains(lowerQuery);
        }
    }
}
