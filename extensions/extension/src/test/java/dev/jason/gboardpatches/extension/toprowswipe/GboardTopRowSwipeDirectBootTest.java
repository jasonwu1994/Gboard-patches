package dev.jason.gboardpatches.extension.toprowswipe;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.UserManager;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.shadows.ShadowUserManager;

import dev.jason.gboardpatches.extension.secondtoolbar.GboardSecondToolbarSettings;

/**
 * Before the first unlock the keyboard runs with credential-protected storage sealed. Snippets
 * &amp; Scripts and Second Toolbar must report their settings as unavailable instead of opening the
 * locked preference files, which throw on a real device.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
public final class GboardTopRowSwipeDirectBootTest {
    private Context application;
    private ShadowUserManager shadowUserManager;

    @Before
    public void setUp() {
        application = RuntimeEnvironment.getApplication();
        UserManager userManager = (UserManager) application.getSystemService(Context.USER_SERVICE);
        shadowUserManager = Shadow.extract(userManager);
        shadowUserManager.setUserUnlocked(true);
    }

    @After
    public void tearDown() {
        shadowUserManager.setUserUnlocked(true);
    }

    @Test
    public void unlockedUserReadsSnippetsSettings() {
        GboardTopRowSwipeSettings.ensureDefaults(application);

        Assert.assertNotNull(GboardTopRowSwipeSettings.preferences(application));
        Assert.assertTrue(GboardTopRowSwipeSettings.readStrictRuntimeSettings(application).available);
    }

    @Test
    public void lockedUserNeverOpensCredentialProtectedStorage() {
        shadowUserManager.setUserUnlocked(false);
        Context sealed = new SealedStorageContext(application);

        Assert.assertNull(GboardTopRowSwipeSettings.preferences(sealed));
        Assert.assertFalse(GboardTopRowSwipeSettings.readStrictRuntimeSettings(sealed).available);
        GboardTopRowSwipeSettings.readJavaScriptStorageJson(sealed);
        GboardTopRowSwipeSettings.readJavaScriptRuntimeLimits(sealed);
        GboardTopRowSwipeSettings.writeJavaScriptStorageJson(sealed, "{\"k\":\"v\"}");
        Assert.assertFalse(GboardSecondToolbarSettings.writeEnabled(sealed, true));
        Assert.assertFalse(GboardSecondToolbarSettings.writeToolbarToggleEnabled(sealed, true));
    }

    /** Throws like a real device does when CE preferences are opened before unlock. */
    private static final class SealedStorageContext extends ContextWrapper {
        SealedStorageContext(Context base) {
            super(base);
        }

        @Override
        public Context getApplicationContext() {
            return this;
        }

        @Override
        public SharedPreferences getSharedPreferences(String name, int mode) {
            throw new IllegalStateException(
                    "SharedPreferences in credential encrypted storage are not available "
                            + "until after user (id 0) is unlocked");
        }
    }
}
