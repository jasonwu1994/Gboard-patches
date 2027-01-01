package dev.jason.gboardpatches.extension.calculator;

import java.util.Locale;

import org.junit.Assert;
import org.junit.Test;

public final class GboardCalculatorSafetyTest {
    @Test
    public void dismissLabelUsesTheKeyboardLocaleAndFallsBackToEnglish() {
        Locale original = Locale.getDefault();
        try {
            for (String[] pair : new String[][] {
                    {"zh-TW", "關閉計算結果"}, {"zh-Hans", "关闭计算结果"},
                    {"ja-JP", "計算結果を閉じる"}, {"pt-BR", "Fechar resultado do cálculo"},
                    {"fr-FR", "Fermer le résultat du calcul"}, {"xx", "Dismiss calculation result"}}) {
                Locale.setDefault(Locale.forLanguageTag(pair[0]));
                Assert.assertEquals(pair[0], pair[1], GboardCalculatorText.dismiss());
            }
        } finally {
            Locale.setDefault(original);
        }
    }

    @Test
    public void booleanValueUsesFallbackWhenSnapshotReadFails() {
        Assert.assertTrue(GboardCalculatorSafety.booleanValue(() -> true, false));
        Assert.assertFalse(GboardCalculatorSafety.booleanValue(() -> {
            throw new IllegalStateException("preference read failed");
        }, false));
    }

    @Test
    public void runContainsCallbackFailures() {
        GboardCalculatorSafety.run(() -> {
            throw new IllegalStateException("callback failed");
        });
    }
}
