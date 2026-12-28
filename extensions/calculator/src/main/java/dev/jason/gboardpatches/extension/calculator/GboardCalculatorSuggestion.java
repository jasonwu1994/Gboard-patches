package dev.jason.gboardpatches.extension.calculator;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Finds a complete arithmetic expression immediately before the editor cursor. */
public final class GboardCalculatorSuggestion {
    private static final int MAX_FRACTION_DIGITS = 6;
    private static final int SCIENTIFIC_EXPONENT_THRESHOLD = 12;

    private GboardCalculatorSuggestion() {
    }

    public static Candidate fromTextBeforeCursor(CharSequence textBeforeCursor) {
        return fromTextBeforeCursor(textBeforeCursor, null);
    }

    static Candidate fromTextBeforeCursor(CharSequence textBeforeCursor, Candidate visible) {
        if (textBeforeCursor == null || textBeforeCursor.length() == 0) {
            return null;
        }
        int originalEnd = textBeforeCursor.length();
        int end = originalEnd;
        if (textBeforeCursor.charAt(end - 1) == ' ') end--;
        if (end == 0 || Character.isWhitespace(textBeforeCursor.charAt(end - 1))) return null;
        boolean explicit = isEquals(textBeforeCursor.charAt(end - 1));
        if (explicit) end--;
        if (end == 0 || !GboardCalculatorSymbols.canEnd(textBeforeCursor.charAt(end - 1))) {
            return null;
        }

        // Try the expanded span first. Invalid new syntax must not swallow the old suffix.
        // A valid but hidden value (including a date) is final, not a reason to search again.
        int expanded = scanStart(textBeforeCursor, end, false);
        if (expanded < 0 || originalEnd - expanded > GboardCalculatorEngine.MAX_EXPRESSION_LENGTH) {
            return null;
        }
        if (expanded == end || numericTextOnly(textBeforeCursor, expanded, end)) return null;
        int retried = -1;
        for (int pass = 0; pass < 2; pass++) {
            int start = pass == 0 ? expanded : scanStart(textBeforeCursor, end, true);
            if (pass == 1 && start == expanded) break;
            if (start >= end || hasInvalidWhitespace(textBeforeCursor, start, end)) continue;
            for (int attempt = 0; attempt < 2; attempt++) {
                if (start == retried) break;
                boolean afterLetter = start > 0 && Character.isLetter(textBeforeCursor.charAt(start - 1));
                // Scan boundaries first. A previously valid suffix may now belong to a
                // longer expression, or lose its explicit equals sign or model prefix.
                if (visible != null && visible.matches(textBeforeCursor, start, end, explicit, afterLetter)) {
                    return visible;
                }
                if (!explicit && isDate(textBeforeCursor, start, end)) return null;
                String expression = textBeforeCursor.subSequence(start, end).toString();
                GboardCalculatorEngine.Evaluation evaluation =
                        GboardCalculatorEngine.evaluate(expression, explicit, afterLetter);
                if (evaluation.isValid()) {
                    BigDecimal value = evaluation.suggestionValue();
                    if (value == null) return null;
                    String result = formatSuggestionResult(value, expression.indexOf(',') >= 0);
                    return new Candidate(expression, result, originalEnd - start, explicit, afterLetter);
                }
                if (attempt != 0) {
                    retried = start;
                    break;
                }
                int boundary = wordBoundary(expression);
                if (boundary < 0) break;
                start += boundary;
            }
        }
        return null;
    }

    private static boolean numericTextOnly(CharSequence text, int start, int end) {
        for (int i = start; i < end; i++) {
            char c = text.charAt(i);
            if (!Character.isDigit(c) && c != '.' && c != '．' && c != ',' && c != ' ') return false;
        }
        return true;
    }

    private static int scanStart(CharSequence text, int end, boolean legacy) {
        int start = end;
        int lower = Math.max(0, end - GboardCalculatorEngine.MAX_EXPRESSION_LENGTH);
        while (start > 0) {
            char c = text.charAt(start - 1);
            if (legacy ? !GboardCalculatorSymbols.legacy(c) : !GboardCalculatorSymbols.supported(c)) {
                break;
            }
            if (c == ',' && (start == 1 || start == end
                    || !Character.isDigit(text.charAt(start - 2))
                    || !Character.isDigit(text.charAt(start)))) break;
            // Do not include the last letter of prose such as "Price 1,000+2".
            if ((c == 'e' || c == 'E' || c == 'x' || c == 'X')
                    && !numericPrefix(text, start - 1, c)) break;
            if (start == lower) return -1;
            start--;
        }
        while (start < end && Character.isWhitespace(text.charAt(start))) start++;
        return start;
    }

    private static boolean numericPrefix(CharSequence text, int index, char letter) {
        if ((letter == 'x' || letter == 'X') && index > 0 && text.charAt(index - 1) == ' ') {
            index--;
        }
        return index > 0 && (Character.isDigit(text.charAt(index - 1))
                || GboardCalculatorSymbols.canonical(text.charAt(index - 1)) == '.');
    }

    // Retry once at a sentence boundary or adjacent numeric words, never inside parentheses.
    private static int wordBoundary(String expression) {
        int depth = 0;
        int boundary = -1;
        for (int i = 0; i + 2 < expression.length(); i++) {
            char c = GboardCalculatorSymbols.canonical(expression.charAt(i));
            if (c == '(') depth++;
            if (c == ')') depth--;
            if (depth == 0 && expression.charAt(i + 1) == ' '
                    && (c == '.' || (Character.isDigit(c)
                    && Character.isDigit(expression.charAt(i + 2))))) {
                boundary = i + 2;
            }
        }
        return boundary;
    }

    private static boolean hasInvalidWhitespace(CharSequence value, int start, int end) {
        boolean previousWasSpace = false;
        for (int index = start; index < end; index++) {
            char current = value.charAt(index);
            if (Character.isWhitespace(current) && current != ' ') {
                return true;
            }
            boolean currentIsSpace = current == ' ';
            if (currentIsSpace && previousWasSpace) {
                return true;
            }
            previousWasSpace = currentIsSpace;
        }
        return false;
    }

    private static boolean isEquals(char value) {
        return value == '=' || value == '\uff1d';
    }

    private static boolean isDate(CharSequence text, int start, int end) {
        int length = end - start;
        if (length < 8 || length > 10) return false;
        int first = start;
        while (first < end && Character.isDigit(text.charAt(first))) first++;
        if (first == start || first - start > 4) return false;
        char separator = text.charAt(first);
        if (separator != '/' && separator != '-') return false;
        int second = first + 1;
        while (second < end && Character.isDigit(text.charAt(second))) second++;
        if (second >= end || second < first + 2 || second > first + 3
                || text.charAt(second) != separator) return false;
        int last = end - second - 1;
        boolean yearFirst = first - start == 4 && last >= 1 && last <= 2;
        if (!yearFirst && !(last == 4 && first - start <= 2)) return false;
        int a = datePart(text, start, first);
        int b = datePart(text, first + 1, second);
        int c = datePart(text, second + 1, end);
        return yearFirst ? validDate(a, b, c) : validDate(c, a, b) || validDate(c, b, a);
    }

    private static int datePart(CharSequence text, int start, int end) {
        int value = 0;
        for (int i = start; i < end; i++) {
            int digit = Character.digit(text.charAt(i), 10);
            if (digit < 0) return -1;
            value = value * 10 + digit;
        }
        return value;
    }

    private static boolean validDate(int year, int month, int day) {
        return year > 0 && month > 0 && month <= 12 && day > 0
                && day <= java.time.Month.of(month).length(java.time.Year.isLeap(year));
    }

    private static String formatSuggestionResult(BigDecimal value, boolean grouped) {
        if (value.signum() == 0) return "0";
        int exponent = GboardCalculatorEngine.magnitude(value);
        if (exponent >= SCIENTIFIC_EXPONENT_THRESHOLD || exponent < -MAX_FRACTION_DIGITS - 1) {
            return formatScientific(value, exponent);
        }
        BigDecimal rounded = value.scale() > MAX_FRACTION_DIGITS
                ? value.setScale(MAX_FRACTION_DIGITS, RoundingMode.HALF_UP) : value;
        if (rounded.signum() == 0) return formatScientific(value, exponent);
        String plain = rounded.stripTrailingZeros().toPlainString();
        if (!grouped) return plain;
        StringBuilder result = new StringBuilder(plain);
        int dot = plain.indexOf('.');
        int start = plain.charAt(0) == '-' ? 1 : 0;
        for (int i = (dot < 0 ? plain.length() : dot) - 3; i > start; i -= 3) {
            result.insert(i, ',');
        }
        return result.toString();
    }

    private static String formatScientific(BigDecimal value, int exponent) {
        BigDecimal coefficient = value.movePointLeft(exponent);
        if (coefficient.scale() > MAX_FRACTION_DIGITS) {
            coefficient = coefficient.setScale(MAX_FRACTION_DIGITS, RoundingMode.HALF_UP);
        }
        coefficient = coefficient.stripTrailingZeros();
        if (coefficient.abs().compareTo(BigDecimal.TEN) >= 0) {
            coefficient = coefficient.movePointLeft(1).stripTrailingZeros();
            exponent++;
        }
        return coefficient.toPlainString() + "\u00d710" + superscript(exponent);
    }

    private static String superscript(int value) {
        String plain = Integer.toString(value);
        StringBuilder result = new StringBuilder(plain.length());
        for (int index = 0; index < plain.length(); index++) {
            char c = plain.charAt(index);
            result.append(c == '-' ? '⁻' : GboardCalculatorSymbols.SUPERSCRIPTS.charAt(c - '0'));
        }
        return result.toString();
    }

    public static final class Candidate {
        private final String expression;
        private final String result;
        private final int deleteBeforeCursorCount;

        private final boolean explicit;
        private final boolean afterLetter;

        private Candidate(String expression, String result, int deleteBeforeCursorCount,
                boolean explicit, boolean afterLetter) {
            this.expression = expression;
            this.result = result;
            this.deleteBeforeCursorCount = deleteBeforeCursorCount;
            this.explicit = explicit;
            this.afterLetter = afterLetter;
        }

        private boolean matches(CharSequence text, int start, int end,
                boolean explicit, boolean afterLetter) {
            if (this.explicit != explicit || this.afterLetter != afterLetter
                    || deleteBeforeCursorCount != text.length() - start
                    || expression.length() != end - start) return false;
            for (int i = 0; i < expression.length(); i++) {
                if (text.charAt(start + i) != expression.charAt(i)) return false;
            }
            return true;
        }

        public String getExpression() {
            return expression;
        }

        public String getEquation() {
            return expression + "=" + result;
        }

        public String getResult() {
            return result;
        }

        public int getDeleteBeforeCursorCount() {
            return deleteBeforeCursorCount;
        }
    }
}
