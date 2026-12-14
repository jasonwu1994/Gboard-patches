package dev.jason.gboardpatches.extension.secondtoolbar;

import android.content.Context;
import android.content.SharedPreferences;
import android.inputmethodservice.InputMethodService;
import android.util.Log;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import dev.jason.gboardpatches.extension.accesspoint.GboardAccessPointContributionsRuntime;
import dev.jason.gboardpatches.extension.secondtoolbar.GboardAccessPointCatalogBinding.DiscoveredAccessPoint;
import dev.jason.gboardpatches.extension.secondtoolbar.GboardSecondToolbarConfig.CatalogEntry;
import dev.jason.gboardpatches.extension.secondtoolbar.GboardSecondToolbarRuntime.ToolbarButton;
import dev.jason.gboardpatches.extension.secondtoolbar.GboardSecondToolbarRuntime.ToolbarHost;
import dev.jason.gboardpatches.extension.secondtoolbar.GboardSecondToolbarRuntime.ToolbarState;
import dev.jason.gboardpatches.extension.settings.GboardPatchesFeatureAvailability;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettings;

/**
 * In-process lifecycle and Access Point catalog/dispatch bridge for the persistent Second Toolbar Row.
 */
public final class GboardSecondToolbarLifecycleRuntime {
    private static final String TAG = "GboardPatches";
    private static volatile GboardAccessPointCatalogBinding catalogBinding;
    private static volatile ClassLoader catalogBindingLoader;
    private static volatile String lastSyncedCatalogFingerprint = "";
    private static volatile String lastSyncedCatalogJson = "";

    private static final ToolbarHost TOOLBAR_HOST = new ToolbarHost() {
        @Override
        public ToolbarState loadState(Context context) {
            try {
                if (context == null || !GboardPatchesFeatureAvailability.hasFeature(
                        context, GboardPatchesFeatureAvailability.FEATURE_SECOND_TOOLBAR)) {
                    return new ToolbarState(false, true, false, List.of());
                }
                SharedPreferences preferences = GboardPatchesSettings.preferencesOrNull(context);
                if (preferences == null) {
                    // Locked (Direct Boot) or unavailable settings keep stock behaviour.
                    return new ToolbarState(false, true, false, List.of());
                }
                GboardSecondToolbarSettings.Snapshot snapshot =
                        GboardSecondToolbarSettings.readRuntime(preferences, null);
                if (!snapshot.enabled || snapshot.selectedTokens.isEmpty()) {
                    return new ToolbarState(
                            false,
                            snapshot.positionAbove,
                            snapshot.alignment,
                            snapshot.visibleCount,
                            snapshot.iconScalePercent,
                            snapshot.rowHeightPercent,
                            false,
                            0,
                            List.of());
                }
                Object controller = GboardAccessPointContributionsRuntime.activeController();
                GboardAccessPointCatalogBinding binding = resolveCatalogBinding(controller);
                if (controller == null || binding == null) {
                    return new ToolbarState(
                            true,
                            snapshot.positionAbove,
                            snapshot.alignment,
                            snapshot.visibleCount,
                            snapshot.iconScalePercent,
                            snapshot.rowHeightPercent,
                            false,
                            snapshot.selectedTokens.size(),
                            List.of(),
                            snapshot.autoCloseAfterTap,
                            snapshot.toolbarToggleEnabled);
                }
                List<ToolbarButton> buttons = new ArrayList<>(snapshot.selectedTokens.size());
                boolean foundToolbarButton = false;
                for (String token : snapshot.selectedTokens) {
                    if (GboardSecondToolbarConfig.PIN_TOKEN.equals(token)) {
                        buttons.add(GboardSecondToolbarRuntime.createPinButton(context));
                        continue;
                    }
                    DiscoveredAccessPoint ap = binding.findAccessPoint(controller, context, token);
                    if (ap != null) {
                        buttons.add(new ToolbarButton(ap.token, ap.label, ap.drawable, ap.disabled));
                        foundToolbarButton = true;
                    }
                }
                boolean catalogReady = foundToolbarButton || binding.hasCatalogEntries(controller);
                return new ToolbarState(
                        true,
                        snapshot.positionAbove,
                        snapshot.alignment,
                        snapshot.visibleCount,
                        snapshot.iconScalePercent,
                        snapshot.rowHeightPercent,
                        catalogReady,
                        snapshot.selectedTokens.size(),
                        buttons,
                        snapshot.autoCloseAfterTap,
                        snapshot.toolbarToggleEnabled);
            } catch (Throwable failure) {
                logWarningSafely("Failed to load Second Toolbar state", failure);
                return new ToolbarState(false, true, false, List.of());
            }
        }

        @Override
        public boolean triggerButton(InputMethodService service, String token) {
            try {
                Object controller = GboardAccessPointContributionsRuntime.activeController();
                GboardAccessPointCatalogBinding binding = resolveCatalogBinding(controller);
                if (controller == null || binding == null || service == null) {
                    return false;
                }
                return binding.triggerAccessPoint(controller, service, token);
            } catch (Throwable failure) {
                logWarningSafely("Failed to trigger Second Toolbar button: " + token, failure);
                return false;
            }
        }

        @Override
        public void setEnabled(Context context, boolean enabled) {
            try {
                if (context == null) {
                    return;
                }
                GboardSecondToolbarSettings.applyEnabledFromKeyboard(context, enabled);
            } catch (Throwable failure) {
                logWarningSafely("Failed to persist Second Toolbar toggle", failure);
            }
        }

        @Override
        public void setAutoCloseAfterTap(Context context, boolean autoClose) {
            try {
                if (context == null) {
                    return;
                }
                GboardSecondToolbarSettings.applyAutoCloseFromKeyboard(context, autoClose);
            } catch (Throwable failure) {
                logWarningSafely("Failed to persist Second Toolbar pin", failure);
            }
        }

        @Override
        public void maybeSyncCatalog(Context context) {
            try {
                if (context == null || !GboardPatchesFeatureAvailability.hasFeature(
                        context, GboardPatchesFeatureAvailability.FEATURE_SECOND_TOOLBAR)) {
                    return;
                }
                Object controller = GboardAccessPointContributionsRuntime.activeController();
                GboardAccessPointCatalogBinding binding = resolveCatalogBinding(controller);
                if (controller == null || binding == null) {
                    return;
                }
                String fingerprint = binding.catalogTokenFingerprint(controller);
                if (fingerprint.isEmpty() || fingerprint.equals(lastSyncedCatalogFingerprint)) {
                    return;
                }
                List<DiscoveredAccessPoint> discovered = binding.snapshotCatalog(controller, context);
                if (discovered.isEmpty()) {
                    return;
                }
                discovered.sort(Comparator.comparing(item -> item.label, String.CASE_INSENSITIVE_ORDER));
                List<CatalogEntry> entries = new ArrayList<>(discovered.size());
                for (DiscoveredAccessPoint item : discovered) {
                    if (GboardSecondToolbarConfig.TOOLBAR_TOGGLE_TOKEN.equals(item.token)) {
                        continue;
                    }
                    entries.add(new CatalogEntry(
                            item.token,
                            item.label,
                            item.iconResId,
                            item.iconResName,
                            item.labelResId));
                }
                String serialized = GboardSecondToolbarConfig.serializeCatalogJson(entries);
                if (serialized.equals(lastSyncedCatalogJson)) {
                    lastSyncedCatalogFingerprint = fingerprint;
                    return;
                }
                if (GboardSecondToolbarSettings.writeDiscoveredCatalogJson(context, serialized)) {
                    lastSyncedCatalogJson = serialized;
                    lastSyncedCatalogFingerprint = fingerprint;
                }
            } catch (Throwable failure) {
                logWarningSafely("Failed to sync Second Toolbar catalog", failure);
            }
        }
    };

    private GboardSecondToolbarLifecycleRuntime() {
    }

    public static void ensureToolbarHostInstalled() {
        try {
            GboardSecondToolbarRuntime.setToolbarHost(TOOLBAR_HOST);
        } catch (Throwable failure) {
            logWarningSafely("Failed to install Second Toolbar host", failure);
        }
    }

    public static boolean isToolbarToggleEnabled(Context context) {
        try {
            if (context == null || !GboardPatchesFeatureAvailability.hasFeature(
                    context, GboardPatchesFeatureAvailability.FEATURE_SECOND_TOOLBAR)) {
                return false;
            }
            SharedPreferences preferences = GboardPatchesSettings.preferencesOrNull(context);
            return preferences != null
                    && GboardSecondToolbarSettings.readToolbarToggleEnabled(preferences);
        } catch (Throwable failure) {
            logWarningSafely("Failed to read Second Toolbar toggle preference", failure);
            return false;
        }
    }

    public static void start(Object service) {
        try {
            ensureToolbarHostInstalled();
            GboardSecondToolbarRuntime.onInputViewStarted(service);
        } catch (Throwable failure) {
            logWarningSafely("Second Toolbar start hook failed", failure);
        }
    }

    public static void end() {
        try {
            GboardSecondToolbarRuntime.onSessionEnded();
        } catch (Throwable failure) {
            logWarningSafely("Second Toolbar end hook failed", failure);
        }
    }

    private static synchronized GboardAccessPointCatalogBinding resolveCatalogBinding(
            Object controller) {
        if (controller == null) {
            return catalogBinding;
        }
        ClassLoader loader = controller.getClass().getClassLoader();
        if (loader == null) {
            return null;
        }
        if (catalogBinding != null && catalogBindingLoader == loader) {
            return catalogBinding;
        }
        try {
            catalogBinding = GboardAccessPointCatalogBinding.resolve(loader);
            catalogBindingLoader = loader;
            return catalogBinding;
        } catch (Throwable failure) {
            logWarningSafely("Failed to resolve Access Point catalog binding", failure);
            return null;
        }
    }

    private static void logWarningSafely(String message, Throwable failure) {
        try {
            Log.w(TAG, message, failure);
        } catch (Throwable ignored) {
        }
    }
}
