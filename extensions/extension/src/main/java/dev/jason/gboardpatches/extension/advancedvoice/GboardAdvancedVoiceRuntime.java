package dev.jason.gboardpatches.extension.advancedvoice;

import android.content.Context;
import android.util.Log;

import java.lang.reflect.Field;
import java.util.Locale;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import dev.jason.gboardpatches.extension.rambler.GboardRamblerOfficialSelectionRuntime;
import dev.jason.gboardpatches.extension.rambler.GboardRamblerStockPolicy;

public final class GboardAdvancedVoiceRuntime {
    private static final String TAG = "GboardPatches";
    private static final String LOG_PREFIX = "[gboard-advanced-voice] ";

    private static final AtomicInteger INFO_LOG_COUNT = new AtomicInteger();
    private static final AtomicInteger ERROR_LOG_COUNT = new AtomicInteger();
    private static final ConcurrentHashMap<Class<?>, Field> FLAG_NAME_FIELDS =
            new ConcurrentHashMap<Class<?>, Field>();

    private GboardAdvancedVoiceRuntime() {
    }

    public static void seedApplicationContext(Context context) {
        try {
            GboardAdvancedVoiceRuntimeSettings.seedApplicationContext(context);
        } catch (Throwable failure) {
            logError("constructor context seed failed", failure);
        }
    }

    public static Object afterFlagValue(Object receiver, Object stockResult) {
        try {
            if (!GboardAdvancedVoiceRuntimeSettings.isEnabled()) {
                return stockResult;
            }
            String flagName = readFlagName(receiver);
            boolean ramblerSelected = GboardAdvancedVoiceStockPolicy.isTargetFlagName(flagName)
                    && GboardRamblerOfficialSelectionRuntime.isRamblerSelectedForProcess();
            Object result = GboardAdvancedVoiceStockPolicy.maybeForceStockFlag(
                    flagName, stockResult, ramblerSelected);
            result = GboardRamblerStockPolicy.maybeForceStockRouteValue(flagName, result);
            if (Boolean.FALSE.equals(stockResult) && Boolean.TRUE.equals(result)) {
                logInfo("forced " + flagName + " via the flag getter");
            }
            return result;
        } catch (Throwable failure) {
            logError("flag override failed", failure);
            return stockResult;
        }
    }

    public static Object includeExactZhTwSupportedLocale(Object stockLocales) {
        try {
            if (!GboardAdvancedVoiceRuntimeSettings
                    .isZhTwPunctuationInterventionEnabled()
                    || !(stockLocales instanceof Set<?>)) {
                return stockLocales;
            }
            Locale zhTw = Locale.forLanguageTag("zh-TW");
            Set<?> stock = (Set<?>) stockLocales;
            if (stock.contains(zhTw)) {
                return stockLocales;
            }
            LinkedHashSet<Object> expanded = new LinkedHashSet<Object>(stock);
            expanded.add(zhTw);
            return expanded;
        } catch (Throwable failure) {
            logError("zh-TW locale expansion failed", failure);
            return stockLocales;
        }
    }

    static String readFlagName(Object receiver) throws ReflectiveOperationException {
        if (receiver == null) {
            return null;
        }
        Field nameField = resolveFlagNameField(receiver.getClass());
        return nameField == null ? null : (String) nameField.get(receiver);
    }

    private static Field resolveFlagNameField(Class<?> receiverClass)
            throws NoSuchFieldException {
        Field cached = FLAG_NAME_FIELDS.get(receiverClass);
        if (cached != null) {
            return cached;
        }
        Field resolved = receiverClass.getDeclaredField("a");
        if (resolved.getType() != String.class) {
            return null;
        }
        resolved.setAccessible(true);
        Field existing = FLAG_NAME_FIELDS.putIfAbsent(receiverClass, resolved);
        return existing != null ? existing : resolved;
    }

    private static void logInfo(String message) {
        try {
            if (INFO_LOG_COUNT.getAndIncrement() >= 30) {
                return;
            }
            Log.i(TAG, LOG_PREFIX + message);
        } catch (Throwable ignored) {
            // Logging must not affect Gboard.
        }
    }

    private static void logError(String message, Throwable throwable) {
        try {
            if (ERROR_LOG_COUNT.getAndIncrement() >= 8) {
                return;
            }
            Log.w(TAG, LOG_PREFIX + message, throwable);
        } catch (Throwable ignored) {
            // Logging must not affect Gboard.
        }
    }

    private static final AtomicBoolean MDD_REQUESTED = new AtomicBoolean();

    public static boolean shouldCheckNative(boolean stock) {
        return !stock && GboardAdvancedVoiceRuntimeSettings.isEnabled();
    }

    public static boolean claimMddRequest() {
        return GboardAdvancedVoiceRuntimeSettings.isZhTwPunctuationInterventionEnabled()
                && MDD_REQUESTED.compareAndSet(false, true);
    }

    public static void resetMddRequest() { MDD_REQUESTED.set(false); }

    public static boolean formatterGate(Locale locale, boolean configDisabled, boolean stockDisabled) {
        if (!GboardAdvancedVoiceRuntimeSettings.isZhTwPunctuationInterventionEnabled()) return stockDisabled;
        return Boolean.TRUE.equals(GboardAdvancedVoicePolicy.maybeEnableExactZhTwFormatter(
                locale, configDisabled, Boolean.valueOf(stockDisabled)));
    }
}
