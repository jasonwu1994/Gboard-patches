package dev.jason.gboardpatches.extension.hidelongpressaccents;

import java.util.List;
import java.util.Set;

import org.junit.Assert;
import org.junit.Test;

public final class GboardHideLongPressAccentsPolicyTest {
    @Test
    public void recognizesLatinLetterKeysOnly() {
        Assert.assertTrue(GboardHideLongPressAccentsPolicy.isLatinLetterKey("a"));
        Assert.assertTrue(GboardHideLongPressAccentsPolicy.isLatinLetterKey("A"));
        Assert.assertTrue(GboardHideLongPressAccentsPolicy.isLatinLetterKey("e"));
        Assert.assertTrue(GboardHideLongPressAccentsPolicy.isLatinLetterKey("\u00f1"));
        Assert.assertTrue(GboardHideLongPressAccentsPolicy.isLatinLetterKey("\u00df"));

        Assert.assertFalse(GboardHideLongPressAccentsPolicy.isLatinLetterKey(null));
        Assert.assertFalse(GboardHideLongPressAccentsPolicy.isLatinLetterKey(""));
        Assert.assertFalse(GboardHideLongPressAccentsPolicy.isLatinLetterKey("ab"));
        Assert.assertFalse(GboardHideLongPressAccentsPolicy.isLatinLetterKey("1"));
        Assert.assertFalse(GboardHideLongPressAccentsPolicy.isLatinLetterKey("@"));
        Assert.assertFalse(GboardHideLongPressAccentsPolicy.isLatinLetterKey("\uff41"));
        Assert.assertFalse(GboardHideLongPressAccentsPolicy.isLatinLetterKey("\uff21"));
        Assert.assertFalse(GboardHideLongPressAccentsPolicy.isLatinLetterKey("\u3105"));
        Assert.assertFalse(GboardHideLongPressAccentsPolicy.isLatinLetterKey("\u3042"));
        Assert.assertFalse(GboardHideLongPressAccentsPolicy.isLatinLetterKey("\u0430"));
        Assert.assertFalse(GboardHideLongPressAccentsPolicy.isLatinLetterKey("\u03b1"));
        Assert.assertFalse(GboardHideLongPressAccentsPolicy.isLatinLetterKey(Integer.valueOf(65)));
    }

    @Test
    public void classifiesAccentedLatinVariantsWithoutTouchingSymbolsOrDigits() {
        String[] accents = {
                "\u00e0", "\u00e1", "\u00e2", "\u00e3", "\u00e4", "\u00e5", "\u00e6", "\u0101",
                "\u00c0", "\u00c1", "\u00c6",
                "\u00e7", "\u0107", "\u010d", "\u00c7",
                "\u00e9", "\u00e8", "\u00ea", "\u00eb", "\u0113",
                "\u00f1", "\u00f3", "\u00f4", "\u00f5", "\u00f6", "\u0153", "\u00f8",
                "\u00df", "\u011f", "\u0131", "\u015f", "\u00ff",
                "a\u0301", "e\u0302"
        };
        for (String accent : accents) {
            Assert.assertTrue("Expected accented variant: " + accent,
                    GboardHideLongPressAccentsPolicy.isLatinAccentedVariant(accent));
        }

        String[] nonAccents = {
                null, "", "1", "2", "3", "0",
                "@", "#", "$", "%", "&", "*", "(", ")", "-", "_", "+", "=",
                "?", "!", ",", ".", ";", ":", "/", "\\", "'", "\"", "\u20ac", "\u00a3",
                "a", "A", "z", "Z",
                "\uff41", "\uff21", "caf\u00e9", "\u00fcber",
                "\u3105", "\u3042", "\u0430", "\u2665",
                "select_all", "123"
        };
        for (String nonAccent : nonAccents) {
            Assert.assertFalse("Expected non-accent to be kept: " + nonAccent,
                    GboardHideLongPressAccentsPolicy.isLatinAccentedVariant(nonAccent));
        }
        Assert.assertFalse(
                GboardHideLongPressAccentsPolicy.isLatinAccentedVariant(Integer.valueOf(1)));
    }

    @Test
    public void keepsCustomAccentsCaseInsensitivelyAndMergesLanguagePresets() {
        Set<String> french = GboardHideLongPressAccentsPolicy.parseKeptKeys(
                "à â, æ ç É è ê ë a 1 @");
        Assert.assertEquals("àâæçéèêë", GboardHideLongPressAccentsPolicy.normalizeKeptChars(
                "à â, æ ç É è ê ë a 1 @"));
        Assert.assertFalse(GboardHideLongPressAccentsPolicy.shouldHideVariant("à", french));
        Assert.assertFalse(GboardHideLongPressAccentsPolicy.shouldHideVariant("À", french));
        Assert.assertFalse(GboardHideLongPressAccentsPolicy.shouldHideVariant("e\u0301", french));
        Assert.assertTrue(GboardHideLongPressAccentsPolicy.shouldHideVariant("á", french));
        Assert.assertTrue(GboardHideLongPressAccentsPolicy.shouldHideVariant("ñ", french));

        Set<String> deTr = GboardHideLongPressAccentsPolicy.parseKeptKeys(
                GboardHideLongPressAccentsPolicy.mergePresetIds(List.of("de", "tr")));
        Assert.assertFalse(GboardHideLongPressAccentsPolicy.shouldHideVariant("ß", deTr));
        Assert.assertFalse(GboardHideLongPressAccentsPolicy.shouldHideVariant("ẞ", deTr));
        Assert.assertFalse(GboardHideLongPressAccentsPolicy.shouldHideVariant("ı", deTr));
        Assert.assertFalse(GboardHideLongPressAccentsPolicy.shouldHideVariant("\u0130", deTr));
        Assert.assertFalse(GboardHideLongPressAccentsPolicy.shouldHideVariant("i\u0307", deTr));
        Assert.assertTrue(GboardHideLongPressAccentsPolicy.shouldHideVariant("ñ", deTr));

        Set<String> asymmetricNfc = GboardHideLongPressAccentsPolicy.parseKeptKeys("\u1E96 J\u030C");
        Assert.assertFalse(GboardHideLongPressAccentsPolicy.shouldHideVariant("H\u0331", asymmetricNfc));
        Assert.assertFalse(GboardHideLongPressAccentsPolicy.shouldHideVariant("\u01F0", asymmetricNfc));
    }
}
