package dev.jason.gboardpatches.extension.showallemoji;

import android.content.Context;
import android.os.SystemClock;

import dev.jason.gboardpatches.extension.flagsettings.GboardFlagRuntimeContext;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettings;

/**
 * Entry point for the result of Gboard's "can the font draw this?" check.
 *
 * <p>The setting is read once per process because Gboard also keeps the filtered lists in memory;
 * changing it takes effect after a restart. Any failure keeps the font's answer.
 */
public final class GboardShowAllEmojiRuntime {
    private static final long RETRY_INTERVAL_MS = 1_000L;

    private static volatile Boolean processMode;
    private static volatile boolean provisionalMode;
    private static volatile long nextReadAtMs;

    private GboardShowAllEmojiRuntime() {
    }

    /**
     * Gboard checks one emoji before it opens its stored lists, so the mode has to be settled on
     * every call, including the ones the font already answered with "yes".
     */
    public static boolean onRenderableChecked(String text, boolean fontResult) {
        try {
            boolean showAll = isShowAll();
            return fontResult || (showAll && GboardShowAllEmojiPolicy.isEmojiText(text));
        } catch (Throwable unavailable) {
            return fontResult;
        }
    }

    private static boolean isShowAll() {
        Boolean settled = processMode;
        return settled != null ? settled : readMode();
    }

    private static synchronized boolean readMode() {
        if (processMode != null) {
            return processMode;
        }
        long now = SystemClock.elapsedRealtime();
        if (now < nextReadAtMs) {
            return provisionalMode;
        }
        nextReadAtMs = now + RETRY_INTERVAL_MS;
        Context context = GboardFlagRuntimeContext.resolveContext();
        if (context == null) {
            return false;
        }
        Boolean enabled = GboardPatchesSettings.readRuntimeSetting(
                context, GboardShowAllEmojiSettings::enabled, null);
        if (enabled == null) {
            // Settings are locked until the first unlock; keep the mode the lists were built with.
            provisionalMode = GboardEmojiListCache.isMarkedShowAll(context);
            return provisionalMode;
        }
        GboardEmojiListCache.applyMode(context, enabled);
        processMode = enabled;
        return enabled;
    }

    static synchronized void resetForTest() {
        processMode = null;
        provisionalMode = false;
        nextReadAtMs = 0L;
    }
}
