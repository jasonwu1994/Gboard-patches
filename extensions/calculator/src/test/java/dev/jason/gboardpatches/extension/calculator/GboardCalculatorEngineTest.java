package dev.jason.gboardpatches.extension.calculator;

import org.junit.Assert;
import org.junit.Test;

public final class GboardCalculatorEngineTest {
    @Test
    public void appliesOperatorPrecedenceParenthesesAndUnicodeOperators() {
        assertResult("2+3*4", "14");
        assertResult("(2+3)*4", "20");
        assertResult("\uff082+3\uff09/5", "1");
        assertResult("12.5\u00d72\u22125\u00f72", "22.5");
    }

    @Test
    public void supportsUnarySignsAndSixteenDigitArithmeticPrecision() {
        assertResult("-2*-3", "6");
        assertResult("-(2+3)", "-5");
        assertResult("12345678901234567+0", "12345678901234570");
    }

    @Test
    public void distinguishesIncompleteInvalidAndOversizedExpressions() {
        Assert.assertEquals(GboardCalculatorEngine.Status.INCOMPLETE,
                GboardCalculatorEngine.evaluate("2+").getStatus());
        Assert.assertEquals(GboardCalculatorEngine.Status.INCOMPLETE,
                GboardCalculatorEngine.evaluate("(2+3").getStatus());
        Assert.assertEquals(GboardCalculatorEngine.Status.ERROR,
                GboardCalculatorEngine.evaluate("2+a").getStatus());
        Assert.assertEquals(GboardCalculatorEngine.Status.ERROR,
                GboardCalculatorEngine.evaluate("1/0").getStatus());
        Assert.assertEquals(GboardCalculatorEngine.Status.ERROR,
                GboardCalculatorEngine.evaluate(" ".repeat(128) + "1+1").getStatus());
    }

    @Test
    public void enforcesOperatorAndParenthesesBudgets() {
        assertResult("1+".repeat(63) + "1", "64");
        Assert.assertEquals(GboardCalculatorEngine.Status.ERROR,
                GboardCalculatorEngine.evaluate("1+".repeat(64) + "1").getStatus());
        assertResult("(".repeat(16) + "1+1" + ")".repeat(16), "2");
        Assert.assertEquals(GboardCalculatorEngine.Status.ERROR,
                GboardCalculatorEngine.evaluate(
                        "(".repeat(17) + "1+1" + ")".repeat(17)).getStatus());
    }

    @Test
    public void handlesMaximumLengthNumbersAndUnaryPrefixesWithinFixedBudgets() {
        String left = "1" + "0".repeat(62);
        String right = "1" + "0".repeat(63);
        assertResult(left + "*" + right, "1" + "0".repeat(125));
        assertResult("-".repeat(120) + "1+1", "2");
    }

    private static void assertResult(String expression, String expected) {
        GboardCalculatorEngine.Evaluation evaluation =
                GboardCalculatorEngine.evaluate(expression);
        Assert.assertEquals(GboardCalculatorEngine.Status.VALID, evaluation.getStatus());
        Assert.assertEquals(expected, evaluation.getResult());
    }

    @Test public void recognizesGroupedNumbersAndFullWidthOperators() {
        assertResult("（５０＋３０）＊２－１２．５／５", "157.5");
        assertResult("1,299.99-5%", "1234.9905");
        assertResult("1,000,000/4", "250000");
        assertResult("5⋅6", "30");
        reject("1,23+4", "1,2345+6", "1234,567", "1.2,345", "1,,234", "2:3", "1.2.3");
    }

    @Test public void discountsUseTheAccumulatedValueAndOnlyABarePercentageOnTheRight() {
        assertResult("100-20%", "80");
        assertResult("100+10％", "110");
        assertResult("350*15%", "52.5");
        assertResult("200/50%", "400");
        assertResult("100-10%-10%", "81");
        assertResult("100+10%+10%", "121");
        assertResult("10+5-10%", "13.5");
        assertResult("20-5+10%", "16.5");
        assertResult("50%+50%", "1");
        assertResult("30%+20%", "0.5");
        assertResult("200-(10+5)%", "170");
        assertResult("100+10%*2", "100.2");
        assertResult("100+(10%)", "100.1");
        reject("1%%", "1%2", "%", "5%0", "1/0%");
    }

    @Test public void powersRootsAndImplicitProductsHaveExplicitPrecedence() {
        assertResult("-2^2", "-4");
        assertResult("(-2)^2", "4");
        assertResult("2^3^2", "512");
        assertResult("2^-3", "0.125");
        assertResult("√2", "1.414213562373095");
        assertResult("π", "3.141592653589793");
        assertResult("√(3²+4²)", "5");
        assertResult("3(2+5)²", "147");
        assertResult("2√9", "6");
        assertResult("6/(2(1+2))", "1");
        assertResult("(6/2)(1+2)", "9");
        assertResult("2 x 3", "6");
        reject("0^0", "0^-1", "2^0.5", "√(-1)", "2 (3+4)", "(02)12345678",
                "6/2(1+2)", "2***3", "2××3", "2＊＊3", "2⁴", "2²³", "pi", "sqrt(4)");
    }

    @Test public void boundsEveryIntermediateAndKeepsExtremeValuesDecimal() {
        assertResult("2.5e-3*1000", "2.5");
        assertResult("1×10⁻⁴*10000", "1");
        assertResult("1×10³+5", "1005");
        assertResult("√1e-998*1e499", "1");
        assertResult("√1e998/1e499", "1");
        assertResult("10^999/1e999", "1");
        assertResult("10^-999*1e999", "1");
        assertResult("1^".repeat(16) + "1", "1");
        reject("1^".repeat(17) + "1", "√".repeat(17) + "4", "1e1000", "1e-1000",
                "0e999999999999999", "2^1000", "1^-1000", "1×10⁻¹⁰⁰⁰", "1e999*10/10",
                "1e-999/10*10", "(1e999)^999", "1e999+9e999", "1e-999%", "1/0", "1e2.5");
    }

    private static void reject(String... expressions) {
        for (String expression : expressions) {
            Assert.assertFalse(expression, GboardCalculatorEngine.evaluate(expression).isValid());
        }
    }

    @Test public void implicitAndPowerOperationsUseTheSameBinaryBudget() {
        assertResult("0π+".repeat(31) + "1^1", "1");
        reject("1π+".repeat(31) + "1^1+1", "1π+".repeat(32) + "1");
    }

    @Test public void roundingCannotMakeAFractionalPowerIntegral() {
        reject("(-2)^1.0000000000000001", "2^999.00000000000001", "2^(-1.0000000000000001)",
                "2^9.9999999999999999e-1");
        assertResult("2^3.0000000000000000", "8");
        assertResult("2^(1.5+0.5)", "4");
    }
}
