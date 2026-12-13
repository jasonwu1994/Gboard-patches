package dev.jason.gboardpatches.extension.toprowswipe;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.pm.PackageManager;

import java.util.List;
import java.util.Set;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

import dev.jason.gboardpatches.extension.accesspoint.GboardAccessPointContributionsRuntime;
import dev.jason.gboardpatches.extension.secondtoolbar.GboardSecondToolbarLifecycleRuntime;
import dev.jason.gboardpatches.extension.secondtoolbar.GboardSecondToolbarSettings;
import dev.jason.gboardpatches.extension.secondtoolbar.GboardSecondToolbarToggleAccessPointContribution;

/**
 * Every host-to-extension entry added for Snippets &amp; Scripts and Second Toolbar Row must keep
 * stock behaviour when its dependencies fail, without letting the failure reach Gboard.
 */
@RunWith(RobolectricTestRunner.class)
public final class GboardSnippetsSecondToolbarFailureBoundaryTest {
    private final Context broken = new ContextWrapper(RuntimeEnvironment.getApplication()) {
        @Override
        public Context getApplicationContext() {
            throw new IllegalStateException("application context");
        }

        @Override
        public PackageManager getPackageManager() {
            throw new IllegalStateException("package manager");
        }

        @Override
        public ClassLoader getClassLoader() {
            throw new IllegalStateException("class loader");
        }
    };

    @Test
    public void lifecycleEntriesSwallowBadReceivers() {
        GboardTopRowPanelRuntime.start(new Object());
        GboardTopRowPanelRuntime.start(null);
        GboardTopRowPanelRuntime.end();
        GboardSecondToolbarLifecycleRuntime.start(new Object());
        GboardSecondToolbarLifecycleRuntime.start(null);
        GboardSecondToolbarLifecycleRuntime.end();
    }

    @Test
    public void enabledChecksFallBackToStockWhenContextFails() {
        Assert.assertFalse(GboardTopRowPanelRuntime.isToolbarPanelEnabled(broken));
        Assert.assertFalse(GboardTopRowPanelRuntime.isToolbarPanelEnabled(null));
        Assert.assertFalse(GboardSecondToolbarLifecycleRuntime.isToolbarToggleEnabled(broken));
        Assert.assertFalse(GboardSecondToolbarLifecycleRuntime.isToolbarToggleEnabled(null));
    }

    @Test
    public void accessPointContributionsKeepStockCatalog() {
        Set<String> stock = Set.of("stock_a", "stock_b");

        Assert.assertSame(stock,
                GboardTopRowPanelAccessPointContribution.INSTANCE.extendOrderCatalog(broken, stock));
        Assert.assertSame(stock, GboardSecondToolbarToggleAccessPointContribution.INSTANCE
                .extendOrderCatalog(broken, stock));
        Assert.assertSame(stock,
                GboardAccessPointContributionsRuntime.includeOrderCatalog(broken, stock));
        Object notACollection = List.of("x").iterator();
        Assert.assertSame(notACollection, GboardTopRowPanelAccessPointContribution.INSTANCE
                .extendOrderCatalog(broken, notACollection));
    }

    @Test
    public void controllerCreationSurvivesForeignControllerAndBrokenContext() {
        GboardAccessPointContributionsRuntime.afterControllerCreated(new Object(), broken);
        GboardAccessPointContributionsRuntime.afterControllerCreated(null, null);
    }

    @Test
    public void visibleCountWriteFailsClosedWhenContextIsBroken() {
        Assert.assertFalse(GboardSecondToolbarSettings.writeVisibleCount(broken, 7));
        Assert.assertFalse(GboardSecondToolbarSettings.writeVisibleCount(null, 0));
    }

    @Test
    public void autoCloseWritesFailClosedWhenContextIsBroken() {
        Assert.assertFalse(GboardSecondToolbarSettings.writeAutoCloseAfterTap(broken, true));
        Assert.assertFalse(GboardSecondToolbarSettings.writeAutoCloseAfterTap(null, true));
        Assert.assertFalse(GboardSecondToolbarSettings.applyAutoCloseFromKeyboard(broken, true));
        Assert.assertFalse(GboardSecondToolbarSettings.applyAutoCloseFromKeyboard(null, false));
    }
}
