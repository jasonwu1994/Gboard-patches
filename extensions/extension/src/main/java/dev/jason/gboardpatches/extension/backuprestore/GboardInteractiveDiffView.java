package dev.jason.gboardpatches.extension.backuprestore;

import android.content.Context;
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
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import dev.jason.gboardpatches.extension.R;
import dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi;
import dev.jason.gboardpatches.extension.settings.GboardSettingsText;

/**
 * Shared interactive diff viewer used by Backup Restore preview, Restore result,
 * and Flag Store semantic diff pages.
 */
public final class GboardInteractiveDiffView {
    public static final String CATEGORY_ALL = "all";

    public enum Tone {
        ADDED,
        CHANGED,
        REMOVED,
        ATTENTION,
        RESTORED
    }

    public static final class DiffItem {
        public final String key;
        public final String categoryId;
        public final String badgeLabel;
        public final Tone tone;
        public final String oldLabel;
        public final String oldValue;
        public final String newLabel;
        public final String newValue;
        public final String note;
        public final String copyText;
        private String lowerKey;
        private String lowerOldValue;
        private String lowerNewValue;
        private String lowerNote;

        public DiffItem(
                String key,
                String categoryId,
                String badgeLabel,
                Tone tone,
                String oldLabel,
                String oldValue,
                String newLabel,
                String newValue,
                String note,
                String copyText) {
            this.key = key != null ? key : "";
            this.categoryId = categoryId != null ? categoryId : CATEGORY_ALL;
            this.badgeLabel = badgeLabel != null ? badgeLabel : "";
            this.tone = tone != null ? tone : Tone.CHANGED;
            this.oldLabel = oldLabel != null ? oldLabel : "";
            this.oldValue = oldValue;
            this.newLabel = newLabel != null ? newLabel : "";
            this.newValue = newValue;
            this.note = note != null ? note : "";
            this.copyText = copyText != null ? copyText : this.key;
        }

        public boolean matches(String lowerQuery) {
            if (lowerKey == null) {
                lowerKey = key.toLowerCase(Locale.ROOT);
            }
            if (lowerKey.contains(lowerQuery)) {
                return true;
            }
            if (oldValue != null) {
                if (lowerOldValue == null) {
                    lowerOldValue = oldValue.toLowerCase(Locale.ROOT);
                }
                if (lowerOldValue.contains(lowerQuery)) {
                    return true;
                }
            }
            if (newValue != null) {
                if (lowerNewValue == null) {
                    lowerNewValue = newValue.toLowerCase(Locale.ROOT);
                }
                if (lowerNewValue.contains(lowerQuery)) {
                    return true;
                }
            }
            if (!note.isEmpty()) {
                if (lowerNote == null) {
                    lowerNote = note.toLowerCase(Locale.ROOT);
                }
                return lowerNote.contains(lowerQuery);
            }
            return false;
        }
    }

    private static final int MAX_DISPLAY_VALUE_CHARS = 2048;
    private static volatile Typeface cachedSansSerifMedium;

    private static Typeface sansSerifMedium() {
        Typeface existing = cachedSansSerifMedium;
        if (existing != null) {
            return existing;
        }
        Typeface created = Typeface.create("sans-serif-medium", Typeface.NORMAL);
        cachedSansSerifMedium = created;
        return created;
    }

    private GboardInteractiveDiffView() {
    }

    public static List<DiffItem> filterItems(
            List<DiffItem> items,
            String categoryId,
            String query) {
        if (items == null || items.isEmpty()) {
            return Collections.emptyList();
        }
        String normalizedCategory = categoryId != null ? categoryId : CATEGORY_ALL;
        String needle = query != null ? query.trim().toLowerCase(Locale.ROOT) : "";
        List<DiffItem> filtered = new ArrayList<DiffItem>();
        for (DiffItem item : items) {
            if (!CATEGORY_ALL.equals(normalizedCategory)
                    && !normalizedCategory.equals(item.categoryId)) {
                continue;
            }
            if (!needle.isEmpty() && !item.matches(needle)) {
                continue;
            }
            filtered.add(item);
        }
        return filtered;
    }

    public static View build(
            Context context,
            List<DiffItem> allItems,
            List<GboardInteractiveCardsUi.FilterTab> filterTabs,
            String emptyListMessage,
            String noMatchMessage) {
        GboardInteractiveCardsUi.Palette palette = GboardInteractiveCardsUi.Palette.from(context);
        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(0, GboardInteractiveCardsUi.dp(context, 14), 0, 0);

        if (allItems == null || allItems.isEmpty()) {
            root.addView(
                    GboardInteractiveCardsUi.buildEmptyState(context, emptyListMessage, palette),
                    new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT));
            return root;
        }

        final String[] selectedCategory = { CATEGORY_ALL };
        final String[] currentQuery = { "" };
        final int[] renderedLimit = { GboardInteractiveCardsUi.DEFAULT_BATCH_SIZE };
        final Runnable[] renderHolder = new Runnable[1];

        // 1. Live search bar
        LinearLayout searchBar = GboardInteractiveCardsUi.buildSearchBar(
                context,
                GboardSettingsText.get(context, R.string.gboard_patches_diff_search_hint),
                "",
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

        // 2. Status filter chips (when > 1 tab)
        HorizontalScrollView chipsScroll = null;
        LinearLayout chipsRow = null;
        if (filterTabs != null && filterTabs.size() > 1) {
            chipsScroll = GboardInteractiveCardsUi.createChipScrollView(context);
            chipsRow = new LinearLayout(context);
            chipsRow.setOrientation(LinearLayout.HORIZONTAL);
            chipsRow.setGravity(Gravity.CENTER_VERTICAL);
            chipsScroll.addView(chipsRow, new HorizontalScrollView.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout.LayoutParams chipsParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            chipsParams.topMargin = GboardInteractiveCardsUi.dp(context, 12);
            root.addView(chipsScroll, chipsParams);
        }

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

        final HorizontalScrollView finalChipsScroll = chipsScroll;
        final LinearLayout finalChipsRow = chipsRow;
        final String copyLabel = GboardSettingsText.get(
                context, R.string.gboard_patches_interactive_copy);
        final Runnable[] renderChipsHolder = new Runnable[1];

        renderHolder[0] = () -> {
            List<DiffItem> visible = filterItems(
                    allItems, selectedCategory[0], currentQuery[0]);
            countLabel.setText(GboardSettingsText.format(
                    context, R.string.gboard_patches_diff_count, visible.size()));
            renderCards(
                    context,
                    cardsContainer,
                    visible,
                    renderedLimit,
                    noMatchMessage,
                    copyLabel,
                    palette);
        };

        renderChipsHolder[0] = () -> {
            if (finalChipsRow != null && filterTabs != null) {
                GboardInteractiveCardsUi.populateFilterChips(
                        context,
                        finalChipsScroll,
                        finalChipsRow,
                        filterTabs,
                        selectedCategory[0],
                        palette,
                        tabId -> {
                            selectedCategory[0] = tabId;
                            renderedLimit[0] = GboardInteractiveCardsUi.DEFAULT_BATCH_SIZE;
                            renderChipsHolder[0].run();
                            renderHolder[0].run();
                        });
            }
        };

        renderChipsHolder[0].run();
        renderHolder[0].run();
        return root;
    }

    private static void renderCards(
            Context context,
            LinearLayout container,
            List<DiffItem> items,
            int[] renderedLimit,
            String noMatchMessage,
            String copyLabel,
            GboardInteractiveCardsUi.Palette palette) {
        container.removeAllViews();
        if (items.isEmpty()) {
            container.addView(
                    GboardInteractiveCardsUi.buildEmptyState(context, noMatchMessage, palette),
                    new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT));
            return;
        }
        appendCardsBatch(context, container, items, 0, renderedLimit, copyLabel, palette);
    }

    private static void appendCardsBatch(
            Context context,
            LinearLayout container,
            List<DiffItem> items,
            int startIndex,
            int[] renderedLimit,
            String copyLabel,
            GboardInteractiveCardsUi.Palette palette) {
        int endIndex = Math.min(items.size(), renderedLimit[0]);
        for (int index = startIndex; index < endIndex; index++) {
            LinearLayout card = buildDiffCard(context, items.get(index), copyLabel, palette);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (index > 0) {
                params.topMargin = GboardInteractiveCardsUi.dp(context, 8);
            }
            container.addView(card, params);
        }
        int remaining = items.size() - endIndex;
        if (remaining > 0) {
            final TextView[] pillHolder = new TextView[1];
            TextView showMore = GboardInteractiveCardsUi.buildShowMorePill(
                    context,
                    GboardSettingsText.format(
                            context, R.string.gboard_patches_interactive_show_more, remaining),
                    palette,
                    () -> {
                        if (pillHolder[0] != null) {
                            container.removeView(pillHolder[0]);
                        }
                        renderedLimit[0] += GboardInteractiveCardsUi.DEFAULT_BATCH_SIZE;
                        appendCardsBatch(
                                context, container, items, endIndex,
                                renderedLimit, copyLabel, palette);
                    });
            pillHolder[0] = showMore;
            LinearLayout.LayoutParams moreParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            moreParams.topMargin = GboardInteractiveCardsUi.dp(context, 12);
            container.addView(showMore, moreParams);
        }
    }

    private static LinearLayout buildDiffCard(
            Context context,
            DiffItem item,
            String copyLabel,
            GboardInteractiveCardsUi.Palette palette) {
        LinearLayout card = GboardInteractiveCardsUi.buildCard(context, palette);

        // Header: Monospace key + status badge
        LinearLayout headerRow = new LinearLayout(context);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView keyView = new TextView(context);
        keyView.setText(item.key);
        keyView.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        keyView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        keyView.setTextColor(palette.primaryText);
        keyView.setTextIsSelectable(true);
        headerRow.addView(keyView, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (!TextUtils.isEmpty(item.badgeLabel)) {
            TextView badge = GboardInteractiveCardsUi.buildBadge(
                    context,
                    item.badgeLabel,
                    badgeBg(item.tone, palette),
                    badgeText(item.tone, palette),
                    false);
            LinearLayout.LayoutParams badgeParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            badgeParams.setMarginStart(GboardInteractiveCardsUi.dp(context, 8));
            headerRow.addView(badge, badgeParams);
        }
        card.addView(headerRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Optional status note
        if (!TextUtils.isEmpty(item.note)) {
            TextView noteView = new TextView(context);
            noteView.setText(item.note);
            noteView.setTextColor(item.tone == Tone.ATTENTION
                    ? palette.dangerText : palette.secondaryText);
            noteView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            noteView.setLineSpacing(0f, 1.16f);
            LinearLayout.LayoutParams noteParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            noteParams.topMargin = GboardInteractiveCardsUi.dp(context, 6);
            card.addView(noteView, noteParams);
        }

        // Value diff box (when oldValue or newValue is supplied)
        boolean hasOld = item.oldValue != null;
        boolean hasNew = item.newValue != null;
        if (hasOld || hasNew) {
            LinearLayout diffBox = new LinearLayout(context);
            diffBox.setOrientation(LinearLayout.VERTICAL);
            diffBox.setBackground(GboardInteractiveCardsUi.roundedBox(
                    palette.codeBackground,
                    palette.stroke,
                    GboardInteractiveCardsUi.dp(context, 1),
                    GboardInteractiveCardsUi.dp(context, 10)));
            diffBox.setPadding(
                    GboardInteractiveCardsUi.dp(context, 12),
                    GboardInteractiveCardsUi.dp(context, 8),
                    GboardInteractiveCardsUi.dp(context, 12),
                    GboardInteractiveCardsUi.dp(context, 8));

            if (hasOld) {
                diffBox.addView(buildDiffLine(
                        context,
                        "\u2212 ",
                        item.oldLabel,
                        item.oldValue,
                        item.tone == Tone.REMOVED ? palette.dangerText : palette.secondaryText,
                        palette));
            }
            if (hasNew) {
                View newLine = buildDiffLine(
                        context,
                        "+ ",
                        item.newLabel,
                        item.newValue,
                        item.tone == Tone.ADDED ? palette.positiveText : palette.accent,
                        palette);
                LinearLayout.LayoutParams newParams = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                if (hasOld) {
                    newParams.topMargin = GboardInteractiveCardsUi.dp(context, 6);
                }
                diffBox.addView(newLine, newParams);
            }

            LinearLayout.LayoutParams boxParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            boxParams.topMargin = GboardInteractiveCardsUi.dp(context, 8);
            card.addView(diffBox, boxParams);
        }

        // Subtle Copy pill
        LinearLayout footerRow = new LinearLayout(context);
        footerRow.setOrientation(LinearLayout.HORIZONTAL);
        footerRow.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        TextView copyPill = GboardInteractiveCardsUi.buildActionPill(
                context, copyLabel, false, palette);
        copyPill.setPadding(
                GboardInteractiveCardsUi.dp(context, 12),
                GboardInteractiveCardsUi.dp(context, 5),
                GboardInteractiveCardsUi.dp(context, 12),
                GboardInteractiveCardsUi.dp(context, 5));
        copyPill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        copyPill.setOnClickListener(view -> {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            GboardInteractiveCardsUi.copyToClipboard(
                    context,
                    item.key,
                    item.copyText,
                    GboardSettingsText.format(
                            context, R.string.gboard_patches_interactive_copied, item.key),
                    null);
        });
        footerRow.addView(copyPill, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams footerParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        footerParams.topMargin = GboardInteractiveCardsUi.dp(context, 8);
        card.addView(footerRow, footerParams);

        return card;
    }

    private static View buildDiffLine(
            Context context,
            String prefix,
            String label,
            String value,
            int prefixColor,
            GboardInteractiveCardsUi.Palette palette) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.VERTICAL);

        if (!TextUtils.isEmpty(label)) {
            TextView lbl = new TextView(context);
            lbl.setText(prefix + label);
            lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
            lbl.setTypeface(sansSerifMedium());
            lbl.setTextColor(prefixColor);
            row.addView(lbl);
        }

        String displayValue = value != null && value.length() > MAX_DISPLAY_VALUE_CHARS
                ? value.substring(0, MAX_DISPLAY_VALUE_CHARS) + "\u2026 (" + value.length() + " chars)"
                : value;
        TextView val = new TextView(context);
        val.setText(TextUtils.isEmpty(label) ? (prefix + displayValue) : displayValue);
        val.setTypeface(Typeface.MONOSPACE);
        val.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        val.setTextColor(palette.codeText);
        val.setTextIsSelectable(true);
        row.addView(val);
        return row;
    }

    private static int badgeBg(Tone tone, GboardInteractiveCardsUi.Palette palette) {
        return switch (tone) {
            case ADDED, RESTORED -> palette.positiveBg;
            case CHANGED -> palette.warningBg;
            case REMOVED, ATTENTION -> palette.dangerBg;
        };
    }

    private static int badgeText(Tone tone, GboardInteractiveCardsUi.Palette palette) {
        return switch (tone) {
            case ADDED, RESTORED -> palette.positiveText;
            case CHANGED -> palette.warningText;
            case REMOVED, ATTENTION -> palette.dangerText;
        };
    }
}
