package dev.jason.gboardpatches.extension.hidelongpressaccents;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.UserManager;
import android.view.View;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowUserManager;

import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import dev.jason.gboardpatches.extension.settings.GboardPatchesSettings;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public final class GboardHideLongPressAccentsFailureBoundaryTest {
    private Context appContext;

    @Before
    public void setUp() {
        GboardHideLongPressAccentsRuntime.resetForTest();
        appContext = RuntimeEnvironment.getApplication();
        GboardPatchesSettings.preferences(appContext).edit().clear().commit();
    }

    @After
    public void tearDown() {
        GboardHideLongPressAccentsRuntime.resetForTest();
        GboardPatchesSettings.setStorage(null);
        UserManager userManager = appContext.getSystemService(UserManager.class);
        if (userManager != null) {
            Shadows.shadowOf(userManager).setUserUnlocked(true);
        }
    }

    @Test
    public void settingsReadContainsThrowableAndFailsClosed() {
        SharedPreferences throwingPrefs = (SharedPreferences) Proxy.newProxyInstance(
                SharedPreferences.class.getClassLoader(),
                new Class<?>[] {SharedPreferences.class},
                (proxy, method, args) -> {
                    throw new IllegalStateException("storage read failed");
                });

        Assert.assertFalse(GboardHideLongPressAccentsSettings.enabled(null));
        Assert.assertFalse(GboardHideLongPressAccentsSettings.enabled(throwingPrefs));
        Assert.assertEquals("", GboardHideLongPressAccentsSettings.keptChars(null));
        Assert.assertEquals("", GboardHideLongPressAccentsSettings.keptChars(throwingPrefs));
    }

    @Test
    public void runtimeContainsDirectBootLockedStateAndStorageThrowables() {
        GboardPatchesSettings.preferences(appContext)
                .edit()
                .putBoolean(GboardHideLongPressAccentsSettings.ENABLED, true)
                .commit();

        UserManager userManager = appContext.getSystemService(UserManager.class);
        Assert.assertNotNull(userManager);
        ShadowUserManager shadowUserManager = Shadows.shadowOf(userManager);
        shadowUserManager.setUserUnlocked(false);

        Assert.assertFalse(GboardHideLongPressAccentsRuntime.isEnabled(appContext));
        Assert.assertNull(GboardHideLongPressAccentsRuntime.failure());

        GboardHideLongPressAccentsRuntime.resetForTest();
        shadowUserManager.setUserUnlocked(true);
        GboardPatchesSettings.setStorage(context -> {
            throw new IllegalStateException("Direct Boot storage unavailable");
        });

        View view = new View(appContext);
        Object unknownMetadata = new Object();
        Assert.assertFalse(GboardHideLongPressAccentsRuntime.isEnabled(appContext));
        Assert.assertSame(unknownMetadata,
                GboardHideLongPressAccentsRuntime.maybePatchMetadata(view, unknownMetadata));
        Assert.assertNull(GboardHideLongPressAccentsRuntime.failure());
    }

    @Test
    public void runtimeContainsMalformedMetadataClassAndReturnsOriginal() {
        GboardHideLongPressAccentsRuntime.setEnabledOverrideForTest(Boolean.TRUE);
        Object incompatibleMetadata = new Object();

        Object result = GboardHideLongPressAccentsRuntime.maybePatchMetadata(
                new View(appContext), incompatibleMetadata);

        Assert.assertSame(incompatibleMetadata, result);
        Assert.assertNotNull(GboardHideLongPressAccentsRuntime.failure());
    }

    @Test
    public void settingsFeatureContainsAvailabilityReadAndToggleWriteFailures() {
        GboardHideLongPressAccentsSettingsFeature feature =
                new GboardHideLongPressAccentsSettingsFeature(appContext);

        Context throwingPmContext = new ContextWrapper(appContext) {
            @Override
            public Context getApplicationContext() {
                return this;
            }

            @Override
            public PackageManager getPackageManager() {
                throw new SecurityException("package manager failed");
            }
        };
        Assert.assertFalse(feature.isAvailable(throwingPmContext));

        GboardPatchesSettingsContract.Screen nullHostScreen = feature.buildScreen(null);
        GboardPatchesSettingsContract.ToggleRow nullHostToggle =
                (GboardPatchesSettingsContract.ToggleRow)
                        nullHostScreen.getSections().get(0).getItems().get(0);
        Assert.assertFalse(nullHostToggle.isEnabled());
        Assert.assertFalse(nullHostToggle.isChecked());

        GboardPatchesSettings.setStorage(context -> {
            throw new IllegalStateException("read failed");
        });
        GboardPatchesSettingsContract.FeatureHost host =
                new GboardPatchesSettingsContract.FeatureHost() {
                    @Override
                    public Context getContext() {
                        return appContext;
                    }

                    @Override
                    public void submit(GboardPatchesSettingsContract.Intent intent) {
                    }
                };
        GboardPatchesSettingsContract.Screen failedReadScreen = feature.buildScreen(host);
        GboardPatchesSettingsContract.ToggleRow failedReadToggle =
                (GboardPatchesSettingsContract.ToggleRow)
                        failedReadScreen.getSections().get(0).getItems().get(0);
        Assert.assertFalse(failedReadToggle.isEnabled());
        Assert.assertFalse(failedReadToggle.isChecked());

        SharedPreferences throwingWritePrefs = (SharedPreferences) Proxy.newProxyInstance(
                SharedPreferences.class.getClassLoader(),
                new Class<?>[] {SharedPreferences.class},
                (proxy, method, args) -> {
                    if ("getAll".equals(method.getName())) {
                        return Map.of(GboardHideLongPressAccentsSettings.ENABLED, Boolean.TRUE);
                    }
                    if ("edit".equals(method.getName())) {
                        throw new IllegalStateException("commit failed");
                    }
                    return null;
                });
        GboardPatchesSettings.setStorage(context -> throwingWritePrefs);
        AtomicReference<GboardPatchesSettingsContract.TextValueConsumer> textConsumer =
                new AtomicReference<>();
        AtomicReference<GboardPatchesSettingsContract.StringListConsumer> presetConsumer =
                new AtomicReference<>();
        GboardPatchesSettingsContract.Host recordingHost =
                (GboardPatchesSettingsContract.Host) Proxy.newProxyInstance(
                        GboardPatchesSettingsContract.Host.class.getClassLoader(),
                        new Class<?>[] {GboardPatchesSettingsContract.Host.class},
                        (proxy, method, args) -> {
                            if ("getContext".equals(method.getName())) {
                                return appContext;
                            }
                            if ("submit".equals(method.getName()) && args[0] != null) {
                                ((GboardPatchesSettingsContract.Intent) args[0])
                                        .apply((GboardPatchesSettingsContract.Host) proxy);
                                return null;
                            }
                            if ("showTextInputDialog".equals(method.getName())) {
                                textConsumer.set(
                                        (GboardPatchesSettingsContract.TextValueConsumer) args[3]);
                                return null;
                            }
                            if ("showMultiChoiceDialog".equals(method.getName())) {
                                presetConsumer.set(
                                        (GboardPatchesSettingsContract.StringListConsumer) args[5]);
                                return null;
                            }
                            return null;
                        });
        GboardPatchesSettingsContract.Screen writeScreen = feature.buildScreen(recordingHost);
        GboardPatchesSettingsContract.ToggleRow writeToggle =
                (GboardPatchesSettingsContract.ToggleRow)
                        writeScreen.getSections().get(0).getItems().get(0);
        GboardPatchesSettingsContract.ActionRow keptRow =
                (GboardPatchesSettingsContract.ActionRow)
                        writeScreen.getSections().get(0).getItems().get(1);
        GboardPatchesSettingsContract.ActionRow presetsRow =
                (GboardPatchesSettingsContract.ActionRow)
                        writeScreen.getSections().get(0).getItems().get(2);
        Assert.assertTrue(writeToggle.isEnabled());
        Assert.assertTrue(keptRow.isEnabled());
        Assert.assertTrue(presetsRow.isEnabled());
        writeToggle.getToggleAction().accept(true);
        keptRow.getAction().run();
        Assert.assertNotNull(textConsumer.get());
        textConsumer.get().accept("éèê");
        presetsRow.getAction().run();
        Assert.assertNotNull(presetConsumer.get());
        presetConsumer.get().accept(List.of("fr"));
    }
}
