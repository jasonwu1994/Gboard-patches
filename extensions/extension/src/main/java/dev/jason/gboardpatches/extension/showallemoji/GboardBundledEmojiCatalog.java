package dev.jason.gboardpatches.extension.showallemoji;

import android.content.res.Resources;
import android.graphics.Paint;
import android.util.TypedValue;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * The emoji Gboard ships, read from its own resources.
 *
 * <p>The lists are found by content instead of by resource name, because the names and ids change
 * with every Gboard release: each list is a raw {@code .csv} file whose rows start with an emoji,
 * followed by that emoji's variants.
 */
public final class GboardBundledEmojiCatalog {
    private static final int APP_PACKAGE_ID = 0x7F000000;
    private static final int MAX_TYPE_ID = 0x3F;
    private static final int MAX_ENTRY_ID = 0x7FF;
    private static final int MAX_MISSING_ENTRIES = 32;
    private static final String LIST_SUFFIX = ".csv";

    private final Map<String, List<String>> variantsByEmoji;
    private final Map<String, Entry> entries;

    private GboardBundledEmojiCatalog(
            Map<String, List<String>> variantsByEmoji, Map<String, Entry> entries) {
        this.variantsByEmoji = Collections.unmodifiableMap(variantsByEmoji);
        this.entries = entries;
    }

    /** A panel entry and what the panel shows on either side; null at the ends of a category. */
    public static final class Entry {
        public final String emoji;
        public final String before;
        public final String after;

        Entry(String emoji, String before, String after) {
            this.emoji = emoji;
            this.before = before;
            this.after = after;
        }
    }

    /** Emoji the font cannot draw, together with how many were checked. */
    public static final class Missing {
        public final int checkedCount;
        /** Panel entries; variants such as skin tones are only counted. */
        public final List<Entry> emoji;
        public final int countWithVariants;

        Missing(int checkedCount, List<Entry> emoji, int countWithVariants) {
            this.checkedCount = checkedCount;
            this.emoji = Collections.unmodifiableList(emoji);
            this.countWithVariants = countWithVariants;
        }

        public boolean contains(String text) {
            for (Entry entry : emoji) {
                if (entry.emoji.equals(text)) {
                    return true;
                }
            }
            return false;
        }
    }

    public static GboardBundledEmojiCatalog load(Resources resources) {
        List<Map<String, List<String>>> lists = new ArrayList<>();
        int rawType = findRawType(resources);
        for (int entry = 0, missing = 0;
                rawType != 0 && entry <= MAX_ENTRY_ID && missing < MAX_MISSING_ENTRIES; entry++) {
            int resourceId = rawType | entry;
            TypedValue value = new TypedValue();
            try {
                resources.getValue(resourceId, value, true);
                missing = 0;
            } catch (Resources.NotFoundException absent) {
                missing++;
                continue;
            }
            if (value.string == null || !value.string.toString().endsWith(LIST_SUFFIX)) {
                continue;
            }
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                    resources.openRawResource(resourceId), StandardCharsets.UTF_8))) {
                Map<String, List<String>> list = parse(reader);
                if (!list.isEmpty()) {
                    lists.add(list);
                }
            } catch (IOException | Resources.NotFoundException unreadable) {
                // Another list may still be readable.
            }
        }
        return merge(lists);
    }

    public boolean isEmpty() {
        return variantsByEmoji.isEmpty();
    }

    public Missing findMissing() {
        Paint paint = new Paint();
        return findMissing(paint::hasGlyph);
    }

    Missing findMissing(Predicate<String> canDraw) {
        List<Entry> missing = new ArrayList<>();
        Set<String> missingWithVariants = new HashSet<>();
        for (Map.Entry<String, List<String>> entry : variantsByEmoji.entrySet()) {
            if (!canDraw.test(entry.getKey())) {
                missing.add(entries.get(entry.getKey()));
                missingWithVariants.add(entry.getKey());
            }
            for (String variant : entry.getValue()) {
                if (!canDraw.test(variant)) {
                    missingWithVariants.add(variant);
                }
            }
        }
        return new Missing(variantsByEmoji.size(), missing, missingWithVariants.size());
    }

    private static int findRawType(Resources resources) {
        for (int type = 1; type <= MAX_TYPE_ID; type++) {
            int typeId = APP_PACKAGE_ID | type << 16;
            for (int entry = 0; entry < MAX_MISSING_ENTRIES; entry++) {
                try {
                    if ("raw".equals(resources.getResourceTypeName(typeId | entry))) {
                        return typeId;
                    }
                    break;
                } catch (Resources.NotFoundException absent) {
                    // The first entries of a type may be absent.
                }
            }
        }
        return 0;
    }

    /** Returns an empty map when the first row does not start with an emoji. */
    static Map<String, List<String>> parse(BufferedReader reader) throws IOException {
        Map<String, List<String>> list = new LinkedHashMap<>();
        String line;
        while ((line = reader.readLine()) != null) {
            if (line.isEmpty()) {
                continue;
            }
            String[] cells = line.split(",");
            if (cells.length == 0 || !GboardShowAllEmojiPolicy.isEmojiText(cells[0])) {
                if (list.isEmpty()) {
                    return list;
                }
                continue;
            }
            Set<String> variants = new LinkedHashSet<>();
            for (int index = 1; index < cells.length; index++) {
                if (!cells[index].isEmpty() && !cells[index].equals(cells[0])) {
                    variants.add(cells[index]);
                }
            }
            list.put(cells[0], new ArrayList<>(variants));
        }
        return list;
    }

    /**
     * Joins the category lists. Gboard also ships an older, smaller edition of one category; its
     * rows repeat emoji of the current edition, so a list that is mostly known is left out.
     */
    static GboardBundledEmojiCatalog merge(List<Map<String, List<String>>> lists) {
        List<Map<String, List<String>>> largestFirst = new ArrayList<>(lists);
        largestFirst.sort((left, right) -> cellCount(right) - cellCount(left));
        Set<String> known = new HashSet<>();
        Set<Map<String, List<String>>> outdated =
                Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        for (Map<String, List<String>> list : largestFirst) {
            int repeated = 0;
            for (String emoji : list.keySet()) {
                repeated += known.contains(emoji) ? 1 : 0;
            }
            if (repeated * 2 > list.size()) {
                outdated.add(list);
                continue;
            }
            known.addAll(list.keySet());
            list.values().forEach(known::addAll);
        }
        Map<String, List<String>> merged = new LinkedHashMap<>();
        Map<String, Entry> entries = new HashMap<>();
        for (Map<String, List<String>> list : lists) {
            if (outdated.contains(list)) {
                continue;
            }
            list.forEach(merged::putIfAbsent);
            // The panel keeps the order of the list.
            List<String> order = new ArrayList<>(list.keySet());
            for (int index = 0; index < order.size(); index++) {
                String emoji = order.get(index);
                entries.putIfAbsent(emoji, new Entry(emoji,
                        index == 0 ? null : order.get(index - 1),
                        index == order.size() - 1 ? null : order.get(index + 1)));
            }
        }
        return new GboardBundledEmojiCatalog(merged, entries);
    }

    private static int cellCount(Map<String, List<String>> list) {
        int count = list.size();
        for (List<String> variants : list.values()) {
            count += variants.size();
        }
        return count;
    }
}
