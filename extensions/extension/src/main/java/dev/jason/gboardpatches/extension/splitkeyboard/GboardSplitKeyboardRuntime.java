package dev.jason.gboardpatches.extension.splitkeyboard;

import android.content.SharedPreferences;

import java.lang.reflect.Method;
import java.util.Collection;
import java.util.List;

import dev.jason.gboardpatches.extension.flagsettings.GboardFlagRuntimeContext;

public final class GboardSplitKeyboardRuntime {
    private static final String IMMUTABLE_LIST_CLASS = "wyx";
    private static final String IMMUTABLE_LIST_COPY_METHOD = "n";
    private static final String SPLIT_ELIGIBILITY_METHOD = "ax";
    private static final String CURRENT_MODE_METHOD = "H";
    private static final String SWITCH_MODE_METHOD = "ai";
    private static final String RESTORE_ACTION_METHOD = "Q";
    /**
     * Set while Auto split asks the native eligibility check. The manual Split admission
     * (device gate and minimum width) stays relaxed elsewhere; Auto split follows Gboard's own
     * rule so a phone splits automatically only where the native width fits, such as landscape.
     */
    private static final ThreadLocal<Boolean> NATIVE_AUTO_SPLIT_DECISION = new ThreadLocal<>();

    private GboardSplitKeyboardRuntime() {
    }

    public static boolean applyDeviceEligibility(boolean stockEligible) {
        if (stockEligible) {
            return true;
        }
        if (isNativeAutoSplitDecision()) {
            return false;
        }
        try {
            SharedPreferences preferences = GboardFlagRuntimeContext.preferencesOrNull();
            return preferences != null && GboardSplitKeyboardPolicy.resolveDeviceEligibility(
                    stockEligible, GboardSplitKeyboardSettings.readEnabled(preferences));
        } catch (Throwable unavailable) {
            return stockEligible;
        }
    }

    public static boolean applyWidthEligibility(boolean stockEligible,
            boolean stockDeviceEligible, boolean admittedDeviceEligible, int availableWidth) {
        if (isNativeAutoSplitDecision()) {
            return stockEligible;
        }
        return GboardSplitKeyboardPolicy.resolveWidthEligibility(
                stockEligible, stockDeviceEligible, admittedDeviceEligible, availableWidth);
    }

    public static int applyAccessPointState(String accessPointName, int stockState) {
        try {
            SharedPreferences preferences = GboardFlagRuntimeContext.preferencesOrNull();
            return preferences == null
                    ? stockState
                    : GboardSplitKeyboardPolicy.forceAccessPointState(
                            accessPointName,
                            stockState,
                            GboardSplitKeyboardSettings.readEnabled(preferences));
        } catch (Throwable ignored) {
            return stockState;
        }
    }

    public static Object includeAccessPointInOrder(Object stockOrder) {
        try {
            if (!(stockOrder instanceof List<?>)) {
                return stockOrder;
            }
            SharedPreferences preferences = GboardFlagRuntimeContext.preferencesOrNull();
            if (preferences == null || !GboardSplitKeyboardSettings.readEnabled(preferences)) {
                return stockOrder;
            }
            List<String> enforcedOrder = GboardSplitKeyboardPolicy.appendSplitAccessPoint(
                    (List<?>) stockOrder, true);
            if (enforcedOrder.equals(stockOrder)) {
                return stockOrder;
            }
            ClassLoader classLoader = stockOrder.getClass().getClassLoader();
            Class<?> immutableListClass = Class.forName(
                    IMMUTABLE_LIST_CLASS, false, classLoader);
            Method copyMethod = immutableListClass.getDeclaredMethod(
                    IMMUTABLE_LIST_COPY_METHOD, Collection.class);
            copyMethod.setAccessible(true);
            return copyMethod.invoke(null, enforcedOrder);
        } catch (Throwable ignored) {
            return stockOrder;
        }
    }

    public static void afterModeEnvironmentChanged(Object controller) {
        try {
            if (controller == null) {
                return;
            }
            SharedPreferences preferences = GboardFlagRuntimeContext.preferencesOrNull();
            if (preferences == null) {
                return;
            }
            boolean splitKeyboardEnabled = GboardSplitKeyboardSettings.readEnabled(preferences);
            boolean autoSplitEnabled =
                    GboardSplitKeyboardSettings.readAutoSplitEnabled(preferences);
            boolean stockEligible = nativeAutoSplitEligibility(controller);
            int currentMode = (Integer) invoke(controller, CURRENT_MODE_METHOD);
            if (GboardSplitKeyboardPolicy.shouldSwitchToSplit(
                    splitKeyboardEnabled,
                    autoSplitEnabled,
                    stockEligible,
                    currentMode)) {
                invoke(controller, SWITCH_MODE_METHOD,
                        new Class<?>[] { int.class, boolean.class, boolean.class },
                        GboardSplitKeyboardPolicy.SPLIT_KEYBOARD_MODE,
                        false,
                        false);
            }
        } catch (Throwable ignored) {
            // Preserve stock lifecycle behavior when the target contract is unavailable.
        }
    }

    public static boolean interceptSplitAction(Object controller) {
        try {
            if (controller == null) {
                return false;
            }
            SharedPreferences preferences = GboardFlagRuntimeContext.preferencesOrNull();
            if (preferences == null) {
                return false;
            }
            boolean splitKeyboardEnabled = GboardSplitKeyboardSettings.readEnabled(preferences);
            int currentMode = (Integer) invoke(controller, CURRENT_MODE_METHOD);
            if (!GboardSplitKeyboardPolicy.shouldRedirectSplitActionToRestore(
                    splitKeyboardEnabled, currentMode)) {
                return false;
            }
            invoke(controller, RESTORE_ACTION_METHOD);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    static boolean nativeAutoSplitEligibility(Object controller)
            throws ReflectiveOperationException {
        NATIVE_AUTO_SPLIT_DECISION.set(Boolean.TRUE);
        try {
            return (Boolean) invoke(controller, SPLIT_ELIGIBILITY_METHOD);
        } finally {
            NATIVE_AUTO_SPLIT_DECISION.remove();
        }
    }

    private static boolean isNativeAutoSplitDecision() {
        return Boolean.TRUE.equals(NATIVE_AUTO_SPLIT_DECISION.get());
    }

    private static Object invoke(Object receiver, String methodName, Object... arguments)
            throws ReflectiveOperationException {
        return invoke(receiver, methodName, new Class<?>[0], arguments);
    }

    private static Object invoke(Object receiver, String methodName,
            Class<?>[] parameterTypes, Object... arguments) throws ReflectiveOperationException {
        Method method = receiver.getClass().getDeclaredMethod(methodName, parameterTypes);
        method.setAccessible(true);
        return method.invoke(receiver, arguments);
    }
}
