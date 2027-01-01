package dev.jason.gboardpatches.extension.customsymbols;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

import dev.jason.gboardpatches.extension.R;
import dev.jason.gboardpatches.extension.keyboard.GboardKeyboardLayoutSettingsGroupFeature;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettings;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsActivity;
import dev.jason.gboardpatches.extension.settings.GboardSettingsText;
import dev.jason.gboardpatches.extension.toprowswipe.GboardTopRowPanelAccessPointContribution;

/** In-process toolbar adapter. The shared controller checks the feature marker. */
public final class GboardSymbolsAccessPoint {
    private static final String TOKEN = "custom_symbols";
    private static final Executor WRITES = Executors.newSingleThreadExecutor();

    private GboardSymbolsAccessPoint() {}

    private static boolean enabled(Context context) {
        return GboardPatchesSettings.readRuntimeSetting(context,
                prefs -> GboardCustomSymbolsConfig.read(prefs).enabled(), false);
    }

    public static Object extendOrderCatalog(Context context, Object original) {
        try {
            return enabled(context)
                    ? GboardTopRowPanelAccessPointContribution.appendPanel(context, original, TOKEN)
                    : original;
        } catch (Throwable unavailable) {
            return original;
        }
    }

    public static void register(Object controller, Context context) {
        try {
            if (controller == null || !enabled(context)) return;
            String label = GboardSettingsText.packagedOrDefault(context,
                    R.string.gboard_patches_symbol_tab_custom_symbols, "Custom Symbols");
            Context app = context.getApplicationContext();
            GboardTopRowPanelAccessPointContribution.registerPanel(controller, TOKEN,
                    GboardCustomSymbolsPanel.icon(context), label, () -> toggle(app));
        } catch (Throwable unavailable) {
            // A missing descriptor must leave other toolbar actions available.
        }
    }

    static boolean toggle(Context context) {
        try {
            SharedPreferences prefs = GboardPatchesSettings.preferencesOrNull(context);
            if (prefs == null) return false;
            var config = GboardCustomSymbolsConfig.read(prefs);
            if (!config.enabled()) return false;
            var storage = new GboardCustomSymbolsStorage(context.getSharedPreferences(
                    GboardCustomSymbolsStorage.FILE, Context.MODE_PRIVATE), () -> {});
            return GboardCustomSymbolsPanel.toggle(config, storage, () -> openSettings(context),
                    (key, items, from, to, rejected) -> move(WRITES, prefs, key, items, from, to, rejected));
        } catch (Throwable unavailable) {
            return false;
        }
    }

    static void move(Executor executor, SharedPreferences prefs, String key, List<String> items,
            int from, int to, Runnable rejected) {
        try {
            executor.execute(() -> {
                if (!GboardCustomSymbolsConfig.persistMove(prefs, key, items, from, to)) {
                    reject(rejected);
                }
            });
        } catch (Throwable unavailable) {
            reject(rejected);
        }
    }

    private static void reject(Runnable rejected) {
        try { rejected.run(); } catch (Throwable detached) { }
    }

    private static void openSettings(Context context) {
        Intent intent = new Intent(context, GboardPatchesSettingsActivity.class);
        intent.putStringArrayListExtra(GboardPatchesSettingsActivity.EXTRA_NAVIGATION_PATH,
                new ArrayList<>(List.of(GboardKeyboardLayoutSettingsGroupFeature.class.getName(),
                        GboardCustomSymbolsSettingsFeature.class.getName())));
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP
                | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        context.startActivity(intent);
    }
}
