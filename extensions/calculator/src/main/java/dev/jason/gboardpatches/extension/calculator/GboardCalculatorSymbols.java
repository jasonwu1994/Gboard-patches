package dev.jason.gboardpatches.extension.calculator;

/** One-to-one mappings keep parser offsets aligned with the editor's UTF-16 text. */
final class GboardCalculatorSymbols {
    static final String SUPERSCRIPTS = "⁰¹²³⁴⁵⁶⁷⁸⁹";

    private GboardCalculatorSymbols() {
    }

    static char canonical(char c) {
        if (c >= '０' && c <= '９') return (char) ('0' + c - '０');
        switch (c) {
            case '．': return '.';
            case '＋': return '+';
            case '−': case '－': return '-';
            case '＊': case '×': case '⋅': return '*';
            case '／': case '÷': return '/';
            case '（': return '(';
            case '）': return ')';
            case '％': return '%';
            case '＾': return '^';
            default: return c;
        }
    }

    static boolean legacy(char c) {
        return Character.isDigit(c) || ".+-*/−×÷()（）".indexOf(c) >= 0
                || (Character.isWhitespace(c) && "\n\r\u2028\u2029".indexOf(c) < 0);
    }

    static boolean canEnd(char c) {
        return Character.isDigit(c) || " .)%π".indexOf(canonical(c)) >= 0
                || SUPERSCRIPTS.indexOf(c) >= 0;
    }

    static boolean supported(char c) {
        return legacy(c) || ",%^√πxXeE⁻⁺".indexOf(c) >= 0 || canonical(c) != c
                || SUPERSCRIPTS.indexOf(c) >= 0;
    }
}
