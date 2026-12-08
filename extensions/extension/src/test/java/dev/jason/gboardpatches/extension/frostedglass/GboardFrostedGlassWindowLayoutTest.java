package dev.jason.gboardpatches.extension.frostedglass;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Looper;
import android.os.UserManager;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import java.lang.reflect.Proxy;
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
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.shadows.ShadowWindowManagerImpl;

/**
 * The input method window belongs to the host. It is full screen because the floating toolbar
 * shown for a hardware keyboard or a stylus is laid out in the same window, far above the
 * keyboard area. The glass must never resize, move or re-anchor that window or its containers,
 * whether or not the system allows cross-window blur.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = {31, 33, 35}, manifest = Config.NONE, shadows = {
        GboardFrostedGlassLifecycleDirectBootTest.CountingSettings.class,
        GboardFrostedGlassWindowLayoutTest.CrossWindowBlur.class})
@ConscryptMode(ConscryptMode.Mode.OFF)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public final class GboardFrostedGlassWindowLayoutTest {
    @Test public void showWithCrossWindowBlurKeepsTheHostWindowAndStillAppliesTheGlass() {
        try (Fixture f = new Fixture()) {
            GboardFrostedGlassLifecycleRuntime.onInputViewStarted(f.ime);
            assertTrue("the cross-window blur branch must be the one under test",
                    CrossWindowBlur.queries > 0);
            f.assertHostLayoutUntouched();
            f.draw();
            assertEquals(77, f.theme.getAlpha());
            f.assertHostLayoutUntouched();
        }
    }

    @Test public void showWithoutAKeyboardSurfaceKeepsTheHostWindow() {
        try (Fixture f = new Fixture()) {
            // Hardware keyboard or stylus: the window holds only the floating toolbar.
            f.root.setTag("floating-toolbar-only");
            GboardFrostedGlassLifecycleRuntime.onInputViewStarted(f.ime);
            f.draw();
            f.assertHostLayoutUntouched();
            assertEquals("nothing but a keyboard surface is styled", 255, f.theme.getAlpha());
            GboardFrostedGlassLifecycleRuntime.onInputWindowHidden(f.ime);
            f.finishHide();
            f.assertHostLayoutUntouched();
        }
    }

    @Test public void keyboardCollapsingIntoTheFloatingToolbarKeepsTheHostWindow() {
        try (Fixture f = new Fixture()) {
            GboardFrostedGlassLifecycleRuntime.onInputViewStarted(f.ime);
            f.draw();
            assertEquals(77, f.theme.getAlpha());
            // The stylus takes over: the keyboard surface goes away, the window stays shown.
            f.root.setVisibility(View.GONE);
            GboardFrostedGlassLifecycleRuntime.onInputViewStarted(f.ime);
            f.draw();
            f.assertHostLayoutUntouched();
        }
    }

    @Test public void configureWithCrossWindowBlurKeepsTheHostWindow() {
        try (Fixture f = new Fixture()) {
            GboardFrostedGlassRuntime.onConfigureWindow(f.ime, false, false);
            GboardFrostedGlassLifecycleRuntime.afterConfigureWindow(f.window, false, false);
            assertTrue(CrossWindowBlur.queries > 0);
            f.draw();
            f.assertHostLayoutUntouched();
        }
    }

    @Test public void endingTheGlassDoesNotWriteBackAnOlderWindowLayout() {
        try (Fixture f = new Fixture()) {
            GboardFrostedGlassLifecycleRuntime.onInputViewStarted(f.ime);
            f.draw();
            // The host re-configures its own window while the glass is applied.
            f.window.setLayout(640, 480);
            f.window.setGravity(Gravity.TOP);
            GboardFrostedGlassLifecycleDirectBootTest.CountingSettings.enabled = false;
            GboardFrostedGlassLifecycleRuntime.onInputViewStarted(f.ime);
            WindowManager.LayoutParams attributes = f.window.getAttributes();
            assertEquals(640, attributes.width);
            assertEquals(480, attributes.height);
            assertEquals(Gravity.TOP, attributes.gravity);
            assertEquals("the glass itself is removed", 255, f.theme.getAlpha());
        }
    }

    @Test public void showLeavesTheWindowAttributesUnwrittenWhenNoBlurFlagIsSet() {
        try (Fixture f = new Fixture()) {
            int[] attributeWrites = f.countAttributeWrites();
            GboardFrostedGlassLifecycleRuntime.onInputViewStarted(f.ime);
            f.draw();
            GboardFrostedGlassLifecycleRuntime.onInputViewStarted(f.ime);
            assertTrue(CrossWindowBlur.queries > 0);
            assertEquals("a show must not cost a window relayout", 0, attributeWrites[0]);
        }
    }

    @Test public void showStillClearsABlurBehindFlagTheWindowCarries() {
        try (Fixture f = new Fixture()) {
            f.window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
            GboardFrostedGlassLifecycleRuntime.onInputViewStarted(f.ime);
            assertEquals(0, f.window.getAttributes().flags
                    & WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
            f.assertHostLayoutUntouched();
        }
    }

    @Test public void theSameHoldsWhenCrossWindowBlurIsOff() {
        try (Fixture f = new Fixture()) {
            CrossWindowBlur.enabled = false;
            GboardFrostedGlassLifecycleRuntime.onInputViewStarted(f.ime);
            f.draw();
            assertEquals(77, f.theme.getAlpha());
            f.assertHostLayoutUntouched();
        }
    }

    @Implements(className = "android.view.WindowManagerImpl", isInAndroidSdk = false)
    public static class CrossWindowBlur extends ShadowWindowManagerImpl {
        static boolean enabled;
        static int queries;
        @Implementation protected boolean isCrossWindowBlurEnabled() {
            queries++;
            return enabled;
        }
    }

    private static final class Fixture implements AutoCloseable {
        final ActivityController<Activity> host = Robolectric.buildActivity(Activity.class).setup().visible();
        final Dialog dialog = new Dialog(host.get());
        final GboardFrostedGlassLifecycleDirectBootTest.GuardedIme ime =
                Robolectric.setupService(GboardFrostedGlassLifecycleDirectBootTest.GuardedIme.class);
        // Mirrors the host hierarchy: a full-height container around the keyboard surface.
        final FrameLayout inputView = new FrameLayout(host.get());
        final FrameLayout root = new FrameLayout(host.get());
        final GradientDrawable theme = new GradientDrawable();
        final Window window;

        Fixture() {
            shadowOf(RuntimeEnvironment.getApplication().getSystemService(UserManager.class))
                    .setUserUnlocked(true);
            GboardFrostedGlassLifecycleDirectBootTest.CountingSettings.enabled = true;
            CrossWindowBlur.enabled = true;
            CrossWindowBlur.queries = 0;
            theme.setColor(Color.BLACK);
            root.setTag(".keyboard-base-area.keyboard-outline");
            root.setBackground(theme);
            inputView.addView(root, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 600, Gravity.TOP));
            dialog.setContentView(inputView, new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            window = dialog.getWindow();
            window.setLayout(WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT);
            window.setGravity(Gravity.NO_GRAVITY);
            dialog.show();
            shadowOf(Looper.getMainLooper()).idle();
            assertTrue(root.isAttachedToWindow());
            inputView.layout(0, 0, 1000, 2000);
            root.layout(0, 0, 1000, 600);
            theme.setBounds(0, 0, 1000, 600);
            ime.overrideDialog = dialog;
        }

        void assertHostLayoutUntouched() {
            WindowManager.LayoutParams attributes = window.getAttributes();
            assertEquals(WindowManager.LayoutParams.MATCH_PARENT, attributes.width);
            assertEquals(WindowManager.LayoutParams.MATCH_PARENT, attributes.height);
            assertEquals(Gravity.NO_GRAVITY, attributes.gravity);
            FrameLayout.LayoutParams surface = (FrameLayout.LayoutParams) root.getLayoutParams();
            assertEquals(600, surface.height);
            assertEquals(Gravity.TOP, surface.gravity);
            assertEquals(ViewGroup.LayoutParams.MATCH_PARENT, inputView.getLayoutParams().height);
        }

        /** Counts attribute changes the window dispatches from now on. */
        int[] countAttributeWrites() {
            int[] writes = {0};
            Window.Callback host = window.getCallback();
            window.setCallback((Window.Callback) Proxy.newProxyInstance(
                    Window.Callback.class.getClassLoader(), new Class<?>[]{Window.Callback.class},
                    (proxy, method, args) -> {
                        if ("onWindowAttributesChanged".equals(method.getName())) writes[0]++;
                        return method.invoke(host, args);
                    }));
            return writes;
        }

        void finishHide() {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(600));
        }

        void draw() {
            assertFalse(window.getDecorView().getViewTreeObserver().dispatchOnPreDraw());
            window.getDecorView().getViewTreeObserver().dispatchOnDraw();
        }

        @Override public void close() {
            CrossWindowBlur.enabled = false;
            GboardFrostedGlassLifecycleDirectBootTest.CountingSettings.enabled = true;
            shadowOf(RuntimeEnvironment.getApplication().getSystemService(UserManager.class))
                    .setUserUnlocked(true);
            GboardFrostedGlassLifecycleRuntime.onInputWindowHidden(ime);
            dialog.dismiss();
            host.close();
        }
    }
}
