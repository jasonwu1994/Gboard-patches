package dev.jason.gboardpatches.extension.secondtoolbar;

import android.content.Context;
import android.graphics.drawable.Icon;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import dev.jason.gboardpatches.extension.R;
import dev.jason.gboardpatches.extension.settings.GboardSettingsText;

/**
 * Draggable Access Point in Gboard's primary toolbar that instantly toggles the
 * persistent Second Toolbar Row on the live keyboard without closing or reopening Gboard.
 */
public final class GboardSecondToolbarToggleAccessPointContribution {
    public static final String TOKEN = GboardSecondToolbarConfig.TOOLBAR_TOGGLE_TOKEN;
    static final String ENGLISH_LABEL = "Second Toolbar";
    public static final GboardSecondToolbarToggleAccessPointContribution INSTANCE =
            new GboardSecondToolbarToggleAccessPointContribution();

    private static volatile Handles handles;

    private GboardSecondToolbarToggleAccessPointContribution() {
    }

    public Object extendOrderCatalog(Context context, Object original) {
        try {
            if (!(original instanceof Collection<?> stock)) {
                return original;
            }
            if (!GboardSecondToolbarLifecycleRuntime.isToolbarToggleEnabled(context)) {
                return original;
            }
            prepare(context.getClassLoader());
            List<String> result = appendToken(stock);
            Class<?> catalog = Class.forName("wpa", false, original.getClass().getClassLoader());
            Method copy = catalog.getDeclaredMethod("n", Collection.class);
            copy.setAccessible(true);
            return copy.invoke(null, result);
        } catch (Throwable ignored) {
            return original;
        }
    }

    public static synchronized void prepare(ClassLoader loader)
            throws ReflectiveOperationException {
        if (handles == null || handles.loader != loader) {
            handles = new Handles(loader);
        }
    }

    public void register(Object controller, Context context) throws Throwable {
        if (controller == null || context == null
                || !GboardSecondToolbarLifecycleRuntime.isToolbarToggleEnabled(context)) {
            return;
        }
        prepare(controller.getClass().getClassLoader());
        Handles activeHandles = handles;
        Icon icon = GboardSecondToolbarToggleIcon.createIcon(context);
        if (icon == null) {
            return;
        }
        String label = GboardSettingsText.packagedOrDefault(
                context,
                R.string.gboard_patches_second_toolbar_toggle_ap_label,
                ENGLISH_LABEL);
        activeHandles.register(
                controller,
                TOKEN,
                icon,
                label,
                () -> {
                    try {
                        GboardSecondToolbarLifecycleRuntime.ensureToolbarHostInstalled();
                        GboardSecondToolbarRuntime.toggleLive();
                    } catch (Throwable ignored) {
                        // Synthetic Access Point callbacks must never throw into Gboard.
                    }
                });
    }

    static List<String> appendToken(Collection<?> stock) {
        List<String> result = copyStrings(stock);
        if (!result.contains(TOKEN)) {
            result.add(TOKEN);
        }
        return result;
    }

    private static List<String> copyStrings(Collection<?> values) {
        List<String> result = new ArrayList<>();
        if (values != null) {
            for (Object value : values) {
                if (value instanceof String stringValue && !result.contains(stringValue)) {
                    result.add(stringValue);
                }
            }
        }
        return result;
    }

    static final class Handles {
        final ClassLoader loader;
        final Method factory, token, icon, runnable, build, register;
        final Field iconObject, title;

        Handles(ClassLoader loader) throws ReflectiveOperationException {
            this.loader = loader;
            Class<?> descriptor = Class.forName("mtr", false, loader);
            Class<?> builder = Class.forName("mtm", false, loader);
            Class<?> controller = Class.forName("mwv", false, loader);
            factory = method(descriptor, "c", builder, true);
            token = method(builder, "l", void.class, false, String.class);
            icon = method(builder, "i", void.class, false, int.class);
            runnable = method(builder, "q", void.class, false, Runnable.class);
            build = method(builder, "a", descriptor, false);
            register = method(controller, "g", void.class, false, descriptor, boolean.class);
            iconObject = field(builder, "c", Icon.class);
            title = field(builder, "d", String.class);
        }

        void register(Object controller, String tokenValue, Icon image,
                String text, Runnable callback) throws ReflectiveOperationException {
            Object builder = factory.invoke(null);
            token.invoke(builder, tokenValue);
            icon.invoke(builder, 0);
            iconObject.set(builder, image);
            title.set(builder, text);
            runnable.invoke(builder, callback);
            register.invoke(controller, build.invoke(builder), false);
        }

        private static Field field(Class<?> owner, String name, Class<?> type)
                throws ReflectiveOperationException {
            Field field = owner.getDeclaredField(name);
            if (field.getType() != type || Modifier.isStatic(field.getModifiers())) {
                throw new NoSuchFieldException(name);
            }
            field.setAccessible(true);
            return field;
        }

        private static Method method(Class<?> owner, String name, Class<?> result,
                boolean isStatic, Class<?>... args) throws ReflectiveOperationException {
            Method method = owner.getDeclaredMethod(name, args);
            if (method.getReturnType() != result
                    || Modifier.isStatic(method.getModifiers()) != isStatic) {
                throw new NoSuchMethodException(name);
            }
            method.setAccessible(true);
            return method;
        }
    }
}
