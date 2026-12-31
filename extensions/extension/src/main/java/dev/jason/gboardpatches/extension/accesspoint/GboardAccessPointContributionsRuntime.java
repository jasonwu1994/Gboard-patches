package dev.jason.gboardpatches.extension.accesspoint;

import android.content.Context;
import android.util.Log;
import dev.jason.gboardpatches.extension.editingaccesspoints.GboardEditingAccessPointsContribution;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.util.Set;

import dev.jason.gboardpatches.extension.customsymbols.GboardSymbolsAccessPoint;
import dev.jason.gboardpatches.extension.manualincognito.GboardManualIncognitoRuntime;
import dev.jason.gboardpatches.extension.secondtoolbar.GboardSecondToolbarToggleAccessPointContribution;
import dev.jason.gboardpatches.extension.settings.GboardPatchesFeatureAvailability;
import dev.jason.gboardpatches.extension.settings.GboardUnlockRestart;
import dev.jason.gboardpatches.extension.toprowswipe.GboardTopRowPanelAccessPointContribution;
import dev.jason.gboardpatches.extension.websearch.GboardFloatingWebSearchAccessPointContribution;

public final class GboardAccessPointContributionsRuntime {
    private static final String TAG = "GboardPatches";
    private static volatile WeakReference<Object> activeControllerRef;

    private GboardAccessPointContributionsRuntime() {
    }

    public static Object activeController() {
        WeakReference<Object> ref = activeControllerRef;
        return ref != null ? ref.get() : null;
    }

    public static Object includeOrderCatalog(Context context, Object original) {
        Object result = original;
        try {
            if (hasFeature(context, GboardPatchesFeatureAvailability.FEATURE_MANUAL_INCOGNITO)) {
                result = GboardManualIncognitoRuntime.includeAccessPointInOrderCatalog(
                        context, result);
            }
        } catch (Throwable failure) {
            logFailure("Manual Incognito catalog contribution failed", failure);
        }
        try {
            if (hasFeature(context,
                    GboardPatchesFeatureAvailability.FEATURE_FLOATING_WEB_SEARCH)) {
                result = GboardFloatingWebSearchAccessPointContribution.INSTANCE
                        .extendOrderCatalog(context, result);
            }
        } catch (Throwable failure) {
            logFailure("Floating Web Search catalog contribution failed", failure);
        }
        try {
            if (hasFeature(context, GboardPatchesFeatureAvailability.FEATURE_EDITING_ACCESS_POINTS)) {
                result = GboardEditingAccessPointsContribution.INSTANCE
                        .extendOrderCatalog(context, result);
            }
        } catch (Throwable failure) {
            logFailure("Editing buttons catalog contribution failed", failure);
        }
        try {
            if (hasFeature(context, GboardPatchesFeatureAvailability.FEATURE_CUSTOM_SYMBOLS)) {
                result = GboardSymbolsAccessPoint.extendOrderCatalog(context, result);
            }
        } catch (Throwable failure) {
            logFailure("Custom Symbols toolbar contribution failed", failure);
        }
        try {
            if (hasFeature(context, GboardPatchesFeatureAvailability.FEATURE_TOP_ROW_SWIPE)) {
                result = GboardTopRowPanelAccessPointContribution.INSTANCE
                        .extendOrderCatalog(context, result);
            }
        } catch (Throwable failure) {
            logFailure("Snippets & Scripts catalog contribution failed", failure);
        }
        try {
            if (hasFeature(context, GboardPatchesFeatureAvailability.FEATURE_SECOND_TOOLBAR)) {
                result = GboardSecondToolbarToggleAccessPointContribution.INSTANCE
                        .extendOrderCatalog(context, result);
            }
        } catch (Throwable failure) {
            logFailure("Second Toolbar catalog contribution failed", failure);
        }
        return result;
    }

    public static void afterControllerCreated(Object controller, Context context) {
        if (controller != null) {
            activeControllerRef = new WeakReference<>(controller);
        }
        // Built before the first unlock: refresh once settings are readable.
        GboardUnlockRestart.armIfLocked(context);
        try {
            synchronizeControllerOrderCatalog(controller, context);
        } catch (Throwable failure) {
            logFailure("Access Point controller catalog synchronization failed", failure);
            return;
        }
        try {
            if (hasFeature(context, GboardPatchesFeatureAvailability.FEATURE_MANUAL_INCOGNITO)) {
                GboardManualIncognitoRuntime.afterAccessPointControllerCreated(
                        controller, context);
            }
        } catch (Throwable failure) {
            logFailure("Manual Incognito controller contribution failed", failure);
        }
        try {
            if (hasFeature(context,
                    GboardPatchesFeatureAvailability.FEATURE_FLOATING_WEB_SEARCH)) {
                GboardFloatingWebSearchAccessPointContribution.INSTANCE.register(
                        controller, context);
            }
        } catch (Throwable failure) {
            logFailure("Floating Web Search controller contribution failed", failure);
        }
        try {
            if (hasFeature(context, GboardPatchesFeatureAvailability.FEATURE_EDITING_ACCESS_POINTS)) {
                GboardEditingAccessPointsContribution.INSTANCE.register(controller, context);
            }
        } catch (Throwable failure) {
            logFailure("Editing buttons controller contribution failed", failure);
        }
        try {
            if (hasFeature(context, GboardPatchesFeatureAvailability.FEATURE_CUSTOM_SYMBOLS)) {
                GboardSymbolsAccessPoint.register(controller, context);
            }
        } catch (Throwable failure) {
            logFailure("Custom Symbols toolbar contribution failed", failure);
        }
        try {
            if (hasFeature(context, GboardPatchesFeatureAvailability.FEATURE_TOP_ROW_SWIPE)) {
                GboardTopRowPanelAccessPointContribution.INSTANCE.register(controller, context);
            }
        } catch (Throwable failure) {
            logFailure("Snippets & Scripts controller contribution failed", failure);
        }
        try {
            if (hasFeature(context, GboardPatchesFeatureAvailability.FEATURE_SECOND_TOOLBAR)) {
                GboardSecondToolbarToggleAccessPointContribution.INSTANCE.register(
                        controller, context);
            }
        } catch (Throwable failure) {
            logFailure("Second Toolbar controller contribution failed", failure);
        }
    }

    static void synchronizeControllerOrderCatalog(Object controller, Context context)
            throws Throwable {
        if (controller == null || context == null) {
            return;
        }
        ClassLoader loader = controller.getClass().getClassLoader();
        Class<?> controllerType = Class.forName("myf", false, loader);
        Class<?> orderType = Class.forName("mxq", false, loader);
        Class<?> catalogType = Class.forName("xaf", false, loader);
        if (!controllerType.isInstance(controller)) {
            throw new IllegalArgumentException("Not the exact AP controller");
        }
        Field orderHelperField = controllerType.getDeclaredField("g");
        if (orderHelperField.getType() != orderType) throw new NoSuchFieldException("mwv.g:mwg");
        orderHelperField.setAccessible(true);
        Object orderHelper = orderHelperField.get(controller);
        if (orderHelper == null) {
            return;
        }
        Field masterCatalogField = orderType.getDeclaredField("b");
        if (masterCatalogField.getType() != catalogType) throw new NoSuchFieldException("mwg.c:wpa");
        masterCatalogField.setAccessible(true);
        Object stockCatalog = masterCatalogField.get(orderHelper);
        if (!(stockCatalog instanceof Set<?>) || !catalogType.isInstance(stockCatalog)) {
            throw new IllegalStateException("AP master catalog must be an immutable Set");
        }
        Object expandedCatalog = includeOrderCatalog(context, stockCatalog);
        if (!(expandedCatalog instanceof Set<?>) || !catalogType.isInstance(expandedCatalog)) {
            throw new IllegalStateException("AP contribution must retain immutable Set");
        }
        if (expandedCatalog != stockCatalog) {
            masterCatalogField.set(orderHelper, expandedCatalog);
        }
    }

    private static boolean hasFeature(Context context, String feature) {
        try {
            return GboardPatchesFeatureAvailability.hasFeature(context, feature);
        } catch (Throwable failure) {
            logFailure("Access Point feature availability failed", failure);
            return false;
        }
    }

    private static void logFailure(String message, Throwable failure) {
        try {
            Log.w(TAG, message, failure);
        } catch (Throwable ignored) {
            // Logging cannot affect Gboard's Access Point construction path.
        }
    }
}
