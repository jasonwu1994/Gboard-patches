package dev.jason.gboardpatches.extension.settings;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.content.IntentFilter;
import android.inputmethodservice.InputMethodService;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.util.Log;

import java.lang.ref.WeakReference;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Gboard builds its toolbar Access Points once, possibly before the first unlock after boot.
 * At that point patch settings are unreadable, so every patch button is skipped and stays
 * missing until Gboard restarts. When that happened, this class waits for the unlock and then
 * restarts the keyboard process once while the keyboard is hidden; the system rebinds the input
 * method right away and the toolbar is rebuilt with the settings available. Never throws.
 */
public final class GboardUnlockRestart {
    private static final String TAG = "GboardPatches";
    private static final long FIRST_CHECK_DELAY_MS = 500L;
    private static final long HIDDEN_POLL_MS = 1_000L;
    /** Give up after ~10 minutes of continuous typing; a later manual restart still works. */
    private static final int MAX_POLLS = 600;

    private static final AtomicBoolean ARMED = new AtomicBoolean(false);
    private static final AtomicBoolean FIRED = new AtomicBoolean(false);
    private static volatile WeakReference<InputMethodService> serviceRef =
            new WeakReference<>(null);
    static volatile Runnable restartAction = () -> Process.killProcess(Process.myPid());

    private GboardUnlockRestart() {
    }

    /** Call after the toolbar Access Points were registered with {@code context}. */
    public static void armIfLocked(Context context) {
        try {
            if (context == null || GboardPatchesSettings.isUserUnlocked(context)) {
                return;
            }
            InputMethodService service = unwrapService(context);
            if (service != null) {
                serviceRef = new WeakReference<>(service);
            }
            if (!ARMED.compareAndSet(false, true)) {
                return;
            }
            Context application = context.getApplicationContext();
            Context receiverContext = application != null ? application : context;
            BroadcastReceiver receiver = new BroadcastReceiver() {
                @Override
                public void onReceive(Context ignored, Intent intent) {
                    onUnlocked(receiverContext, this);
                }
            };
            IntentFilter filter = new IntentFilter(Intent.ACTION_USER_UNLOCKED);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                receiverContext.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED);
            } else {
                receiverContext.registerReceiver(receiver, filter);
            }
            // The unlock may have landed between the first check and the registration.
            if (GboardPatchesSettings.isUserUnlocked(receiverContext)) {
                onUnlocked(receiverContext, receiver);
            }
        } catch (Throwable failure) {
            logWarning("Failed to arm post-unlock toolbar refresh", failure);
        }
    }

    private static void onUnlocked(Context context, BroadcastReceiver receiver) {
        try {
            if (!FIRED.compareAndSet(false, true)) {
                return;
            }
            try {
                context.unregisterReceiver(receiver);
            } catch (Throwable ignored) {
                // Already unregistered.
            }
            schedule(new Handler(Looper.getMainLooper()), 0, FIRST_CHECK_DELAY_MS);
        } catch (Throwable failure) {
            logWarning("Failed to schedule post-unlock toolbar refresh", failure);
        }
    }

    private static void schedule(Handler handler, int attempt, long delayMs) {
        handler.postDelayed(() -> {
            try {
                InputMethodService service = serviceRef.get();
                if (service != null && service.isInputViewShown()) {
                    if (attempt < MAX_POLLS) {
                        schedule(handler, attempt + 1, HIDDEN_POLL_MS);
                    }
                    return;
                }
                Log.i(TAG, "Restarting keyboard once after unlock to load toolbar buttons");
                restartAction.run();
            } catch (Throwable failure) {
                logWarning("Post-unlock toolbar refresh failed", failure);
            }
        }, delayMs);
    }

    private static InputMethodService unwrapService(Context context) {
        Context current = context;
        for (int depth = 0; current != null && depth < 12; depth++) {
            if (current instanceof InputMethodService service) {
                return service;
            }
            if (!(current instanceof ContextWrapper wrapper)) {
                return null;
            }
            current = wrapper.getBaseContext();
        }
        return null;
    }

    /** Test hook: forget earlier arming so each test starts from a fresh process state. */
    static void resetForTest(Runnable action) {
        ARMED.set(false);
        FIRED.set(false);
        serviceRef = new WeakReference<>(null);
        restartAction = action;
    }

    private static void logWarning(String message, Throwable failure) {
        try {
            Log.w(TAG, message, failure);
        } catch (Throwable ignored) {
        }
    }
}
