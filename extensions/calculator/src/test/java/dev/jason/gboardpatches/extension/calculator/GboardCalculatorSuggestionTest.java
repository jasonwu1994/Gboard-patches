package dev.jason.gboardpatches.extension.calculator;

import org.junit.Assert;
import org.junit.Test;

public final class GboardCalculatorSuggestionTest {
    @Test
    public void exposesEquationAndAnswerWithOrWithoutTrailingEquals() {
        GboardCalculatorSuggestion.Candidate plain = candidate("1+1");
        GboardCalculatorSuggestion.Candidate equals = candidate("1+1=");
        GboardCalculatorSuggestion.Candidate fullWidthEquals = candidate("1+1\uff1d");

        Assert.assertEquals("1+1=2", plain.getEquation());
        Assert.assertEquals("2", plain.getResult());
        Assert.assertEquals("1+1=2", equals.getEquation());
        Assert.assertEquals(4, equals.getDeleteBeforeCursorCount());
        Assert.assertEquals("1+1=2", fullWidthEquals.getEquation());
    }

    @Test
    public void roundsDisplayAndUsesPortableScientificNotation() {
        Assert.assertEquals("8987+865.73883=9852.73883",
                candidate("8987+865.73883").getEquation());
        Assert.assertEquals("1.54\u00d710\u00b2\u00b9",
                candidate("1540000000000*1000000000").getResult());
        Assert.assertEquals("999999999999",
                candidate("999999999999+0").getResult());
    }

    @Test
    public void acceptsSingleSpacesAndFullWidthParenthesesButRejectsInvalidWhitespace() {
        Assert.assertEquals("1 + 1=2", candidate("1 + 1 ").getEquation());
        Assert.assertEquals("\uff082+3\uff09/5=1",
                candidate("\uff082+3\uff09/5").getEquation());
        Assert.assertNull(GboardCalculatorSuggestion.fromTextBeforeCursor("1+1  "));
        Assert.assertNull(GboardCalculatorSuggestion.fromTextBeforeCursor("1  +1"));
        Assert.assertNull(GboardCalculatorSuggestion.fromTextBeforeCursor("1+\t1"));
    }

    @Test
    public void lineBreaksAreHardBoundariesAndEarlierExpressionsDoNotInterfere() {
        GboardCalculatorSuggestion.Candidate candidate = candidate(
                "8.44-67755877785543678=\n\n\n"
                        + "\uff081+2\uff09\u00f71+-*\n\n\n\n1+11");
        Assert.assertEquals("1+11=12", candidate.getEquation());
        Assert.assertEquals(4, candidate.getDeleteBeforeCursorCount());
        Assert.assertEquals("2+3=5", candidate("1+\n2+3").getEquation());
        Assert.assertNull(GboardCalculatorSuggestion.fromTextBeforeCursor("1+11\n"));
    }

    @Test
    public void rejectsIncompleteInvalidAndTruncatedExpressions() {
        Assert.assertNull(GboardCalculatorSuggestion.fromTextBeforeCursor("42"));
        Assert.assertNull(GboardCalculatorSuggestion.fromTextBeforeCursor("2+"));
        Assert.assertNull(GboardCalculatorSuggestion.fromTextBeforeCursor("2+a"));
        Assert.assertNull(GboardCalculatorSuggestion.fromTextBeforeCursor(
                "1+".repeat(70) + "1"));
    }

    private static GboardCalculatorSuggestion.Candidate candidate(String value) {
        GboardCalculatorSuggestion.Candidate candidate =
                GboardCalculatorSuggestion.fromTextBeforeCursor(value);
        Assert.assertNotNull(candidate);
        return candidate;
    }

    @Test
    public void replacesOnlyTheRecognizedTailEvenWhenThePrefixLooksNumeric() {
        replacement("1,23+4", "23+4", "27", 4, "1,27", "1,23+4=27");
        replacement("1,5+2", "5+2", "7", 3, "1,7", "1,5+2=7");
        replacement("1,2345+6", "2345+6", "2351", 6, "1,2351", "1,2345+6=2351");
        replacement("12@3+4", "3+4", "7", 3, "12@7", "12@3+4=7");
        replacement("box2+3", "2+3", "5", 3, "box5", "box2+3=5");
        replacement("12x34+5", "34+5", "39", 4, "12x39", "12x34+5=39");
        for (String text : new String[] {"(2 + 3+4", "1/0", "1+1==", "1+1  ", "1+\t2+3"}) {
            Assert.assertNull(text, GboardCalculatorSuggestion.fromTextBeforeCursor(text));
        }
    }

    private static void replacement(String text, String expression, String answer, int count,
            String right, String left) {
        var candidate = GboardCalculatorSuggestion.fromTextBeforeCursor(text);
        Assert.assertNotNull(text, candidate);
        Assert.assertEquals(text, expression, candidate.getExpression());
        Assert.assertEquals(text, answer, candidate.getResult());
        Assert.assertEquals(text, count, candidate.getDeleteBeforeCursorCount());
        String prefix = text.substring(0, text.length() - candidate.getDeleteBeforeCursorCount());
        Assert.assertEquals(text, right, prefix + candidate.getResult());
        Assert.assertEquals(text, left, prefix + candidate.getEquation());
    }

    @Test public void expandedSyntaxPreservesTheOriginalRangeAndLabels() {
        replacement("Total. 3+4", "3+4", "7", 3, "Total. 7", "Total. 3+4=7");
        replacement("Room 12 3+4", "3+4", "7", 3, "Room 12 7", "Room 12 3+4=7");
        replacement("費用 2**3＝ ", "2**3", "8", 6, "費用 8", "費用 2**3=8");
        replacement("Price 1,234*2", "1,234*2", "2,468", 7, "Price 2,468", "Price 1,234*2=2,468");
        replacement("2^3+4", "2^3+4", "12", 5, "12", "2^3+4=12");
        replacement("１＋２*３", "１＋２*３", "7", 5, "7", "１＋２*３=7");
        replacement("1e3+4", "1e3+4", "1004", 5, "1004", "1e3+4=1004");
        replacement("12x34+5=", "12x34+5", "413", 8, "413", "12x34+5=413");
    }

    @Test public void roundsOnlyTheFinalAnswerToSixPlacesAndKeepsSmallNonzeroValues() {
        answers("1/3", "0.333333", "1/3*3", "1", "1/800", "0.00125", "1/1500", "0.000667",
                "1/2000000", "0.000001", "-1/2000000", "-0.000001",
                "1/20000000", "5×10⁻⁸", "4.9999999e-7+0", "5×10⁻⁷",
                "9.9999995e-9+0", "1×10⁻⁸", "1.2345675e14+0", "1.234568×10¹⁴");
    }

    @Test public void showsGroupedAndScientificAnswersOnlyWhereNeeded() {
        answers("（５０＋３０）＊２", "160", "１２．５×４", "50", "5⋅6", "30",
                "1,000,000/4", "250,000", "1,000+0.5", "1,000.5", "1000+200", "1200",
                "1,299.99-5%", "1,234.9905", "-1,234*2", "-2,468", "1/10000", "0.0001",
                "2^-12", "0.000244", "-1/1000000", "-0.000001", "1/2000", "0.0005",
                "1E6/2", "500000", "2.5e-3*1000", "2.5", "1×10³+5", "1005",
                "1×10⁻⁴*10000", "1", "1e-999+0", "1×10⁻⁹⁹⁹", "1e999+0", "1×10⁹⁹⁹",
                "9.99999e-6+0", "0.00001", "0*1e-999", "0", "1,000*1e10", "1×10¹³");
    }

    @Test public void showsCompletedOperationsAndHonorsExplicitIntent() {
        answers("2^10", "1024", "2**10", "1024", "２＾１０", "1024", "5²", "25",
                "3³", "27", "(2+3)²", "25", "3²+4²", "25", "√2", "1.414214", "√16", "4",
                "2π", "6.283185", "π*3²", "28.274334", "2π*5", "31.415927", "2(3+4)", "14",
                "(1+2)(3+4)", "21", "3(2+5)²", "147", "6/(2(1+2))", "1", "(6/2)(1+2)", "9",
                "2 x 3", "6", "2 X 3", "6", "2x3=", "6", "1920X1080＝", "2073600",
                "50%=", "0.5", "π＝", "3.141593", "100-10%-10%", "81", "20-5+10%", "16.5");
        hidden("50%", "π", "2x3", "1920x1080", "0x10", "0x10=", "A4x2", "A4x2=",
                "1,299", "1,299=", "1e3", "1e-3", "1×10³", "42=", "2 x3=", "2x 3=",
                "(02)12345678", "2 (3+4)", "6/2(1+2)", "0^0", "0^-1", "2^0.5", "√(-1)");
    }

    @Test public void filtersOnlyRealWholeDatesWithConsistentAsciiSeparators() {
        hidden("2026/12/25", "25-12-2026", "12/25/2026", "Feb. 2024-2-29",
                "29/02/2000", "2026-1-1 ", "2/29/2024");
        answers("2026/12/25=", "6.753333", "2026-02-31", "1993", "1900-2-29", "1869",
                "2026-12-25+1", "1990", "2026-12/3", "2022", "2026－12－25", "1989",
                "25/12", "2.083333", "16-8", "8", "12/3/12", "0.333333");
    }

    @Test public void skipsExtractingPlainNumbersAndDatesFromTheEditor() {
        for (String input : new String[] {"hello", "費用 1,234.50", "１２．３", "15.6=", "2026/12/25"}) {
            CharSequence editor = new CharSequence() {
                public int length() { return input.length(); }
                public char charAt(int index) { return input.charAt(index); }
                public CharSequence subSequence(int start, int end) {
                    throw new AssertionError("unnecessary editor slice: " + input);
                }
            };
            Assert.assertNull(input, GboardCalculatorSuggestion.fromTextBeforeCursor(editor));
        }
        answers("1,234.50+1", "1,235.5", "１２．３＋４", "16.3", "2026/12/25=", "6.753333",
                "2026-02-31", "1993", "2π", "6.283185", "50%=", "0.5");
    }

    @Test public void checksLengthBeforeRemovingSuffixOrNormalizing() {
        String limit = "1+".repeat(63) + "1";
        answers(limit + "=", "64");
        hidden(limit + "= ", "1+".repeat(64) + "1", "1".repeat(128) + "+1",
                " ".repeat(255), "(".repeat(17) + "1+1" + ")".repeat(17), "1^".repeat(17) + "1");
    }

    private static void answers(String... pairs) {
        for (int i = 0; i < pairs.length; i += 2) {
            String input = pairs[i];
            String raw = input.replaceFirst("[=＝]$", "");
            replacement(input, raw, pairs[i + 1], input.length(), pairs[i + 1],
                    raw + "=" + pairs[i + 1]);
        }
    }

    private static void hidden(String... inputs) {
        for (String input : inputs) {
            Assert.assertNull(input, GboardCalculatorSuggestion.fromTextBeforeCursor(input));
        }
    }

    @Test public void typingAndBackspacingNeverReuseAnEarlierAnswer() {
        trace("1+1= ", null, null, null, "2", "2", "2");
        trace("1,234*2", null, null, null, null, null, null, null, "2,468");
        trace("2**3＝ ", null, null, null, null, "8", "8", "8");
        trace("100-10%", null, null, null, null, null, "99", "90", "90");
        trace("1e-3+4", null, null, null, null, null, null, "4.001");
        trace("2x3=", null, null, null, null, "6");
        trace("25/12", null, null, null, null, "25", "2.083333");
    }

    private static void trace(String input, String... expected) {
        for (int i = 0; i <= input.length() * 2; i++) {
            int length = input.length() - Math.abs(input.length() - i);
            String prefix = input.substring(0, length);
            var candidate = GboardCalculatorSuggestion.fromTextBeforeCursor(prefix);
            Assert.assertEquals(prefix, expected[length], candidate == null ? null : candidate.getResult());
            if (candidate != null) Assert.assertEquals(length, candidate.getDeleteBeforeCursorCount());
        }
    }

    @Test public void letterProductsExcludeLongerModelsAndEmbeddedHexPrefixes() {
        hidden("AB123x4=", "2+0X10=", "A4 x 2=", "A12x34＝");
        answers("10x2=", "20", "0 x 10", "0", "2+3X4=", "14");
        replacement("A12x34+5=", "34+5", "39", 5, "A12x39", "A12x34+5=39");
    }

    @Test public void expandedOperatorsDoNotBypassTheLengthBudget() {
        hidden("1＋".repeat(63) + "1+1", "1＋".repeat(62) + "1+1= ");
        replacement("1".repeat(200) + "@3+4", "3+4", "7", 3,
                "1".repeat(200) + "@7", "1".repeat(200) + "@3+4=7");
    }

    @Test public void punctuationBeforeANewExpressionIsNotPartOfItsReplacement() {
        replacement("Total, 1,234+5", "1,234+5", "1,239", 7, "Total, 1,239", "Total, 1,234+5=1,239");
        replacement("Offer: 10% off. 2π", "2π", "6.283185", 2,
                "Offer: 10% off. 6.283185", "Offer: 10% off. 2π=6.283185");
        replacement("12@2^3+4", "2^3+4", "12", 5, "12@12", "12@2^3+4=12");
        replacement("1,23+4＝ ", "23+4", "27", 6, "1,27", "1,23+4=27");
    }

    @Test public void anyNewSyntaxFailureStillAllowsAnOldValidSuffix() {
        for (String prefix : new String[] {"1,", "2^", "3％", "2²", "2x", "1e", "9⋅", "1＋"}) {
            String text = prefix + "3+4";
            var result = GboardCalculatorSuggestion.fromTextBeforeCursor(text);
            Assert.assertNotNull(text, result);
        }
        replacement("1e1000+1", "1000+1", "1001", 6, "1e1001", "1e1000+1=1001");
    }
}
