package dev.jason.gboardpatches.extension.toprowswipe;

import android.content.Context;
import android.content.ContextWrapper;
import android.graphics.drawable.Icon;
import android.inputmethodservice.InputMethodService;
import android.view.inputmethod.InputConnection;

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
            GboardTopRowSwipeSettings.RuntimeSettings snapshot =
                    GboardTopRowPanelRuntime.readActiveRuntimeSettings(context);
            if (snapshot == null) {
                return original;
            }
            List<String> result = copyStrings(stock);
            boolean changed = false;
            if (snapshot.toolbarPanelEnabled && !result.contains(TOKEN)) {
                result.add(TOKEN);
                changed = true;
            }
            if (snapshot.actions != null) {
                for (GboardTopRowSwipeSettings.SlotText action : snapshot.actions) {
                    if (action == null || !action.showInToolbar) {
                        continue;
                    }
                    String actionToken = GboardSnippetToolbarIcons.actionTokenForId(action.id);
                    if (actionToken != null && !result.contains(actionToken)) {
                        result.add(actionToken);
                        changed = true;
                    }
                }
            }
            if (!changed) {
                return original;
            }
            return copyCatalog(context, original, result);
        } catch (Throwable ignored) {
            return original;
        }
    }

    private static Object copyCatalog(Context context, Object original, Collection<?> result)
            throws ReflectiveOperationException {
        prepare(context.getClassLoader());
        Class<?> catalog = Class.forName("xaf", false, original.getClass().getClassLoader());
        Method copy = catalog.getDeclaredMethod("n", Collection.class);
        copy.setAccessible(true);
        return copy.invoke(null, result);
    }

    public static Object appendPanel(Context context, Object original, String token)
            throws ReflectiveOperationException {
        if (!(original instanceof Collection<?> stock) || stock.contains(token)) return original;
        List<String> entries = copyStrings(stock);
        entries.add(token);
        return copyCatalog(context, original, entries);
    }

    public static void registerPanel(Object controller, String token, Icon image, String label,
            Runnable action) throws ReflectiveOperationException {
        prepare(controller.getClass().getClassLoader());
        handles.register(controller, token, image, label, action);
    }

    public static synchronized void prepare(ClassLoader loader)
            throws ReflectiveOperationException {
        if (handles == null || handles.loader != loader) {
            handles = new Handles(loader);
        }
    }

    public void register(Object controller, Context context) throws Throwable {
        if (controller == null || context == null) {
            return;
        }
        GboardTopRowSwipeSettings.RuntimeSettings snapshot =
                GboardTopRowPanelRuntime.readActiveRuntimeSettings(context);
        if (snapshot == null) {
            return;
        }
        prepare(controller.getClass().getClassLoader());
        Handles activeHandles = handles;
        if (snapshot.toolbarPanelEnabled) {
            try {
                Icon icon = GboardTopRowPanelIcon.createIcon(context);
                if (icon != null) {
                    String label = label(context);
                    String closeLabel = closeLabel(context);
                    String pinLabel = pinLabel(context);
                    String settingsLabel = settingsLabel(context);
                    String undoLabel = undoLabel(context);
                    activeHandles.register(
                            controller,
                            TOKEN,
                            icon,
                            label,
                            new TogglePanelAction(context, label, closeLabel, pinLabel,
                                    settingsLabel, undoLabel));
                }
            } catch (Throwable ignored) {
                // Isolate main panel registration failure from pinned action registrations.
            }
        }
        if (snapshot.actions != null) {
            for (GboardTopRowSwipeSettings.SlotText action : snapshot.actions) {
                if (action == null || !action.showInToolbar) {
                    continue;
                }
                try {
                    String actionToken = GboardSnippetToolbarIcons.actionTokenForId(action.id);
                    if (actionToken == null) {
                        continue;
                    }
                    Icon actionIcon = GboardSnippetToolbarIcons.createIcon(
                            context,
                            action.toolbarIcon,
                            action.toolbarLabel,
                            action.displayText,
                            action.isJavaScript);
                    if (actionIcon == null) {
                        continue;
                    }
                    String displayLabel = action.displayText != null && !action.displayText.isBlank()
                            ? action.displayText.trim()
                            : action.id;
                    activeHandles.register(
                            controller,
                            actionToken,
                            actionIcon,
                            displayLabel,
                            new ExecutePinnedAction(context, action.id));
                } catch (Throwable ignored) {
                    // One failing pinned action must not block remaining toolbar actions.
                }
            }
        }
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

    static String undoLabel(Context context) {
        return GboardSettingsText.packagedOrDefault(
                context,
                R.string.gboard_patches_top_row_panel_undo_cd,
                "Undo last script");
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
        private final String undoDescription;

        private TogglePanelAction(Context context, String panelTitle, String closeDescription,
                String pinDescription, String settingsDescription, String undoDescription) {
            Context stable = context != null && context.getApplicationContext() != null
                    ? context.getApplicationContext() : context;
            this.contextReference = new WeakReference<>(stable);
            this.panelTitle = panelTitle;
            this.closeDescription = closeDescription;
            this.pinDescription = pinDescription;
            this.settingsDescription = settingsDescription;
            this.undoDescription = undoDescription;
        }

        @Override
        public void run() {
            try {
                Context context = contextReference.get();
                if (context == null) {
                    context = GboardTopRowFloatingPanelRuntime.activeInputMethodService();
                }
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
                        settingsDescription,
                        undoDescription);
            } catch (Throwable ignored) {
                // Synthetic Access Point callbacks must never throw into Gboard.
            }
        }
    }

    private static final class ExecutePinnedAction implements Runnable {
        private final WeakReference<Context> rawContextReference;
        private final WeakReference<Context> appContextReference;
        private final String actionId;

        private ExecutePinnedAction(Context context, String actionId) {
            this.rawContextReference = new WeakReference<>(context);
            Context appContext = context != null ? context.getApplicationContext() : null;
            this.appContextReference = new WeakReference<>(appContext != null ? appContext : context);
            this.actionId = actionId;
        }

        @Override
        public void run() {
            try {
                InputMethodService service =
                        GboardTopRowFloatingPanelRuntime.activeInputMethodService();
                if (service == null) {
                    service = unwrapInputMethodService(rawContextReference.get());
                }
                if (service == null) {
                    return;
                }
                Context storedContext = appContextReference.get();
                Context effectiveContext = storedContext != null ? storedContext : service;
                GboardTopRowSwipeSettings.RuntimeSettings snapshot =
                        GboardTopRowPanelRuntime.readActiveRuntimeSettings(effectiveContext);
                if (snapshot == null || snapshot.actions == null) {
                    return;
                }
                for (int index = 0; index < snapshot.actions.size(); index++) {
                    GboardTopRowSwipeSettings.SlotText slot = snapshot.actions.get(index);
                    if (slot == null || !actionId.equals(slot.id)) {
                        continue;
                    }
                    if (!slot.showInToolbar) {
                        return;
                    }
                    if (slot.isJavaScript) {
                        GboardQuickJsFeature.QuickJsSlotConfig config =
                                new GboardQuickJsFeature.QuickJsSlotConfig(
                                        index,
                                        slot.scriptText,
                                        slot.timeoutMs,
                                        slot.autoUseAllInput, slot.displayText);
                        GboardQuickJsFeature.consumePanelScript(
                                effectiveContext,
                                service,
                                config);
                    } else {
                        InputConnection connection = service.getCurrentInputConnection();
                        if (connection != null
                                && slot.commitText != null
                                && !slot.commitText.isEmpty()) {
                            connection.commitText(slot.commitText, 1);
                        }
                    }
                    return;
                }
            } catch (Throwable ignored) {
                // Synthetic Access Point callbacks must never throw into Gboard.
            }
        }

        private static InputMethodService unwrapInputMethodService(Context context) {
            Context current = context;
            int depth = 0;
            while (current != null && depth < 16) {
                if (current instanceof InputMethodService ims) {
                    return ims;
                }
                if (!(current instanceof ContextWrapper wrapper)) {
                    break;
                }
                Context base = wrapper.getBaseContext();
                if (base == current) {
                    break;
                }
                current = base;
                depth++;
            }
            return null;
        }
    }

    static final class Handles {
        final ClassLoader loader;
        final Method factory, token, icon, runnable, build, register;
        final Field iconObject, title;

        Handles(ClassLoader loader) throws ReflectiveOperationException {
            this.loader = loader;
            Class<?> descriptor = Class.forName("mvd", false, loader);
            Class<?> builder = Class.forName("muy", false, loader);
            Class<?> controller = Class.forName("myf", false, loader);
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
