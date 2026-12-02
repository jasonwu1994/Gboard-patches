package dev.jason.gboardpatches.extension.hidelongpressaccents;

import java.text.Normalizer;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Pure classification rules and custom keep-list helpers for hiding accented Latin variants
 * in letter long-press popups.
 *
 * <p>Only keys whose primary PRESS payload is a single Latin letter are eligible, and only
 * non-ASCII Latin letter variants (including combining diacritics and Latin ligatures/ordinals)
 * are candidates for hiding. Digits, punctuation, currency/math symbols, editing shortcuts,
 * plain ASCII letters, fullwidth Latin forms, multi-letter words, and all non-Latin keyboards
 * are always preserved untouched. Any accented letter listed in the user's custom keep list is
 * also preserved automatically in both lowercase and uppercase forms.
 */
public final class GboardHideLongPressAccentsPolicy {
    public static final class LanguagePreset {
        public final String id;
        public final String label;
        public final String chars;

        public LanguagePreset(String id, String label, String chars) {
            this.id = id;
            this.label = label;
            this.chars = chars;
        }
    }

    public static final List<LanguagePreset> LANGUAGE_PRESETS = List.of(
            new LanguagePreset("fr", "Français (FR)", "àâæçéèêëîïôœùûüÿ"),
            new LanguagePreset("de", "Deutsch (DE)", "äöüß"),
            new LanguagePreset("es", "Español (ES)", "áéíñóúü"),
            new LanguagePreset("pt", "Português (PT)", "àáâãçéêíóôõú"),
            new LanguagePreset("it", "Italiano (IT)", "àèéìîòóù"),
            new LanguagePreset("tr", "Türkçe (TR)", "çğı\u0130öşü"),
            new LanguagePreset("pl", "Polski (PL)", "ąćęłńóśźż"),
            new LanguagePreset("nordic", "Nordic (SV / NO / DA / FI)", "åäæöø"),
            new LanguagePreset("cs_sk", "Čeština / Slovenčina (CS / SK)", "áäčďéěíĺľňóôŕřšťúůýž"),
            new LanguagePreset("vi", "Tiếng Việt (VI)",
                    "àáảãạăằắẳẵặâầấẩẫậđèéẻẽẹêềếểễệìíỉĩịòóỏõọôồốổỗộơờớởỡợùúủũụưừứửữựỳýỷỹỵ"));

    private static final String TURKISH_CAPITAL_I_DOT = "\u0130";
    private static final String DECOMPOSED_I_DOT = "i\u0307";

    private GboardHideLongPressAccentsPolicy() {
    }

    /**
     * Returns {@code true} when {@code pressPayload} represents a single Latin letter key
     * (one Latin-script letter, optionally followed by combining marks).
     */
    public static boolean isLatinLetterKey(Object pressPayload) {
        if (!(pressPayload instanceof CharSequence text) || text.length() == 0) {
            return false;
        }
        int first = Character.codePointAt(text, 0);
        if (!isLatinLetterCodePoint(first)) {
            return false;
        }
        int index = Character.charCount(first);
        while (index < text.length()) {
            int cp = Character.codePointAt(text, index);
            if (!isCombiningMark(cp)) {
                return false;
            }
            index += Character.charCount(cp);
        }
        return true;
    }

    /**
     * Returns {@code true} when a long-press entry payload is a non-ASCII Latin accented or
     * extended letter variant that is eligible to be hidden when the feature is enabled.
     */
    public static boolean isLatinAccentedVariant(Object payload) {
        if (!(payload instanceof CharSequence text) || text.length() == 0) {
            return false;
        }
        int first = Character.codePointAt(text, 0);
        if (!isLatinLetterCodePoint(first)) {
            return false;
        }
        int baseLetters = 1;
        boolean hasNonAscii = first > 0x7F;
        int index = Character.charCount(first);
        while (index < text.length()) {
            int cp = Character.codePointAt(text, index);
            if (isLatinLetterCodePoint(cp)) {
                baseLetters++;
                if (baseLetters > 2) {
                    return false;
                }
            } else if (!isCombiningMark(cp)) {
                return false;
            }
            if (cp > 0x7F) {
                hasNonAscii = true;
            }
            index += Character.charCount(cp);
        }
        return hasNonAscii;
    }

    /**
     * Returns {@code true} when a long-press entry payload should be hidden given the user's
     * canonical kept-character keys (empty set hides all accented Latin variants).
     */
    public static boolean shouldHideVariant(Object payload, Set<String> keptKeys) {
        if (!isLatinAccentedVariant(payload)) {
            return false;
        }
        if (keptKeys == null || keptKeys.isEmpty()) {
            return true;
        }
        String canonical = canonicalKey((CharSequence) payload);
        return !keptKeys.contains(canonical);
    }

    /**
     * Normalizes a free-form keep list into a deduplicated sequence of canonical accented Latin
     * clusters, ignoring whitespace, punctuation, plain ASCII letters, and duplicates.
     */
    public static String normalizeKeptChars(String raw) {
        Set<String> keys = extractKeptKeysOrdered(raw);
        if (keys.isEmpty()) {
            return "";
        }
        StringBuilder builder = new StringBuilder(keys.size());
        for (String key : keys) {
            builder.append(key);
        }
        return builder.toString();
    }

    /** Parses a raw keep-list string into an unmodifiable set of canonical lookup keys. */
    public static Set<String> parseKeptKeys(String raw) {
        Set<String> keys = extractKeptKeysOrdered(raw);
        return keys.isEmpty() ? Collections.emptySet() : Collections.unmodifiableSet(keys);
    }

    /** Formats a keep list with spaces between letters for readable settings display. */
    public static String formatKeptCharsForDisplay(String raw) {
        Set<String> keys = extractKeptKeysOrdered(raw);
        if (keys.isEmpty()) {
            return "";
        }
        StringBuilder builder = new StringBuilder(keys.size() * 2);
        for (String key : keys) {
            if (builder.length() > 0) {
                builder.append(' ');
            }
            builder.append(key);
        }
        return builder.toString();
    }

    /** Returns {@code true} when every character in {@code preset} is present in {@code keptKeys}. */
    public static boolean isPresetSelected(LanguagePreset preset, Set<String> keptKeys) {
        if (preset == null || keptKeys == null || keptKeys.isEmpty()) {
            return false;
        }
        Set<String> presetKeys = parseKeptKeys(preset.chars);
        return !presetKeys.isEmpty() && keptKeys.containsAll(presetKeys);
    }

    /** Builds a deduplicated normalized keep string from the chosen language preset IDs. */
    public static String mergePresetIds(Collection<String> selectedPresetIds) {
        if (selectedPresetIds == null || selectedPresetIds.isEmpty()) {
            return "";
        }
        StringBuilder combined = new StringBuilder();
        for (LanguagePreset preset : LANGUAGE_PRESETS) {
            if (selectedPresetIds.contains(preset.id)) {
                combined.append(preset.chars);
            }
        }
        return normalizeKeptChars(combined.toString());
    }

    static String canonicalKey(CharSequence text) {
        String nfc = Normalizer.normalize(text, Normalizer.Form.NFC);
        if (TURKISH_CAPITAL_I_DOT.equals(nfc) || DECOMPOSED_I_DOT.equals(nfc)) {
            return TURKISH_CAPITAL_I_DOT;
        }
        String lower = nfc.toLowerCase(Locale.ROOT);
        return lower.length() > 1 ? Normalizer.normalize(lower, Normalizer.Form.NFC) : lower;
    }

    private static Set<String> extractKeptKeysOrdered(String raw) {
        if (raw == null || raw.isEmpty()) {
            return Collections.emptySet();
        }
        String nfc = Normalizer.normalize(raw, Normalizer.Form.NFC);
        LinkedHashSet<String> result = new LinkedHashSet<>();
        int index = 0;
        int length = nfc.length();
        while (index < length) {
            int cp = Character.codePointAt(nfc, index);
            int next = index + Character.charCount(cp);
            while (next < length) {
                int mark = Character.codePointAt(nfc, next);
                if (!isCombiningMark(mark)) {
                    break;
                }
                next += Character.charCount(mark);
            }
            String cluster = nfc.substring(index, next);
            if (isLatinAccentedVariant(cluster)) {
                String canonical = canonicalKey(cluster);
                if (isLatinAccentedVariant(canonical)) {
                    result.add(canonical);
                }
            }
            index = next;
        }
        return result;
    }

    private static boolean isLatinLetterCodePoint(int codePoint) {
        if (codePoint >= 0xFF00 && codePoint <= 0xFFEF) {
            return false;
        }
        return Character.isLetter(codePoint)
                && Character.UnicodeScript.of(codePoint) == Character.UnicodeScript.LATIN;
    }

    private static boolean isCombiningMark(int codePoint) {
        int type = Character.getType(codePoint);
        return type == Character.NON_SPACING_MARK
                || type == Character.COMBINING_SPACING_MARK
                || type == Character.ENCLOSING_MARK;
    }
}
