package dev.jason.gboardpatches.extension.advancedvoice;

import org.junit.Assert;
import org.junit.Test;

import java.lang.reflect.Method;

public final class GboardAdvancedVoiceRuntimeReflectionTest {
    private static final String HOOKS_CLASS =
            "dev.jason.gboardpatches.extension.advancedvoice."
                    + "GboardAdvancedVoiceRuntime";

    @Test
    public void readsFlagNamesPerReceiverClassWithoutCacheContamination()
            throws Exception {
        Method readFlagName = hookMethod("readFlagName", Object.class);

        ReceiverA receiverA = new ReceiverA("enable_nga");
        ReceiverB receiverB = new ReceiverB(
                "enable_advanced_features_in_consolidated_sd_stack");

        Assert.assertEquals("enable_nga", readFlagName.invoke(null, receiverA));
        Assert.assertEquals("enable_advanced_features_in_consolidated_sd_stack",
                readFlagName.invoke(null, receiverB));
        Assert.assertEquals("enable_nga", readFlagName.invoke(null, receiverA));
        Assert.assertNull(readFlagName.invoke(null, new WrongTypeReceiver(7)));
        Assert.assertNull(readFlagName.invoke(null, new Object[]{null}));
    }

    @Test
    public void includeExactZhTwSupportedLocaleFallsBackToStockWhenSetThrows()
            throws Exception {
        java.lang.reflect.Field enabledField = GboardAdvancedVoiceRuntimeSettings.class
                .getDeclaredField("enabledOverrideForTest");
        java.lang.reflect.Field punctuationField = GboardAdvancedVoiceRuntimeSettings.class
                .getDeclaredField("zhTwPunctuationEnabledOverrideForTest");
        enabledField.setAccessible(true);
        punctuationField.setAccessible(true);
        Object previousEnabled = enabledField.get(null);
        Object previousPunctuation = punctuationField.get(null);
        try {
            enabledField.set(null, Boolean.TRUE);
            punctuationField.set(null, Boolean.TRUE);
            java.util.Set<Object> brokenSet = new java.util.AbstractSet<Object>() {
                @Override
                public boolean contains(Object o) {
                    throw new IllegalStateException("broken locale set");
                }

                @Override
                public java.util.Iterator<Object> iterator() {
                    throw new IllegalStateException("broken locale iterator");
                }

                @Override
                public int size() {
                    return 0;
                }
            };
            Object result = GboardAdvancedVoiceRuntime.includeExactZhTwSupportedLocale(brokenSet);
            Assert.assertSame(brokenSet, result);
        } finally {
            enabledField.set(null, previousEnabled);
            punctuationField.set(null, previousPunctuation);
        }
    }

    private static Method hookMethod(String name, Class<?>... parameterTypes)
            throws Exception {
        Class<?> hooks;
        try {
            hooks = Class.forName(HOOKS_CLASS);
        } catch (ClassNotFoundException missing) {
            Assert.fail("missing Advanced Voice runtime class");
            return null;
        }
        Method method = hooks.getDeclaredMethod(name, parameterTypes);
        method.setAccessible(true);
        return method;
    }

    private static final class ReceiverA {
        private final String a;

        private ReceiverA(String flagName) {
            a = flagName;
        }
    }

    private static final class ReceiverB {
        private final String a;

        private ReceiverB(String flagName) {
            a = flagName;
        }
    }

    private static final class WrongTypeReceiver {
        private final int a;

        private WrongTypeReceiver(int value) {
            a = value;
        }
    }
}
