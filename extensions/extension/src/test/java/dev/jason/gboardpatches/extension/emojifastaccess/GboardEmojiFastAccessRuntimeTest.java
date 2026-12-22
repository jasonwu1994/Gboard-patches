package dev.jason.gboardpatches.extension.emojifastaccess;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import android.os.UserManager;
import java.lang.reflect.Proxy;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;
import static org.junit.Assert.*;
import dev.jason.gboardpatches.extension.flagsettings.GboardFlagRuntimeContext;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettings;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public final class GboardEmojiFastAccessRuntimeTest {
    private static final String FLAG = GboardEmojiFastAccessPolicy.FLAG_NAME;
    private static final String STOCK = "com.whatsapp,com.google.android.apps.messaging";
    private Context context;
    private SharedPreferences preferences;

    @Before public void prepare() {
        context = RuntimeEnvironment.getApplication();
        Shadows.shadowOf(context.getSystemService(UserManager.class)).setUserUnlocked(true);
        preferences = context.getSharedPreferences(GboardPatchesSettings.PREF_FILE, 0);
        preferences.edit().clear().commit();
        ReflectionHelpers.setStaticField(GboardFlagRuntimeContext.class, "applicationContext", null);
    }

    @After public void clearContext() {
        ReflectionHelpers.setStaticField(GboardFlagRuntimeContext.class, "applicationContext", null);
    }

    @Test public void defaultOnAndToggleRestoresStockAllowlist() {
        assertTrue(GboardEmojiFastAccessSettings.DEFAULT_ENABLED);
        assertEquals("*", GboardEmojiFastAccessRuntime.applyFlagValue(FLAG, STOCK, context));
        assertTrue(GboardEmojiFastAccessSettings.write(context, false));
        assertEquals(STOCK, GboardEmojiFastAccessRuntime.applyFlagValue(FLAG, STOCK, context));
        preferences.edit().putString(GboardEmojiFastAccessSettings.PREF_KEY_ENABLED, "true").commit();
        assertEquals("*", GboardEmojiFastAccessRuntime.applyFlagValue(FLAG, STOCK, context));
        preferences.edit().putString(GboardEmojiFastAccessSettings.PREF_KEY_ENABLED, "false").commit();
        assertEquals(STOCK, GboardEmojiFastAccessRuntime.applyFlagValue(FLAG, STOCK, context));
    }

    @Test public void otherFlagsAndNonStringValuesArePreservedByIdentity() {
        for (Object original : new Object[] { null, true, 1L, new byte[0] }) {
            assertSame(original, GboardEmojiFastAccessRuntime.applyFlagValue(FLAG, original, context));
        }
        for (String name : new String[] { null, "fast_access_bar_app_whitelist_extra",
                "emoji_kitchen_sticker_share_confirmation_app_restriction" }) {
            assertSame(STOCK, GboardEmojiFastAccessRuntime.applyFlagValue(name, STOCK, context));
        }
    }

    @Test public void lockedUserPreservesStock() {
        Shadows.shadowOf(context.getSystemService(UserManager.class)).setUserUnlocked(false);
        assertSame(STOCK, GboardEmojiFastAccessRuntime.applyFlagValue(FLAG, STOCK, context));
        assertSame(STOCK, GboardEmojiFastAccessRuntime.applyFlagValue(FLAG, STOCK, null));
    }

    @Test public void readWriteFailuresCannotEscapeIntoGboard() {
        SharedPreferences broken = (SharedPreferences) Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class<?>[] { SharedPreferences.class },
                (proxy, method, args) -> { throw new IllegalStateException("read failed"); });
        Context failing = new ContextWrapper(context) {
            @Override public Context getApplicationContext() { return this; }
            @Override public SharedPreferences getSharedPreferences(String name, int mode) {
                return broken;
            }
        };
        assertSame(STOCK, GboardEmojiFastAccessRuntime.applyFlagValue(FLAG, STOCK, failing));
        assertNull(GboardEmojiFastAccessSettings.read(failing));
        assertFalse(GboardEmojiFastAccessSettings.write(failing, true));
    }
}
