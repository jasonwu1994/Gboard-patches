package dev.jason.gboardpatches.extension.hidelongpressaccents;

/**
 * Pure classification rules for hiding accented Latin variants in letter long-press popups.
 *
 * <p>Only keys whose primary PRESS payload is a single Latin letter are eligible, and only
 * non-ASCII Latin letter variants (including combining diacritics and Latin ligatures/ordinals)
 * are removed. Digits, punctuation, currency/math symbols, editing shortcuts, plain ASCII letters,
 * and all non-Latin keyboards are preserved untouched.
 */
public final class GboardHideLongPressAccentsPolicy {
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
     * extended letter variant that should be hidden when the feature is enabled.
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
