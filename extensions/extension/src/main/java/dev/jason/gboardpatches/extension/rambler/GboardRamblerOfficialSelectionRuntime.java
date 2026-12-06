package dev.jason.gboardpatches.extension.rambler;

import android.app.Activity;
import android.app.Application;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.res.Resources;
import android.content.res.XmlResourceParser;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;

import org.xmlpull.v1.XmlPullParser;

import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicBoolean;

/** Keeps Agentic capability exposure aligned with Gboard's official selector. */
public final class GboardRamblerOfficialSelectionRuntime {
    private static final ThreadLocal<Integer> VOICE_SETTINGS_SCOPE_DEPTH =
            new ThreadLocal<Integer>();
    private static final ThreadLocal<Integer> DEFAULT_SELECTION_SUPPRESSION_DEPTH =
            new ThreadLocal<Integer>();

    private static volatile Boolean officialRamblerSelected;
    private static volatile Boolean ramblerSelectedForProcess;
    private static final long RESTART_DELAY_MS = 1_000L;
    private static final long RELAUNCH_DELAY_MS = 500L;
    private static final String SETTINGS_ACTIVITY_CLASS =
            "com.google.android.apps.inputmethod.latin.preference.SettingsActivity";
    private static final String VOICE_SETTINGS_FRAGMENT_CLASS =
            "com.google.android.apps.inputmethod.latin.preference.VoiceSettingsFragment";
    private static final String ENTER_PREF_HEADER_EXTRA = "ENTER_PREF_HEADER";
    private static final String ANDROID_NAMESPACE = "http://schemas.android.com/apk/res/android";
    private static final String[] SETTINGS_HEADER_XML = {"settings", "settings_legacy"};
    private static final AtomicBoolean RESTART_SCHEDULED = new AtomicBoolean(false);
    static volatile Runnable restartAction =
            GboardRamblerOfficialSelectionRuntime::restartIntoVoiceSettings;

    private GboardRamblerOfficialSelectionRuntime() {
    }

    public static boolean shouldEnableAgenticDictation() {
        if (isDefaultSelectionSuppressed()) {
            return false;
        }
        if (isVoiceSettingsScopeActive()) {
            return true;
        }
        Boolean selected = officialRamblerSelected;
        if (selected == null) {
            selected = readOfficialSelection();
        }
        return Boolean.TRUE.equals(selected);
    }

    /**
     * Whether Rambler was the selected voice input when this process first asked. The answer is
     * kept for the whole process: Gboard builds its dictation stack once, so following a later
     * switch would leave that stack half enabled and the microphone key unhandled. An unknown
     * selection counts as not Rambler. Inside the voice settings page this stays false, so the
     * page still sees every voice option it can switch to.
     */
    public static boolean isRamblerSelectedForProcess() {
        if (isVoiceSettingsScopeActive()) {
            return false;
        }
        if (RESTART_SCHEDULED.get()) {
            // A restart is pending for a changed selection: follow it so the settings pages
            // (such as Standard's Advanced features rows) already match the new choice.
            return Boolean.TRUE.equals(officialRamblerSelected);
        }
        Boolean latched = ramblerSelectedForProcess;
        if (latched != null) {
            return latched.booleanValue();
        }
        Boolean selected = officialRamblerSelected;
        if (selected == null) {
            selected = readOfficialSelection();
        }
        boolean value = Boolean.TRUE.equals(selected);
        ramblerSelectedForProcess = Boolean.valueOf(value);
        return value;
    }

    public static void enterVoiceSettingsScope() {
        VOICE_SETTINGS_SCOPE_DEPTH.set(Integer.valueOf(depth(VOICE_SETTINGS_SCOPE_DEPTH) + 1));
    }

    public static void exitVoiceSettingsScope() {
        decrement(VOICE_SETTINGS_SCOPE_DEPTH);
    }

    public static void updateOfficialSelection(boolean selected) {
        officialRamblerSelected = Boolean.valueOf(selected);
        Boolean latched = ramblerSelectedForProcess;
        if (latched != null && latched.booleanValue() != selected
                && RESTART_SCHEDULED.compareAndSet(false, true)) {
            try {
                restartAction.run();
            } catch (Throwable unavailable) {
                RESTART_SCHEDULED.set(false);
            }
        }
    }

    /**
     * The official selector changed after this process latched the other choice. Gboard built its
     * dictation stack for the latched choice, so the new one only takes effect in a new process.
     * Restart right away and reopen Gboard's voice settings page, the same page the switch was made
     * on; the system rebinds the input method. The selection is saved asynchronously, so the
     * restart waits briefly. If the user already left settings, or the page cannot be reopened,
     * the restart waits until every Gboard activity has stopped instead, so no open page closes.
     */
    private static void restartIntoVoiceSettings() {
        Application application = currentApplication();
        if (application == null) {
            throw new IllegalStateException("Application unavailable");
        }
        Handler handler = new Handler(Looper.getMainLooper());
        SettingsCloseTracker tracker = new SettingsCloseTracker();
        application.registerActivityLifecycleCallbacks(createSettingsCloseCallbacks(tracker, handler));
        handler.postDelayed(() -> {
            try {
                if (!tracker.allStopped() && reopenVoiceSettings(application)) {
                    Process.killProcess(Process.myPid());
                }
            } catch (Throwable ignored) {
                // Never crash Gboard from a delayed restart callback.
            }
        }, RELAUNCH_DELAY_MS);
    }

    static Application.ActivityLifecycleCallbacks createSettingsCloseCallbacks(
            SettingsCloseTracker tracker, Handler handler) {
        return new Application.ActivityLifecycleCallbacks() {
            @Override public void onActivityStarted(Activity activity) {
                try {
                    tracker.started();
                } catch (Throwable ignored) {
                    // Lifecycle callbacks must never crash Gboard.
                }
            }

            @Override public void onActivityStopped(Activity activity) {
                try {
                    boolean changingConfigurations =
                            activity != null && activity.isChangingConfigurations();
                    if (tracker.stopped(changingConfigurations)) {
                        handler.postDelayed(() -> {
                            try {
                                if (tracker.allStopped()) {
                                    Process.killProcess(Process.myPid());
                                }
                            } catch (Throwable ignored) {
                                // Never crash Gboard from a delayed restart callback.
                            }
                        }, RESTART_DELAY_MS);
                    }
                } catch (Throwable ignored) {
                    // Lifecycle callbacks must never crash Gboard.
                }
            }

            @Override public void onActivityCreated(Activity activity, Bundle state) { }
            @Override public void onActivityResumed(Activity activity) { }
            @Override public void onActivityPaused(Activity activity) { }
            @Override public void onActivitySaveInstanceState(Activity activity, Bundle state) { }
            @Override public void onActivityDestroyed(Activity activity) { }
        };
    }

    /** Reopens Gboard's settings on the voice page in a fresh task; false when unavailable. */
    private static boolean reopenVoiceSettings(Context context) {
        try {
            int headerKey = voiceSettingsHeaderKey(context);
            if (headerKey == 0) {
                return false;
            }
            ComponentName settings =
                    new ComponentName(context.getPackageName(), SETTINGS_ACTIVITY_CLASS);
            // The main settings list goes under the voice page, so Back still leads there.
            Intent main = new Intent().setComponent(settings);
            main.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            Intent voice = new Intent().setComponent(settings);
            voice.putExtra(ENTER_PREF_HEADER_EXTRA, headerKey);
            context.startActivities(new Intent[] {main, voice});
            return true;
        } catch (Throwable unavailable) {
            return false;
        }
    }

    /**
     * The settings activity opens a page from the string resource id of its header key. That id
     * changes between Gboard builds, so read it from the header list, where the voice header is
     * the entry that opens the voice settings fragment.
     */
    private static int voiceSettingsHeaderKey(Context context) {
        Resources resources = context.getResources();
        String resourcePackage = context.getPackageName();
        int icon = context.getApplicationInfo().icon;
        if (icon != 0) {
            try {
                resourcePackage = resources.getResourcePackageName(icon);
            } catch (Throwable ignored) {
                // Keep the application package.
            }
        }
        for (String name : SETTINGS_HEADER_XML) {
            int xml = resources.getIdentifier(name, "xml", resourcePackage);
            if (xml == 0) {
                continue;
            }
            XmlResourceParser parser = resources.getXml(xml);
            try {
                int key = findHeaderKey(parser, VOICE_SETTINGS_FRAGMENT_CLASS);
                if (key != 0) {
                    return key;
                }
            } catch (Throwable ignored) {
                // Try the next header list.
            } finally {
                parser.close();
            }
        }
        return 0;
    }

    static int findHeaderKey(XmlResourceParser parser, String fragmentClass) throws Exception {
        for (int event = parser.getEventType(); event != XmlPullParser.END_DOCUMENT;
                event = parser.next()) {
            if (event == XmlPullParser.START_TAG
                    && fragmentClass.equals(parser.getAttributeValue(ANDROID_NAMESPACE, "fragment"))) {
                return parser.getAttributeResourceValue(ANDROID_NAMESPACE, "key", 0);
            }
        }
        return 0;
    }

    private static Application currentApplication() {
        try {
            Object application = Class.forName("android.app.ActivityThread")
                    .getMethod("currentApplication").invoke(null);
            return application instanceof Application ? (Application) application : null;
        } catch (Throwable unavailable) {
            return null;
        }
    }

    /** Counts started Gboard activities; the switch happens on the open voice settings page. */
    static final class SettingsCloseTracker {
        private int started = 1;

        synchronized void started() {
            started++;
        }

        /** Returns true when the last started activity stopped for good. */
        synchronized boolean stopped(boolean changingConfigurations) {
            started = Math.max(0, started - 1);
            return started == 0 && !changingConfigurations;
        }

        synchronized boolean allStopped() {
            return started == 0;
        }
    }

    public static void enterDefaultSelectionSuppression() {
        DEFAULT_SELECTION_SUPPRESSION_DEPTH.set(Integer.valueOf(
                depth(DEFAULT_SELECTION_SUPPRESSION_DEPTH) + 1));
    }

    public static void exitDefaultSelectionSuppression() {
        decrement(DEFAULT_SELECTION_SUPPRESSION_DEPTH);
    }

    private static boolean isVoiceSettingsScopeActive() {
        return depth(VOICE_SETTINGS_SCOPE_DEPTH) > 0;
    }

    private static boolean isDefaultSelectionSuppressed() {
        return depth(DEFAULT_SELECTION_SUPPRESSION_DEPTH) > 0;
    }

    private static int depth(ThreadLocal<Integer> scope) {
        Integer value = scope.get();
        return value == null ? 0 : value.intValue();
    }

    private static void decrement(ThreadLocal<Integer> scope) {
        int next = depth(scope) - 1;
        if (next <= 0) {
            scope.remove();
        } else {
            scope.set(Integer.valueOf(next));
        }
    }

    private static Boolean readOfficialSelection() {
        try {
            Object application = Class.forName("android.app.ActivityThread")
                    .getMethod("currentApplication")
                    .invoke(null);
            if (!(application instanceof Context)) {
                return null;
            }
            ClassLoader loader = application.getClass().getClassLoader();
            Class<?> support = Class.forName("ndi", false, loader);
            Method selection = support.getDeclaredMethod("a", Context.class);
            selection.setAccessible(true);
            Object value = selection.invoke(null, application);
            if (value instanceof Boolean) {
                officialRamblerSelected = (Boolean) value;
                return (Boolean) value;
            }
        } catch (Throwable ignored) {
            // Application or the exact formal selector may not be ready yet.
        }
        return null;
    }

    static void resetForTests() {
        VOICE_SETTINGS_SCOPE_DEPTH.remove();
        DEFAULT_SELECTION_SUPPRESSION_DEPTH.remove();
        officialRamblerSelected = null;
        ramblerSelectedForProcess = null;
        RESTART_SCHEDULED.set(false);
        restartAction = GboardRamblerOfficialSelectionRuntime::restartIntoVoiceSettings;
    }
}
