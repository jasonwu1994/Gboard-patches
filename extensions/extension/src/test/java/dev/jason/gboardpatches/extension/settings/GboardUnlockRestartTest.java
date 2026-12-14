package dev.jason.gboardpatches.extension.settings;

import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Looper;
import android.os.UserManager;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.LooperMode;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.shadows.ShadowUserManager;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
@LooperMode(LooperMode.Mode.PAUSED)
public final class GboardUnlockRestartTest {
    private Context application;
    private ShadowUserManager shadowUserManager;
    private final AtomicInteger restarts = new AtomicInteger();

    @Before
    public void setUp() {
        application = RuntimeEnvironment.getApplication();
        UserManager userManager = (UserManager) application.getSystemService(Context.USER_SERVICE);
        shadowUserManager = Shadow.extract(userManager);
        GboardUnlockRestart.resetForTest(restarts::incrementAndGet);
    }

    @After
    public void tearDown() {
        shadowUserManager.setUserUnlocked(true);
    }

    @Test
    public void toolbarBuiltAfterUnlockNeverRestarts() {
        shadowUserManager.setUserUnlocked(true);

        GboardUnlockRestart.armIfLocked(application);
        application.sendBroadcast(new Intent(Intent.ACTION_USER_UNLOCKED));
        idleMainFor(Duration.ofSeconds(5));

        Assert.assertEquals(0, restarts.get());
    }

    @Test
    public void toolbarBuiltWhileLockedRestartsOnceAfterUnlock() {
        shadowUserManager.setUserUnlocked(false);

        GboardUnlockRestart.armIfLocked(application);
        GboardUnlockRestart.armIfLocked(application);
        idleMainFor(Duration.ofSeconds(5));
        Assert.assertEquals("must wait for the unlock", 0, restarts.get());

        shadowUserManager.setUserUnlocked(true);
        application.sendBroadcast(new Intent(Intent.ACTION_USER_UNLOCKED));
        application.sendBroadcast(new Intent(Intent.ACTION_USER_UNLOCKED));
        idleMainFor(Duration.ofSeconds(5));

        Assert.assertEquals(1, restarts.get());
    }

    @Test
    public void failingRestartNeverEscapes() {
        GboardUnlockRestart.resetForTest(() -> {
            throw new IllegalStateException("restart");
        });
        shadowUserManager.setUserUnlocked(false);

        GboardUnlockRestart.armIfLocked(application);
        shadowUserManager.setUserUnlocked(true);
        application.sendBroadcast(new Intent(Intent.ACTION_USER_UNLOCKED));
        idleMainFor(Duration.ofSeconds(5));
    }

    private static void idleMainFor(Duration duration) {
        ShadowLooper looper = Shadow.extract(Looper.getMainLooper());
        looper.idle();
        looper.idleFor(duration);
    }
}
