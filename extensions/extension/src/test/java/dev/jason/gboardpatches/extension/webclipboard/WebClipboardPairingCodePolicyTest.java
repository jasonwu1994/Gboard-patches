package dev.jason.gboardpatches.extension.webclipboard;

import org.junit.Assert;
import org.junit.Test;

import java.security.SecureRandom;

public final class WebClipboardPairingCodePolicyTest {
    @Test
    public void acceptsFourToTwentyAsciiLettersOrDigits() {
        Assert.assertTrue(WebClipboardPairingCodePolicy.isValid("0000"));
        Assert.assertTrue(WebClipboardPairingCodePolicy.isValid("aZ09"));
        Assert.assertTrue(WebClipboardPairingCodePolicy.isValid("A".repeat(20)));
    }

    @Test
    public void rejectsCodesOutsideTheLengthRange() {
        Assert.assertFalse(WebClipboardPairingCodePolicy.isValid(null));
        Assert.assertFalse(WebClipboardPairingCodePolicy.isValid(""));
        Assert.assertFalse(WebClipboardPairingCodePolicy.isValid("123"));
        Assert.assertFalse(WebClipboardPairingCodePolicy.isValid("A".repeat(21)));
    }

    @Test
    public void rejectsAnythingThatIsNotAnAsciiLetterOrDigit() {
        Assert.assertFalse(WebClipboardPairingCodePolicy.isValid("12 34"));
        Assert.assertFalse(WebClipboardPairingCodePolicy.isValid(" 1234"));
        Assert.assertFalse(WebClipboardPairingCodePolicy.isValid("12-34"));
        Assert.assertFalse(WebClipboardPairingCodePolicy.isValid("abc_"));
        Assert.assertFalse(WebClipboardPairingCodePolicy.isValid("12\n34"));
        Assert.assertFalse(WebClipboardPairingCodePolicy.isValid("12é34"));
        // Full-width and other non-ASCII digits are not accepted as digits.
        Assert.assertFalse(WebClipboardPairingCodePolicy.isValid("１２３４"));
        Assert.assertFalse(WebClipboardPairingCodePolicy.isValid("١٢٣٤"));
    }

    @Test
    public void generatedCodesAreFourDigits() {
        SecureRandom random = new SecureRandom();
        for (int index = 0; index < 500; index++) {
            String code = WebClipboardPairingCodePolicy.generate(random);
            Assert.assertTrue(code, code.matches("[0-9]{4}"));
            Assert.assertTrue(WebClipboardPairingCodePolicy.isGeneratedFormat(code));
        }
        Assert.assertTrue(WebClipboardPairingCodePolicy.generate(null).matches("[0-9]{4}"));
    }

    @Test
    public void onlyGeneratedFormatCodesAdvertiseTheirLength() {
        Assert.assertEquals(4, WebClipboardPairingCodePolicy.advertisedLength("0042"));
        Assert.assertEquals(0, WebClipboardPairingCodePolicy.advertisedLength("12345"));
        Assert.assertEquals(0, WebClipboardPairingCodePolicy.advertisedLength("12a4"));
        Assert.assertEquals(0, WebClipboardPairingCodePolicy.advertisedLength("abcdefgh"));
        Assert.assertEquals(0, WebClipboardPairingCodePolicy.advertisedLength(""));
        Assert.assertEquals(0, WebClipboardPairingCodePolicy.advertisedLength(null));
    }

    @Test
    public void matchingIsExactAndCaseSensitive() {
        Assert.assertTrue(WebClipboardPairingCodePolicy.matches("AbCd12", "AbCd12"));
        Assert.assertFalse(WebClipboardPairingCodePolicy.matches("AbCd12", "abcd12"));
        Assert.assertFalse(WebClipboardPairingCodePolicy.matches("1234", "12345"));
        Assert.assertFalse(WebClipboardPairingCodePolicy.matches("12345", "1234"));
    }

    @Test
    public void suppliedCodeIsNeverReducedToItsDigitsOrItsLastCharacters() {
        // Lenient matching would let these through when the code is 1234.
        Assert.assertFalse(WebClipboardPairingCodePolicy.matches("1234", "99991234"));
        Assert.assertFalse(WebClipboardPairingCodePolicy.matches("1234", "a1b2c3d4"));
        Assert.assertFalse(WebClipboardPairingCodePolicy.matches("1234", "12-34"));
        // A value with no digits must not fall back to an all-zero code.
        Assert.assertFalse(WebClipboardPairingCodePolicy.matches("0000", "abc"));
        Assert.assertFalse(WebClipboardPairingCodePolicy.matches("0000", ""));
        Assert.assertFalse(WebClipboardPairingCodePolicy.matches("0000", null));
    }

    @Test
    public void malformedExpectedCodeMatchesNothing() {
        Assert.assertFalse(WebClipboardPairingCodePolicy.matches("", ""));
        Assert.assertFalse(WebClipboardPairingCodePolicy.matches(null, null));
        Assert.assertFalse(WebClipboardPairingCodePolicy.matches("12", "12"));
        Assert.assertFalse(WebClipboardPairingCodePolicy.matches("12 34", "12 34"));
    }

    @Test
    public void attemptIdentityIsBoundedForOversizedValues() {
        Assert.assertEquals("", WebClipboardPairingCodePolicy.attemptIdentity(null));
        Assert.assertEquals("9999", WebClipboardPairingCodePolicy.attemptIdentity("9999"));
        String first = WebClipboardPairingCodePolicy.attemptIdentity("9".repeat(21));
        String second = WebClipboardPairingCodePolicy.attemptIdentity("8".repeat(100_000));
        Assert.assertEquals(first, second);
        Assert.assertTrue(first.length() <= WebClipboardPairingCodePolicy.MAX_LENGTH);
        // The shared identity can never be confused with a real code.
        Assert.assertFalse(WebClipboardPairingCodePolicy.isValid(first));
    }
}
