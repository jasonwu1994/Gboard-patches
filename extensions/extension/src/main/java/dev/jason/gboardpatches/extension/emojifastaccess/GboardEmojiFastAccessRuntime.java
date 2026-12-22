package dev.jason.gboardpatches.extension.emojifastaccess;

import android.content.Context;
import dev.jason.gboardpatches.extension.flagsettings.GboardFlagRuntimeContext;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettings;

/** Selected-only flag callback. Every failure preserves the incoming composed result. */
@SuppressWarnings("unused")
public final class GboardEmojiFastAccessRuntime {
    private GboardEmojiFastAccessRuntime() {}

    public static Object applyFlagValue(String name, Object original) {
        if (!GboardEmojiFastAccessPolicy.isTarget(name, original)) return original;
        try {
            return applyFlagValue(name, original, GboardFlagRuntimeContext.resolveContext());
        } catch (Throwable unavailable) {
            return original;
        }
    }

    static Object applyFlagValue(String name, Object original, Context context) {
        if (!GboardEmojiFastAccessPolicy.isTarget(name, original)) return original;
        try {
            Boolean enabled = GboardPatchesSettings.readRuntimeSetting(context,
                    GboardEmojiFastAccessSettings::readEnabled, (Boolean) null);
            return GboardEmojiFastAccessPolicy.maybeOverride(name, original, enabled);
        } catch (Throwable unavailable) {
            return original;
        }
    }
}
