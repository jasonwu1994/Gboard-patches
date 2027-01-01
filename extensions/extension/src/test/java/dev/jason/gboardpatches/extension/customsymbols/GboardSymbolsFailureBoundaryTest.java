package dev.jason.gboardpatches.extension.customsymbols;

import android.content.Context;

import dev.jason.gboardpatches.extension.settings.GboardPatchesSettings;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract.FeatureHost;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract.Intent;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.List;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public final class GboardSymbolsFailureBoundaryTest {
    @After public void reset() { GboardPatchesSettings.setStorage(null); }

    @Test public void lockedStorageNeverOpensHistoryAndDisabledPanelStaysClosed() {
        Context context = RuntimeEnvironment.getApplication();
        AtomicInteger historyReads = new AtomicInteger();
        var guarded = new android.content.ContextWrapper(context) {
            @Override public android.content.SharedPreferences getSharedPreferences(String name, int mode) {
                historyReads.incrementAndGet();
                return null;
            }
        };
        GboardPatchesSettings.setStorage(owner -> null);
        assertFalse(GboardSymbolsAccessPoint.toggle(guarded));
        GboardPatchesSettings.setStorage(null);
        var prefs = GboardPatchesSettings.preferencesOrNull(context);
        prefs.edit().putString(GboardCustomSymbolsConfig.KEY,
                "{\"version\":1,\"columns\":8,\"enabled\":false,\"groups\":[]}").commit();
        assertFalse(GboardSymbolsAccessPoint.toggle(guarded));
        assertEquals(0, historyReads.get());
    }

    @Test public void missingDescriptorPreservesOriginalCatalog() {
        Context context = RuntimeEnvironment.getApplication();
        Object stock = List.of("clipboard");
        assertSame(stock, GboardSymbolsAccessPoint.extendOrderCatalog(context, stock));
        GboardSymbolsAccessPoint.register(new Object(), context);
    }

    @Test public void failedReadKeepsTheOriginalCatalogAndDoesNotOpenAPanel() {
        Context context = RuntimeEnvironment.getApplication();
        GboardPatchesSettings.setStorage(owner -> { throw new AssertionError("unavailable"); });
        Object stock = List.of("clipboard");
        assertSame(stock, GboardSymbolsAccessPoint.extendOrderCatalog(context, stock));
        GboardSymbolsAccessPoint.register(new Object(), context);
        assertFalse(GboardSymbolsAccessPoint.toggle(context));
    }

    @Test public void rejectedAndStaleMovesCannotEscapeOrOverwriteSettings() throws Exception {
        var prefs = RuntimeEnvironment.getApplication().getSharedPreferences("orders", 0);
        var config = GboardCustomSymbolsConfig.defaults();
        config.add("G", "A B");
        prefs.edit().putString(GboardCustomSymbolsConfig.KEY, config.json()).commit();
        AtomicInteger rejected = new AtomicInteger();
        GboardSymbolsAccessPoint.move(task -> { throw new RejectedExecutionException(); },
                prefs, "user:G", List.of("A", "B"), 0, 1, rejected::incrementAndGet);
        GboardSymbolsAccessPoint.move(Runnable::run, prefs, "user:G", List.of("B", "A"), 0, 1,
                () -> { rejected.incrementAndGet(); throw new AssertionError("detached"); });
        assertEquals(2, rejected.get());
        assertEquals(config.json(), prefs.getString(GboardCustomSymbolsConfig.KEY, null));
    }

    @Test public void missingFeatureAndDestroyedHostFailClosed() {
        Context context = RuntimeEnvironment.getApplication();
        var feature = new GboardCustomSymbolsSettingsFeature(context,
                owner -> { throw new AssertionError("marker"); }, owner -> true,
                (owner, names, save) -> {});
        assertFalse(feature.isAvailable(context));
        assertNotNull(feature.buildScreen(new FeatureHost() {
            public Context getContext() { throw new AssertionError("destroyed"); }
            public void submit(Intent intent) { throw new AssertionError("destroyed"); }
        }));
    }
}
