package dev.jason.gboardpatches.extension.hidelongpressaccents;

import android.content.Context;
import android.os.SystemClock;
import android.view.View;

import java.lang.ref.WeakReference;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import dev.jason.gboardpatches.extension.settings.GboardPatchesSettings;

/**
 * Shared runtime entry point for hiding accented Latin variants in letter long-press popups.
 *
 * <p>Runs before long-press editing shortcuts on {@code SoftKeyView} bind so filtered keys
 * seamlessly preserve long-press symbols, editing shortcuts, user-specified kept accents, and
 * non-Latin keyboards. Every host-facing call is fail-closed: any unexpected reflection or
 * storage error leaves the stock metadata untouched.
 */
public final class GboardHideLongPressAccentsRuntime {
    private static final long CACHE_WINDOW_MS = 1_000L;

    private static final Map<Object, Object> PATCHED_BY_ORIGINAL =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<Object, WeakReference<Object>> ORIGINAL_BY_PATCHED =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<Object, Boolean> UNCHANGED_MARKERS =
            Collections.synchronizedMap(new WeakHashMap<>());

    private static volatile GboardHideLongPressAccentsBinding binding;
    private static volatile Throwable failure;
    private static volatile Boolean enabledOverrideForTest;
    private static volatile String keptCharsOverrideForTest;
    private static volatile CachedSetting cachedSetting;
    private static volatile String activeKeptChars = "";

    private static final class CachedSetting {
        final long checkedAtMs;
        final boolean enabled;
        final String keptChars;
        final Set<String> keptKeys;

        CachedSetting(long checkedAtMs, boolean enabled, String keptChars, Set<String> keptKeys) {
            this.checkedAtMs = checkedAtMs;
            this.enabled = enabled;
            this.keptChars = keptChars;
            this.keptKeys = keptKeys;
        }
    }

    private GboardHideLongPressAccentsRuntime() {
    }

    /**
     * SoftKey bind entry point: returns filtered metadata when enabled, or the stock metadata
     * when disabled, unaffected, or on any error.
     */
    public static Object maybePatchMetadata(Object softKeyView, Object metadata) {
        if (metadata == null || failure != null) {
            return metadata;
        }
        try {
            Context context = softKeyView instanceof View view ? view.getContext() : null;
            CachedSetting setting = readSetting(context);
            Object source = restoreOriginalIfNeeded(metadata);
            if (!setting.enabled) {
                return source;
            }
            if (!setting.keptChars.equals(activeKeptChars)) {
                invalidateCacheForKeptChars(setting.keptChars);
            }
            if (Boolean.TRUE.equals(UNCHANGED_MARKERS.get(source))) {
                return source;
            }
            Object cached = PATCHED_BY_ORIGINAL.get(source);
            if (cached != null) {
                return cached;
            }
            synchronized (PATCHED_BY_ORIGINAL) {
                if (!setting.keptChars.equals(activeKeptChars)) {
                    PATCHED_BY_ORIGINAL.clear();
                    UNCHANGED_MARKERS.clear();
                    activeKeptChars = setting.keptChars;
                }
                cached = PATCHED_BY_ORIGINAL.get(source);
                if (cached != null) {
                    return cached;
                }
                if (Boolean.TRUE.equals(UNCHANGED_MARKERS.get(source))) {
                    return source;
                }
                Object patched = bindingFor(source.getClass())
                        .filterAccents(source, setting.keptKeys);
                if (patched == null || patched == source) {
                    UNCHANGED_MARKERS.put(source, Boolean.TRUE);
                    return source;
                }
                PATCHED_BY_ORIGINAL.put(source, patched);
                ORIGINAL_BY_PATCHED.put(patched, new WeakReference<>(source));
                return patched;
            }
        } catch (Throwable error) {
            failure = error;
            return metadata;
        }
    }

    public static boolean isEnabled(Context context) {
        return readSetting(context).enabled;
    }

    public static Throwable failure() {
        return failure;
    }

    static void setEnabledOverrideForTest(Boolean enabled) {
        enabledOverrideForTest = enabled;
    }

    static void setKeptCharsOverrideForTest(String keptChars) {
        keptCharsOverrideForTest = keptChars;
    }

    static void resetForTest() {
        enabledOverrideForTest = null;
        keptCharsOverrideForTest = null;
        failure = null;
        binding = null;
        cachedSetting = null;
        activeKeptChars = "";
        PATCHED_BY_ORIGINAL.clear();
        ORIGINAL_BY_PATCHED.clear();
        UNCHANGED_MARKERS.clear();
    }

    private static CachedSetting readSetting(Context context) {
        Boolean enabledOverride = enabledOverrideForTest;
        String keptOverride = keptCharsOverrideForTest;
        if (enabledOverride != null || keptOverride != null) {
            boolean enabled = enabledOverride != null && enabledOverride.booleanValue();
            String normalizedKept = GboardHideLongPressAccentsPolicy.normalizeKeptChars(
                    keptOverride);
            return new CachedSetting(0L, enabled, normalizedKept,
                    GboardHideLongPressAccentsPolicy.parseKeptKeys(normalizedKept));
        }
        if (context == null) {
            return new CachedSetting(0L, false, "", Collections.emptySet());
        }
        long now = SystemClock.elapsedRealtime();
        CachedSetting current = cachedSetting;
        if (current != null && now - current.checkedAtMs < CACHE_WINDOW_MS) {
            return current;
        }
        GboardHideLongPressAccentsSettings.Snapshot snapshot =
                GboardHideLongPressAccentsSettings.Snapshot.DISABLED;
        try {
            GboardHideLongPressAccentsSettings.Snapshot read = GboardPatchesSettings
                    .readRuntimeSetting(
                            context,
                            GboardHideLongPressAccentsSettings::snapshot,
                            GboardHideLongPressAccentsSettings.Snapshot.DISABLED);
            if (read != null) {
                snapshot = read;
            }
        } catch (Throwable unavailable) {
            snapshot = GboardHideLongPressAccentsSettings.Snapshot.DISABLED;
        }
        Set<String> keptKeys = current != null && current.keptChars.equals(snapshot.keptChars)
                ? current.keptKeys
                : GboardHideLongPressAccentsPolicy.parseKeptKeys(snapshot.keptChars);
        CachedSetting updated = new CachedSetting(now, snapshot.enabled, snapshot.keptChars,
                keptKeys);
        cachedSetting = updated;
        return updated;
    }

    private static void invalidateCacheForKeptChars(String nextKeptChars) {
        synchronized (PATCHED_BY_ORIGINAL) {
            if (!nextKeptChars.equals(activeKeptChars)) {
                PATCHED_BY_ORIGINAL.clear();
                UNCHANGED_MARKERS.clear();
                activeKeptChars = nextKeptChars;
            }
        }
    }

    private static Object restoreOriginalIfNeeded(Object metadata) {
        WeakReference<Object> reference = ORIGINAL_BY_PATCHED.get(metadata);
        Object original = reference == null ? null : reference.get();
        return original != null ? original : metadata;
    }

    private static GboardHideLongPressAccentsBinding bindingFor(Class<?> softKeyDefClass)
            throws ReflectiveOperationException {
        GboardHideLongPressAccentsBinding current = binding;
        if (current != null && current.softKeyDefClass() == softKeyDefClass) {
            return current;
        }
        current = GboardHideLongPressAccentsBinding.resolve(softKeyDefClass);
        binding = current;
        return current;
    }
}
