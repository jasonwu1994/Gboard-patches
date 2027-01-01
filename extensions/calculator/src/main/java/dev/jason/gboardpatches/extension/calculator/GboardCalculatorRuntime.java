package dev.jason.gboardpatches.extension.calculator;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.inputmethodservice.InputMethodService;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.widget.FrameLayout;
import android.widget.Toast;

import java.lang.ref.WeakReference;

/** Coordinates bounded calculator evaluation with the active editor session. */
public final class GboardCalculatorRuntime {
    private static final int TEXT_LOOKBACK = GboardCalculatorEditorGuard.LOOKBACK;
    private static final Object LOCK = new Object();
    private static final GboardCalculatorSessionState SESSION_STATE =
            new GboardCalculatorSessionState();
    private static WeakReference<InputMethodService> activeService = new WeakReference<>(null);
    private static WeakReference<EditorInfo> activeEditor = new WeakReference<>(null);
    private static WeakReference<View> activeInputView = new WeakReference<>(null);
    private static WeakReference<GboardCalculatorSuggestionView.Handle> activeSuggestion =
            new WeakReference<>(null);
    private static WeakReference<GboardCalculatorDisplaySnapshot> activeDisplay =
            new WeakReference<>(null);
    private static boolean enabledForInputView;

    private static boolean refreshPending;

    private static final class MainQueue {
        static final Handler HANDLER = new Handler(Looper.getMainLooper());
        static final Runnable REFRESH = GboardCalculatorRuntime::refreshSuggestion;
    }

    private GboardCalculatorRuntime() {
    }

    public static void onInputViewStarted(Object receiver, boolean enabled) {
        try {
            if (!(receiver instanceof InputMethodService service)) {
                onInputWindowHidden();
                return;
            }
            EditorInfo editor = enabled ? service.getCurrentInputEditorInfo() : null;
            synchronized (LOCK) {
                SESSION_STATE.beginInputView();
                activeService = new WeakReference<>(service);
                activeEditor = new WeakReference<>(editor);
                activeInputView.clear();
                enabledForInputView = GboardCalculatorEditorGuard.readable(editor);
            }
            hideSuggestion();
        } catch (Throwable ignored) {
            onInputWindowHidden();
        }
    }

    public static void onSelectionUpdated(Object receiver, View inputView,
            int selectionStart, int selectionEnd) {
        try {
            synchronized (LOCK) {
                if (!enabledForInputView || receiver != activeService.get()) return;
                boolean eligible = selectionStart > 0 && selectionStart == selectionEnd
                        && inputView instanceof FrameLayout;
                SESSION_STATE.updateSelection(eligible ? selectionStart : 0);
                if (!eligible) {
                    if (activeSuggestion.get() != null) hideSuggestion();
                    return;
                }
                if (activeInputView.get() != inputView) {
                    activeInputView = new WeakReference<>(inputView);
                }
                // Coalesce notifications, never the text read for a tap.
                if (!refreshPending) {
                    refreshPending = MainQueue.HANDLER.post(MainQueue.REFRESH);
                    if (!refreshPending) hideSuggestion();
                }
            }
        } catch (Throwable ignored) {
            hideSuggestion();
        }
    }

    public static void onInputWindowHidden() {
        GboardCalculatorSafety.run(() -> {
            synchronized (LOCK) {
                SESSION_STATE.endInputView();
                activeService.clear();
                activeEditor.clear();
                activeInputView.clear();
                enabledForInputView = false;
            }
            hideSuggestion();
        });
    }

    private static boolean currentEditor(InputMethodService service, View host, long generation) {
        synchronized (LOCK) {
            EditorInfo editor = activeEditor.get();
            return enabledForInputView && service != null && service == activeService.get()
                    && host != null && host == activeInputView.get() && host.isAttachedToWindow()
                    && SESSION_STATE.canAccept(generation) && GboardCalculatorEditorGuard.readable(editor)
                    && editor == service.getCurrentInputEditorInfo();
        }
    }

    private static void refreshSuggestion() {
        try {
            InputMethodService service;
            View host;
            long generation;
            synchronized (LOCK) {
                refreshPending = false;
                service = activeService.get();
                host = activeInputView.get();
                generation = SESSION_STATE.currentGeneration();
            }
            if (!currentEditor(service, host, generation)) {
                hideSuggestionNow();
                return;
            }
            InputConnection connection = service.getCurrentInputConnection();
            CharSequence before = connection == null ? null
                    : connection.getTextBeforeCursor(TEXT_LOOKBACK, 0);
            GboardCalculatorDisplaySnapshot visible = activeDisplay.get();
            GboardCalculatorSuggestion.Candidate previous = visible != null
                    && visible.matchesCurrent(service, host, connection, generation)
                    ? visible.candidate() : null;
            showCandidate(service, host, connection, generation,
                    GboardCalculatorEditorGuard.candidate(before, SESSION_STATE.cursor(), previous));
        } catch (Throwable ignored) {
            hideSuggestionNow();
        }
    }

    private static void showCandidate(InputMethodService service, View host,
            InputConnection connection, long generation, GboardCalculatorSuggestion.Candidate next) {
        if (next == null || !currentEditor(service, host, generation)
                || connection != service.getCurrentInputConnection()) {
            hideSuggestionNow();
            return;
        }
        GboardCalculatorSuggestionView.Placement placement =
                GboardCalculatorSuggestionView.resolvePlacement(host);
        if (placement == null) {
            hideSuggestionNow();
            return;
        }
        GboardCalculatorSuggestionView.Handle handle = activeSuggestion.get();
        GboardCalculatorDisplaySnapshot visible = activeDisplay.get();
        if (handle != null && handle.matches(placement) && visible != null
                && visible.matchesCurrent(service, host, connection, generation)
                && visible.reuseLabels(next)) return;

        hideSuggestionNow();
        GboardCalculatorDisplaySnapshot display = new GboardCalculatorDisplaySnapshot(
                service, placement.host(), connection, generation, next);
        handle = GboardCalculatorSuggestionView.show(placement, next,
                new GboardCalculatorSuggestionView.Actions() {
                    @Override public void accept(boolean equation) {
                        acceptSuggestion(display, equation);
                    }

                    @Override public void copy() {
                        if (isCurrent(display)) {
                            copySuggestion(placement.host().getContext(), display.candidate());
                        }
                    }

                    @Override public void refreshPlacement() {
                        if (activeDisplay.get() == display && !refreshPending) refreshSuggestion();
                    }

                    @Override public void dismiss() {
                        synchronized (LOCK) {
                            if (activeDisplay.get() != display || activeInputView.get() != placement.host()) {
                                return;
                            }
                            if (refreshPending) {
                                MainQueue.HANDLER.removeCallbacks(MainQueue.REFRESH);
                                refreshPending = false;
                            }
                        }
                        hideSuggestionNow();
                    }
                });
        synchronized (LOCK) {
            activeDisplay = new WeakReference<>(display);
            activeSuggestion = new WeakReference<>(handle);
        }
    }

    private static boolean isCurrent(GboardCalculatorDisplaySnapshot display) {
        InputMethodService service = display.service();
        View host = activeInputView.get();
        return activeDisplay.get() == display && currentEditor(service, host, display.sessionGeneration())
                && display.matchesCurrent(service, host, service.getCurrentInputConnection(),
                        display.sessionGeneration());
    }

    private static void acceptSuggestion(GboardCalculatorDisplaySnapshot shown, boolean equation) {
        try {
            if (activeDisplay.get() != shown) return;
            if (!isCurrent(shown)) {
                hideSuggestionNow();
                return;
            }
            InputMethodService service = shown.service();
            InputConnection connection = service.getCurrentInputConnection();
            int cursor = SESSION_STATE.cursor();
            CharSequence before = connection.getTextBeforeCursor(TEXT_LOOKBACK, 0);
            String snapshot = before != null && before.length() <= TEXT_LOOKBACK
                    ? before.toString() : null;
            GboardCalculatorSuggestion.Candidate current =
                    GboardCalculatorEditorGuard.candidate(snapshot, cursor, shown.candidate());
            if (!isCurrent(shown) || service.getCurrentInputConnection() != connection) {
                hideSuggestionNow();
                return;
            }
            if (!shown.matchesCandidate(current)) {
                showCandidate(service, activeInputView.get(), connection, shown.sessionGeneration(), current);
                return;
            }
            int count = current.getDeleteBeforeCursorCount();
            connection.beginBatchEdit();
            try {
                if (cursor == SESSION_STATE.cursor() && isCurrent(shown)
                        && connection.deleteSurroundingText(count, 0) && isCurrent(shown)
                        && GboardCalculatorEditorGuard.deletionConfirmed(snapshot, count, cursor, connection)
                        && isCurrent(shown)) {
                    connection.commitText(equation ? current.getEquation() : current.getResult(), 1);
                }
            } finally {
                connection.endBatchEdit();
            }
            hideSuggestionNow();
        } catch (Throwable ignored) {
            hideSuggestionNow();
        }
    }

    private static void copySuggestion(Context context,
            GboardCalculatorSuggestion.Candidate candidate) {
        try {
            ClipboardManager clipboard = context != null
                    ? (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE) : null;
            if (clipboard == null || candidate == null) {
                return;
            }
            clipboard.setPrimaryClip(ClipData.newPlainText(
                    "Calculator result", candidate.getResult()));
            Toast.makeText(context, GboardCalculatorText.localized(
                    "已複製計算結果", "Calculator result copied"),
                    Toast.LENGTH_SHORT).show();
        } catch (Throwable ignored) {
            // Clipboard access must never escape into Gboard.
        }
    }

    private static void hideSuggestion() {
        postToMain(GboardCalculatorRuntime::hideSuggestionNow);
    }

    private static void hideSuggestionNow() {
        GboardCalculatorSuggestionView.Handle current;
        synchronized (LOCK) {
            current = activeSuggestion.get();
            activeSuggestion.clear();
            activeDisplay.clear();
        }
        if (current != null) {
            current.close();
        }
    }

    private static void postToMain(Runnable action) {
        if (action == null) {
            return;
        }
        GboardCalculatorSafety.run(() -> {
            if (Looper.myLooper() == Looper.getMainLooper()) {
                GboardCalculatorSafety.run(action);
            } else {
                MainQueue.HANDLER.post(
                        () -> GboardCalculatorSafety.run(action));
            }
        });
    }
}
