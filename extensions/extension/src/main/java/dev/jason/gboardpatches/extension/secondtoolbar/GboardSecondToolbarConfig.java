package dev.jason.gboardpatches.extension.secondtoolbar;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Shared configuration model and JSON codec for the persistent Second Toolbar Row feature.
 */
public final class GboardSecondToolbarConfig {
    public static final String PREF_KEY_ENABLED = "pref_second_toolbar_enabled";
    public static final String PREF_KEY_TOOLBAR_TOGGLE_ENABLED =
            "pref_second_toolbar_toggle_enabled";
    public static final String PREF_KEY_POSITION = "pref_second_toolbar_position";
    public static final String PREF_KEY_ALIGNMENT = "pref_second_toolbar_alignment";
    public static final String PREF_KEY_VISIBLE_COUNT = "pref_second_toolbar_visible_count";
    public static final String PREF_KEY_ICON_SCALE_PERCENT =
            "pref_second_toolbar_icon_scale_percent";
    public static final String PREF_KEY_ROW_HEIGHT_PERCENT =
            "pref_second_toolbar_row_height_percent";
    public static final String PREF_KEY_AUTO_CLOSE_AFTER_TAP =
            "pref_second_toolbar_auto_close_after_tap";
    public static final String PREF_KEY_TOKENS_JSON = "pref_second_toolbar_tokens_json";
    public static final String PREF_KEY_CATALOG_JSON = "pref_second_toolbar_catalog_json";

    public static final String POSITION_ABOVE = "above";
    public static final String POSITION_BELOW = "below";

    public static final String ALIGNMENT_LEFT = "left";
    public static final String ALIGNMENT_CENTER = "center";
    public static final String ALIGNMENT_EVEN = "even";

    public static final int VISIBLE_COUNT_MATCH_PRIMARY = 0;
    public static final int MIN_VISIBLE_COUNT = 3;
    public static final int MAX_VISIBLE_COUNT = 10;
    public static final int DEFAULT_VISIBLE_COUNT = 7;

    public static final int MIN_ICON_SCALE_PERCENT = 50;
    public static final int MAX_ICON_SCALE_PERCENT = 150;
    public static final int DEFAULT_ICON_SCALE_PERCENT = 100;
    public static final int ICON_SCALE_STEP_PERCENT = 5;

    public static final int MIN_ROW_HEIGHT_PERCENT = 0;
    public static final int MAX_ROW_HEIGHT_PERCENT = 150;
    public static final int DEFAULT_ROW_HEIGHT_PERCENT = 100;
    public static final int ROW_HEIGHT_STEP_PERCENT = 5;

    public static final boolean DEFAULT_ENABLED = false;
    public static final boolean DEFAULT_TOOLBAR_TOGGLE_ENABLED = true;
    public static final boolean DEFAULT_AUTO_CLOSE_AFTER_TAP = false;
    public static final String DEFAULT_POSITION = POSITION_ABOVE;
    public static final String DEFAULT_ALIGNMENT = ALIGNMENT_LEFT;
    public static final int MAX_SELECTED_TOKENS = 30;
    public static final int MAX_CATALOG_ENTRIES = 120;

    public static final String TOOLBAR_TOGGLE_TOKEN = "second_toolbar_toggle";
    /**
     * Row-only button that switches auto-close after tap. It is not a Gboard toolbar button,
     * so it never appears in the discovered catalog.
     */
    public static final String PIN_TOKEN = "second_toolbar_pin";

    public static final String METHOD_SYNC_CATALOG = "sync_second_toolbar_catalog";
    public static final String BUNDLE_KEY_CATALOG_JSON = "second_toolbar_catalog_json";
    public static final String METHOD_SET_ENABLED = "set_second_toolbar_enabled";
    public static final String BUNDLE_KEY_ENABLED = "second_toolbar_enabled";
    public static final String METHOD_SET_AUTO_CLOSE_AFTER_TAP =
            "set_second_toolbar_auto_close_after_tap";
    public static final String BUNDLE_KEY_AUTO_CLOSE_AFTER_TAP =
            "second_toolbar_auto_close_after_tap";

    private static final String LEGACY_TEXT_EDITING_TOKEN = "text_editing";
    private static final String CANONICAL_TEXT_EDITING_TOKEN = "textediting";

    private static final List<String> DEFAULT_TOKENS = Collections.unmodifiableList(Arrays.asList(
            "clipboard",
            "translate",
            CANONICAL_TEXT_EDITING_TOKEN,
            "custom_top_row_panel",
            "floating_keyboard",
            "one_handed",
            "theme_setting",
            "settings"));

    private GboardSecondToolbarConfig() {
    }

    public static List<String> defaultTokens() {
        return DEFAULT_TOKENS;
    }

    public static String sanitizePosition(String value) {
        if (POSITION_BELOW.equalsIgnoreCase(value != null ? value.trim() : "")) {
            return POSITION_BELOW;
        }
        return POSITION_ABOVE;
    }

    public static boolean isPositionAbove(String position) {
        return !POSITION_BELOW.equals(sanitizePosition(position));
    }

    public static String sanitizeAlignment(String value) {
        String normalized = value != null ? value.trim() : "";
        if (ALIGNMENT_CENTER.equalsIgnoreCase(normalized)) {
            return ALIGNMENT_CENTER;
        }
        if (ALIGNMENT_EVEN.equalsIgnoreCase(normalized)) {
            return ALIGNMENT_EVEN;
        }
        return ALIGNMENT_LEFT;
    }

    public static int sanitizeVisibleCount(int value) {
        if (value <= VISIBLE_COUNT_MATCH_PRIMARY) {
            return VISIBLE_COUNT_MATCH_PRIMARY;
        }
        return Math.max(MIN_VISIBLE_COUNT, Math.min(MAX_VISIBLE_COUNT, value));
    }

    public static int sanitizeIconScalePercent(int value) {
        return sanitizeStepPercent(
                value,
                MIN_ICON_SCALE_PERCENT,
                MAX_ICON_SCALE_PERCENT,
                ICON_SCALE_STEP_PERCENT);
    }

    public static int sanitizeRowHeightPercent(int value) {
        return sanitizeStepPercent(
                value,
                MIN_ROW_HEIGHT_PERCENT,
                MAX_ROW_HEIGHT_PERCENT,
                ROW_HEIGHT_STEP_PERCENT);
    }

    private static int sanitizeStepPercent(int value, int min, int max, int step) {
        int clamped = Math.max(min, Math.min(max, value));
        if (step <= 1) {
            return clamped;
        }
        int snapped = min + Math.round((float) (clamped - min) / step) * step;
        return Math.max(min, Math.min(max, snapped));
    }

    public static String normalizeToken(String raw) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.trim();
        if (LEGACY_TEXT_EDITING_TOKEN.equals(trimmed)) {
            return CANONICAL_TEXT_EDITING_TOKEN;
        }
        return trimmed;
    }

    public static List<String> parseTokensJson(String rawJson) {
        if (rawJson == null || rawJson.trim().isEmpty()) {
            return new ArrayList<>(DEFAULT_TOKENS);
        }
        try {
            JSONArray array = new JSONArray(rawJson);
            List<String> parsed = new ArrayList<>();
            Set<String> seen = new LinkedHashSet<>();
            for (int index = 0; index < array.length() && parsed.size() < MAX_SELECTED_TOKENS; index++) {
                String token = normalizeToken(array.optString(index, ""));
                if (!token.isEmpty() && seen.add(token)) {
                    parsed.add(token);
                }
            }
            return parsed;
        } catch (Throwable ignored) {
            return new ArrayList<>(DEFAULT_TOKENS);
        }
    }

    public static String serializeTokensJson(List<String> tokens) {
        JSONArray array = new JSONArray();
        if (tokens != null) {
            Set<String> seen = new LinkedHashSet<>();
            for (String raw : tokens) {
                if (raw == null) {
                    continue;
                }
                String token = normalizeToken(raw);
                if (!token.isEmpty() && seen.add(token)) {
                    array.put(token);
                    if (seen.size() >= MAX_SELECTED_TOKENS) {
                        break;
                    }
                }
            }
        }
        return array.toString();
    }

    public static List<CatalogEntry> parseCatalogJson(String rawJson) {
        if (rawJson == null || rawJson.trim().isEmpty()) {
            return Collections.emptyList();
        }
        try {
            JSONArray array = new JSONArray(rawJson);
            List<CatalogEntry> entries = new ArrayList<>();
            Set<String> seen = new LinkedHashSet<>();
            for (int index = 0; index < array.length() && entries.size() < MAX_CATALOG_ENTRIES; index++) {
                JSONObject item = array.optJSONObject(index);
                if (item == null) {
                    continue;
                }
                String token = item.optString("token", "").trim();
                if (token.isEmpty() || !seen.add(token)) {
                    continue;
                }
                String label = item.optString("label", "").trim();
                if (label.isEmpty()) {
                    label = token;
                }
                int iconResId = item.optInt("iconResId", 0);
                String iconResName = item.optString("iconResName", "").trim();
                int labelResId = item.optInt("labelResId", 0);
                entries.add(new CatalogEntry(token, label, iconResId, iconResName, labelResId));
            }
            return entries;
        } catch (Throwable ignored) {
            return Collections.emptyList();
        }
    }

    public static String serializeCatalogJson(List<CatalogEntry> entries) {
        JSONArray array = new JSONArray();
        if (entries != null) {
            Set<String> seen = new LinkedHashSet<>();
            for (CatalogEntry entry : entries) {
                if (entry == null || entry.token.isEmpty() || !seen.add(entry.token)) {
                    continue;
                }
                try {
                    JSONObject obj = new JSONObject();
                    obj.put("token", entry.token);
                    obj.put("label", entry.label);
                    if (entry.iconResId != 0) {
                        obj.put("iconResId", entry.iconResId);
                    }
                    if (!entry.iconResName.isEmpty()) {
                        obj.put("iconResName", entry.iconResName);
                    }
                    if (entry.labelResId != 0) {
                        obj.put("labelResId", entry.labelResId);
                    }
                    array.put(obj);
                    if (seen.size() >= MAX_CATALOG_ENTRIES) {
                        break;
                    }
                } catch (Throwable ignored) {
                }
            }
        }
        return array.toString();
    }

    public static final class CatalogEntry {
        public final String token;
        public final String label;
        public final int iconResId;
        public final String iconResName;
        public final int labelResId;

        public CatalogEntry(String token, String label, int iconResId, String iconResName) {
            this(token, label, iconResId, iconResName, 0);
        }

        public CatalogEntry(
                String token,
                String label,
                int iconResId,
                String iconResName,
                int labelResId) {
            this.token = token != null ? token.trim() : "";
            String cleanLabel = label != null ? label.trim() : "";
            this.label = cleanLabel.isEmpty() ? this.token : cleanLabel;
            this.iconResId = iconResId;
            this.iconResName = iconResName != null ? iconResName.trim() : "";
            this.labelResId = labelResId;
        }
    }
}
