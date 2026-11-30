package dev.jason.gboardpatches.extension.toprowswipe;

import android.content.Context;
import android.graphics.drawable.Icon;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import dev.jason.gboardpatches.extension.R;
import dev.jason.gboardpatches.extension.settings.GboardSettingsText;

/** Draggable tools-menu Access Point that opens the floating snippets & scripts panel. */
public final class GboardTopRowPanelAccessPointContribution {
    public static final String TOKEN = "custom_top_row_panel";
    static final String ENGLISH_LABEL = "Snippets & Scripts";
    static final String ENGLISH_CLOSE = "Close";
    public static final GboardTopRowPanelAccessPointContribution INSTANCE =
            new GboardTopRowPanelAccessPointContribution();

    private static volatile Handles handles;

    private GboardTopRowPanelAccessPointContribution() {
    }

    public Object extendOrderCatalog(Context context, Object original) {
        try {
            if (!(original instanceof Collection<?> stock)) {
                return original;
            }
            if (!GboardTopRowPanelRuntime.isToolbarPanelEnabled(context)) {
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
                || !GboardTopRowPanelRuntime.isToolbarPanelEnabled(context)) {
            return;
        }
        prepare(controller.getClass().getClassLoader());
        Handles activeHandles = handles;
        Icon icon = GboardTopRowPanelIcon.createIcon(context);
        if (icon == null) {
            return;
        }
        String label = label(context);
        String closeLabel = closeLabel(context);
        String pinLabel = pinLabel(context);
        String settingsLabel = settingsLabel(context);
        activeHandles.register(
                controller,
                TOKEN,
                icon,
                label,
                new TogglePanelAction(context, label, closeLabel, pinLabel, settingsLabel));
    }

    static String label(Context context) {
        return GboardSettingsText.packagedOrDefault(
                context,
                R.string.gboard_patches_top_row_ap_label,
                ENGLISH_LABEL);
    }

    static String closeLabel(Context context) {
        return GboardSettingsText.packagedOrDefault(
                context,
                R.string.gboard_patches_dialog_close,
                ENGLISH_CLOSE);
    }

    static String pinLabel(Context context) {
        return GboardSettingsText.packagedOrDefault(
                context,
                R.string.gboard_patches_top_row_panel_pin_cd,
                "Keep panel open");
    }

    static String settingsLabel(Context context) {
        return GboardSettingsText.packagedOrDefault(
                context,
                R.string.gboard_patches_top_row_panel_settings_cd,
                "Open settings");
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

    private static final class TogglePanelAction implements Runnable {
        private final WeakReference<Context> contextReference;
        private final String panelTitle;
        private final String closeDescription;
        private final String pinDescription;
        private final String settingsDescription;

        private TogglePanelAction(Context context, String panelTitle, String closeDescription,
                String pinDescription, String settingsDescription) {
            this.contextReference = new WeakReference<>(context);
            this.panelTitle = panelTitle;
            this.closeDescription = closeDescription;
            this.pinDescription = pinDescription;
            this.settingsDescription = settingsDescription;
        }

        @Override
        public void run() {
            try {
                Context context = contextReference.get();
                if (!GboardTopRowPanelRuntime.isToolbarPanelEnabled(context)) {
                    GboardTopRowFloatingPanelRuntime.dismiss();
                    return;
                }
                GboardTopRowPanelRuntime.ensurePanelHostInstalled();
                GboardTopRowFloatingPanelRuntime.toggle(
                        context,
                        panelTitle,
                        closeDescription,
                        pinDescription,
                        settingsDescription);
            } catch (Throwable ignored) {
                // Synthetic Access Point callbacks must never throw into Gboard.
            }
        }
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
