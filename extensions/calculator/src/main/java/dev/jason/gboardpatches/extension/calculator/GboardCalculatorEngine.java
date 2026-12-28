package dev.jason.gboardpatches.extension.calculator;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

/** Bounded decimal arithmetic for the keyboard calculator. */
public final class GboardCalculatorEngine {
    static final int MAX_EXPRESSION_LENGTH = 128;
    static final int MAX_BINARY_OPERATIONS = 63;
    private static final int MAX_DEPTH = 16;
    private static final int MAX_EXPONENT = 999;
    private static final MathContext MC = new MathContext(16, RoundingMode.HALF_EVEN);
    private static final MathContext ROOT_CONTEXT = new MathContext(34, RoundingMode.HALF_EVEN);
    private static final BigDecimal TWO = BigDecimal.valueOf(2);
    private static final BigDecimal PI = new BigDecimal("3.141592653589793");

    private GboardCalculatorEngine() {
    }

    public static Evaluation evaluate(String expression) {
        return evaluate(expression, false, false);
    }

    static Evaluation evaluate(String expression, boolean explicit, boolean afterLetter) {
        if (expression == null || expression.isEmpty()) return Evaluation.EMPTY;
        if (expression.length() > MAX_EXPRESSION_LENGTH) {
            return Evaluation.error("Expression is too long");
        }
        Parser parser = new Parser(expression, explicit, afterLetter);
        parser.skipSpaces();
        if (parser.atEnd()) return Evaluation.EMPTY;
        try {
            BigDecimal value = parser.parseExpression();
            if (!parser.atEnd()) return Evaluation.error("Unexpected character");
            return new Evaluation(Status.VALID, value, "", parser.operations > 0
                    || parser.unaryOperation || (explicit && parser.percentOrPi));
        } catch (ParseFailure failure) {
            return failure == ParseFailure.INCOMPLETE
                    ? Evaluation.INCOMPLETE : Evaluation.error(failure.getMessage());
        } catch (ArithmeticException | NumberFormatException failure) {
            return Evaluation.error("Invalid arithmetic");
        }
    }

    public enum Status { EMPTY, INCOMPLETE, VALID, ERROR }

    public static final class Evaluation {
        private static final Evaluation EMPTY = new Evaluation(Status.EMPTY, null, "", false);
        private static final Evaluation INCOMPLETE =
                new Evaluation(Status.INCOMPLETE, null, "", false);
        private final Status status;
        private final BigDecimal value;
        private final String message;
        private final boolean suggest;

        private Evaluation(Status status, BigDecimal value, String message, boolean suggest) {
            this.status = status;
            this.value = value;
            this.message = message;
            this.suggest = suggest;
        }

        public Status getStatus() { return status; }
        public String getMessage() { return message; }
        public boolean isValid() { return status == Status.VALID; }

        public String getResult() {
            // checked() bounds plain output to at most a sign, "0.", 998 zeros and 16 digits.
            return value == null ? "" : value.stripTrailingZeros().toPlainString();
        }

        BigDecimal suggestionValue() {
            return suggest ? value : null;
        }

        private static Evaluation error(String message) {
            return new Evaluation(Status.ERROR, null, message, false);
        }
    }

    static int magnitude(BigDecimal value) {
        return value.precision() - value.scale() - 1;
    }

    private static BigDecimal checked(BigDecimal value) throws ParseFailure {
        if (value.signum() == 0) return BigDecimal.ZERO;
        if (Math.abs(magnitude(value)) > MAX_EXPONENT) {
            throw new ParseFailure("Result out of range");
        }
        return value;
    }

    private static BigDecimal root(BigDecimal value) throws ParseFailure {
        if (value.signum() < 0) throw new ParseFailure("Negative square root");
        if (value.signum() == 0) return BigDecimal.ZERO;
        // Only the mantissa [1, 100) goes through double. Refine in decimal before rounding.
        int shift = Math.floorDiv(magnitude(value), 2);
        BigDecimal scaled = value.scaleByPowerOfTen(-2 * shift);
        BigDecimal guess = BigDecimal.valueOf(Math.sqrt(scaled.doubleValue()));
        for (int i = 0; i < 2; i++) {
            guess = guess.add(scaled.divide(guess, ROOT_CONTEXT)).divide(TWO, ROOT_CONTEXT);
        }
        return guess.scaleByPowerOfTen(shift).round(MC);
    }

    private static final class Parser {
        private final String input;
        private final boolean explicit;
        private final boolean afterLetter;
        private int index;
        private int depth;
        private int powerDepth;
        private int operations;
        private int numberStart;
        private boolean unaryOperation;
        private boolean percentOrPi;
        // Returned alongside each term. Parentheses and products clear relative-percent intent.
        private boolean directPercent;

        Parser(String input, boolean explicit, boolean afterLetter) {
            this.input = input;
            this.explicit = explicit;
            this.afterLetter = afterLetter;
        }

        private BigDecimal parseExpression() throws ParseFailure {
            BigDecimal value = parseTerm();
            boolean ratios = directPercent;
            while (peek() == '+' || peek() == '-') {
                char operator = peek();
                index++;
                operation();
                BigDecimal right = parseTerm();
                if (directPercent && !ratios) right = checked(value.multiply(right, MC));
                ratios &= directPercent;
                value = checked(operator == '+' ? value.add(right, MC) : value.subtract(right, MC));
            }
            return value;
        }

        private BigDecimal parseTerm() throws ParseFailure {
            BigDecimal value = parseFactor();
            boolean divisor = false;
            while (true) {
                int previousEnd = index;
                skipSpaces();
                char operator = peek();
                if (operator == '*' || operator == '/') {
                    index++;
                } else if (operator == 'x' || operator == 'X') {
                    consumeLetterProduct(previousEnd);
                } else if (index == previousEnd && implicitProduct(operator)) {
                    if (divisor) throw new ParseFailure("Ambiguous divisor");
                } else {
                    return value;
                }
                operation();
                divisor = operator == '/';
                BigDecimal right = parseFactor();
                if (divisor && right.signum() == 0) throw new ParseFailure("Cannot divide by zero");
                value = checked(divisor ? value.divide(right, MC) : value.multiply(right, MC));
                directPercent = false;
            }
        }

        private boolean implicitProduct(char next) {
            if (next != '(' && next != 'π' && next != '√') return false;
            char last = GboardCalculatorSymbols.canonical(input.charAt(index - 1));
            return last == ')' || Character.isDigit(last);
        }

        private void consumeLetterProduct(int previousEnd) throws ParseFailure {
            int operator = index++;
            skipSpaces();
            boolean spaced = operator == previousEnd + 1 && index == operator + 2
                    && input.charAt(previousEnd) == ' ' && input.charAt(operator + 1) == ' ';
            boolean compact = operator == previousEnd && index == operator + 1;
            boolean model = afterLetter && numberStart == 0;
            boolean hex = compact && previousEnd == numberStart + 1
                    && GboardCalculatorSymbols.canonical(input.charAt(numberStart)) == '0';
            if (model || hex || !Character.isDigit(input.charAt(previousEnd - 1))
                    || !Character.isDigit(peek()) || !(spaced || (explicit && compact))) {
                throw new ParseFailure("Not a numeric product");
            }
        }

        private BigDecimal parseFactor() throws ParseFailure {
            BigDecimal value = parseSignedPower();
            int end = index;
            skipSpaces();
            directPercent = consume('%');
            if (directPercent) {
                percentOrPi = true;
                return checked(value.scaleByPowerOfTen(-2));
            }
            index = end;
            return value;
        }

        private BigDecimal parseSignedPower() throws ParseFailure {
            skipSpaces();
            boolean negative = false;
            while (peek() == '+' || peek() == '-') {
                if (peek() == '-') negative = !negative;
                index++;
                skipSpaces();
            }
            int roots = 0;
            while (consume('√')) {
                if (++roots > MAX_DEPTH) throw new ParseFailure("Too many roots");
                unaryOperation = true;
                skipSpaces();
            }
            BigDecimal value = parsePrimary();
            while (roots-- > 0) value = root(value);
            if (peek() == '²' || peek() == '³') {
                unaryOperation = true;
                int exponent = peek() == '²' ? 2 : 3;
                index++;
                value = checked(value.pow(exponent, MC));
            }
            int end = index;
            skipSpaces();
            if (peek() == '^' || input.startsWith("**", index)) {
                index += peek() == '^' ? 1 : 2;
                operation();
                if (++powerDepth > MAX_DEPTH) throw new ParseFailure("Too many powers");
                BigDecimal exponent = parseSignedPower();
                powerDepth--;
                if (exponent.abs().compareTo(BigDecimal.valueOf(MAX_EXPONENT)) > 0
                        || (value.signum() == 0 && exponent.signum() <= 0)) {
                    throw new ParseFailure("Invalid power");
                }
                value = checked(value.pow(exponent.intValueExact(), MC));
            } else {
                index = end;
            }
            return negative ? value.negate() : value;
        }

        private BigDecimal parsePrimary() throws ParseFailure {
            if (atEnd()) throw ParseFailure.INCOMPLETE;
            if (consume('(')) {
                if (++depth > MAX_DEPTH) throw new ParseFailure("Too many parentheses");
                BigDecimal value = parseExpression();
                if (!consume(')')) {
                    throw atEnd() ? ParseFailure.INCOMPLETE : new ParseFailure("Missing parenthesis");
                }
                depth--;
                return value;
            }
            if (consume('π')) {
                percentOrPi = true;
                return PI;
            }
            return parseNumber();
        }

        private BigDecimal parseNumber() throws ParseFailure {
            numberStart = index;
            int start = index;
            int digits = consumeDigits();
            boolean grouped = peek() == ',';
            if (grouped) {
                if (digits == 0 || digits > 3) throw new ParseFailure("Invalid first group");
                while (consume(',')) {
                    if (consumeDigits() != 3) throw new ParseFailure("Invalid digit group");
                }
            }
            if (consume('.')) digits += consumeDigits();
            if (digits == 0) throw new ParseFailure("Number expected");
            BigDecimal value;
            if (index == start + 1) {
                value = BigDecimal.valueOf(Character.digit(input.charAt(start), 10));
            } else {
                String literal = input.substring(start, index);
                if (grouped) literal = literal.replace(",", "");
                // Rounding a fractional exponent to an integer changes which powers are legal.
                // Keep exponent literals exact until the next arithmetic operation.
                value = new BigDecimal(literal.replace('．', '.'),
                        powerDepth > 0 ? MathContext.UNLIMITED : MC);
            }
            if (consume('e') || consume('E')) {
                value = value.scaleByPowerOfTen(parseExponent(false));
            } else if (input.startsWith("×10", index) && index + 3 < input.length()
                    && isExponentSymbol(input.charAt(index + 3))) {
                index += 3;
                value = value.scaleByPowerOfTen(parseExponent(true));
            }
            return checked(value);
        }

        private int consumeDigits() {
            int start = index;
            while (Character.isDigit(peek())) index++;
            return index - start;
        }

        private boolean isExponentSymbol(char c) {
            return c == '⁻' || c == '⁺' || GboardCalculatorSymbols.SUPERSCRIPTS.indexOf(c) >= 0;
        }

        private int parseExponent(boolean superscript) throws ParseFailure {
            boolean negative = consume(superscript ? '⁻' : '-');
            if (!negative) consume(superscript ? '⁺' : '+');
            int start = index;
            int exponent = 0;
            while (!atEnd()) {
                int digit = superscript ? GboardCalculatorSymbols.SUPERSCRIPTS.indexOf(peek())
                        : Character.digit(peek(), 10);
                if (digit < 0) break;
                exponent = exponent * 10 + digit;
                if (exponent > MAX_EXPONENT) throw new ParseFailure("Exponent out of range");
                index++;
            }
            if (index == start) {
                throw atEnd() ? ParseFailure.INCOMPLETE : new ParseFailure("Exponent expected");
            }
            return negative ? -exponent : exponent;
        }

        private void operation() throws ParseFailure {
            if (++operations > MAX_BINARY_OPERATIONS) throw new ParseFailure("Too many operations");
        }

        private char peek() {
            return atEnd() ? '\0' : GboardCalculatorSymbols.canonical(input.charAt(index));
        }

        private boolean consume(char expected) {
            if (peek() != expected) return false;
            index++;
            return true;
        }

        private void skipSpaces() {
            while (!atEnd() && Character.isWhitespace(input.charAt(index))) index++;
        }

        private boolean atEnd() {
            return index >= input.length();
        }
    }

    private static final class ParseFailure extends Exception {
        static final ParseFailure INCOMPLETE = new ParseFailure("");

        ParseFailure(String message) {
            super(message, null, false, false);
        }
    }
}
