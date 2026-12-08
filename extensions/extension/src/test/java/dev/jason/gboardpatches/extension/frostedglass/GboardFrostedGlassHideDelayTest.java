package dev.jason.gboardpatches.extension.frostedglass;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Looper;
import android.os.UserManager;
import android.provider.Settings;
import android.view.Window;
import android.widget.FrameLayout;
import java.time.Duration;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.ConscryptMode;
import org.robolectric.annotation.GraphicsMode;

/**
 * The stock theme returns after the hide animation, so the wait has to follow the system
 * animation scale. Before Android 13 that scale is only readable from the global settings.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = {31, 32}, manifest = Config.NONE,
        shadows = GboardFrostedGlassLifecycleDirectBootTest.CountingSettings.class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public final class GboardFrostedGlassHideDelayTest {
    @Test public void animationsTurnedOffRestoreTheStockThemeAtOnce() {
        try (Fixture f = new Fixture(0f)) {
            f.showAndDraw();
            assertEquals(77, f.theme.getAlpha());
            GboardFrostedGlassLifecycleRuntime.onInputWindowHidden(f.ime);
            assertEquals("no animation to wait for", 255, f.theme.getAlpha());
        }
    }

    @Test public void aSlowedAnimationKeepsTheGlassForItsWholeLength() {
        try (Fixture f = new Fixture(2f)) {
            f.showAndDraw();
            GboardFrostedGlassLifecycleRuntime.onInputWindowHidden(f.ime);
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(700));
            assertEquals("the keyboard is still sliding out", 77, f.theme.getAlpha());
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(400));
            assertEquals(255, f.theme.getAlpha());
        }
    }

    @Test public void theDefaultScaleWaitsForTheStockAnimation() {
        try (Fixture f = new Fixture(1f)) {
            f.showAndDraw();
            GboardFrostedGlassLifecycleRuntime.onInputWindowHidden(f.ime);
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(200));
            assertEquals(77, f.theme.getAlpha());
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(400));
            assertEquals(255, f.theme.getAlpha());
        }
    }

    private static final class Fixture implements AutoCloseable {
        final ActivityController<Activity> host = Robolectric.buildActivity(Activity.class).setup().visible();
        final Dialog dialog = new Dialog(host.get());
        final GboardFrostedGlassLifecycleDirectBootTest.GuardedIme ime =
                Robolectric.setupService(GboardFrostedGlassLifecycleDirectBootTest.GuardedIme.class);
        final FrameLayout root = new FrameLayout(host.get());
        final GradientDrawable theme = new GradientDrawable();
        final Window window;

        Fixture(float animatorScale) {
            shadowOf(RuntimeEnvironment.getApplication().getSystemService(UserManager.class))
                    .setUserUnlocked(true);
            Settings.Global.putFloat(RuntimeEnvironment.getApplication().getContentResolver(),
                    Settings.Global.ANIMATOR_DURATION_SCALE, animatorScale);
            GboardFrostedGlassLifecycleDirectBootTest.CountingSettings.enabled = true;
            theme.setColor(Color.BLACK);
            root.setTag(".keyboard-base-area.keyboard-outline");
            root.setBackground(theme);
            dialog.setContentView(root);
            dialog.show();
            shadowOf(Looper.getMainLooper()).idle();
            assertTrue(root.isAttachedToWindow());
            root.layout(0, 0, 1000, 600);
            theme.setBounds(0, 0, 1000, 600);
            window = dialog.getWindow();
            ime.overrideDialog = dialog;
        }

        void showAndDraw() {
            GboardFrostedGlassLifecycleRuntime.onInputViewStarted(ime);
            assertFalse(window.getDecorView().getViewTreeObserver().dispatchOnPreDraw());
            window.getDecorView().getViewTreeObserver().dispatchOnDraw();
        }

        @Override public void close() {
            Settings.Global.putFloat(RuntimeEnvironment.getApplication().getContentResolver(),
                    Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
            GboardFrostedGlassLifecycleRuntime.onInputWindowHidden(ime);
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(2000));
            dialog.dismiss();
            host.close();
        }
    }
}
