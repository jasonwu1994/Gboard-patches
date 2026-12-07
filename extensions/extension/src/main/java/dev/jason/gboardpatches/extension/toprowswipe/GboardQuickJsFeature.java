package dev.jason.gboardpatches.extension.toprowswipe;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.inputmethodservice.InputMethodService;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.ExtractedText;
import android.view.inputmethod.ExtractedTextRequest;
import android.view.inputmethod.InputConnection;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import dev.jason.gboardpatches.extension.toprowswipe.GboardTopRowSwipeSettings;
import dev.jason.gboardpatches.extension.quickjs.QuickJsNgBridge;

public final class GboardQuickJsFeature {
    static final long DEFAULT_TIMEOUT_MS = GboardTopRowSwipeSettings.DEFAULT_TIMEOUT_MS;
    static final long FUTURE_TIMEOUT_GRACE_MS = 100L;
    static final int MAX_AUTO_INPUT_CHARS = 32_768;
    static final int MAX_AUTO_INPUT_SURROUNDING_CHARS = 16_384;
    private static final int QUICK_JS_EXECUTOR_MAX_THREADS = 2;
    private static final long QUICK_JS_EXECUTOR_KEEP_ALIVE_SECONDS = 30L;

    private static final String TOAST_ALREADY_RUNNING = "Script already running";
    private static final String TOAST_RUNNING = "Running script...";
    private static final String TOAST_FINISHED = "Script finished";
    private static final String TOAST_TIMED_OUT = "Script timed out";
    private static final String TOAST_FAILED = "Script failed";
    private static final String TOAST_OVERLAY_TAG = "gboardpatches:quickjs-toast";
    private static final long TOAST_OVERLAY_DURATION_MS = 1_700L;
    private static final int TOAST_OVERLAY_BOTTOM_MARGIN_DP = 24;

    private static final Object EXECUTOR_LOCK = new Object();
    private static final Object TOAST_LOCK = new Object();
    private static final AtomicInteger THREAD_COUNT = new AtomicInteger(0);
    private static final ConcurrentMap<QuickJsSlotKey, Boolean> RUNNING_SLOT_KEYS =
            new ConcurrentHashMap<>();

    private static volatile ExecutorService quickJsExecutor = newExecutor();
    private static volatile ScheduledExecutorService quickJsTimeoutExecutor =
            newTimeoutExecutor();
    private static ToastHandle currentToastHandle;

    public interface ScriptRuntime {
        Object evaluate(String wrappedScript);
    }

    public interface ToastHandle {
        void cancel();
        void show();
    }

    public interface ToastPresenter {
        ToastHandle make(Object context, String message);
    }

    private static final String LOG_TAG = "GboardPatches";

    public static final class QuickJsSlotConfig {
        public final int rowIndex;
        public final String scriptSource;
        public final long timeoutMs;
        public final boolean autoUseAllInput;

        public QuickJsSlotConfig(int rowIndex, String scriptSource, long timeoutMs,
                boolean autoUseAllInput) {
            this.rowIndex = rowIndex;
            this.scriptSource = scriptSource != null ? scriptSource : "";
            this.timeoutMs = timeoutMs;
            this.autoUseAllInput = autoUseAllInput;
        }
    }

    public static final class QuickJsSlotKey {
        final int rowIndex;

        public QuickJsSlotKey(int rowIndex) {
            this.rowIndex = rowIndex;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof QuickJsSlotKey otherKey)) {
                return false;
            }
            return rowIndex == otherKey.rowIndex;
        }

        @Override
        public int hashCode() {
            return Objects.hash(Integer.valueOf(rowIndex));
        }
    }

    public static final class EvaluationResult {
        public final boolean success;
        public final boolean timedOut;
        public final boolean shouldCommit;
        public final String committedText;
        public final String errorMessage;

        public EvaluationResult(boolean success, boolean timedOut, boolean shouldCommit,
                String committedText, String errorMessage) {
            this.success = success;
            this.timedOut = timedOut;
            this.shouldCommit = shouldCommit;
            this.committedText = committedText;
            this.errorMessage = errorMessage;
        }
    }

    static final class QuickJsTimedOutException extends RuntimeException {
        QuickJsTimedOutException(String message) {
            super(message);
        }
    }

    private GboardQuickJsFeature() {
    }

    public static EvaluationResult evaluateScript(String scriptBody) {
        return evaluateScript(new QuickJsNgScriptRuntime(DEFAULT_TIMEOUT_MS),
                scriptBody,
                "",
                DEFAULT_TIMEOUT_MS,
                "");
    }

    public static EvaluationResult evaluateScript(ScriptRuntime runtime, String scriptBody) {
        return evaluateScript(runtime, scriptBody, "", DEFAULT_TIMEOUT_MS, "");
    }

    public static EvaluationResult evaluateScript(ScriptRuntime runtime, String scriptBody,
            long timeoutMs) {
        return evaluateScript(runtime, scriptBody, "", timeoutMs, "");
    }

    public static EvaluationResult evaluateScript(ScriptRuntime runtime, String scriptBody,
            String input, long timeoutMs) {
        return evaluateScript(runtime, scriptBody, input, timeoutMs, "");
    }

    public static EvaluationResult evaluateScript(ScriptRuntime runtime, String scriptBody,
            String input, long timeoutMs, String globalJavaScript) {
        if (scriptBody == null) {
            return successNoCommit();
        }
        if (runtime == null) {
            return failed("QuickJS runtime unavailable");
        }
        if (timeoutMs <= 0L) {
            return failed("QuickJS timeout must be positive");
        }

        Future<EvaluationResult> future;
        try {
            future = executor().submit(() -> evaluateScriptOnCurrentThread(
                    runtime,
                    scriptBody,
                    input,
                    timeoutMs,
                    globalJavaScript));
        } catch (RejectedExecutionException e) {
            return failed("QuickJS executor unavailable");
        }

        try {
            return future.get(timeoutMs + FUTURE_TIMEOUT_GRACE_MS, TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            future.cancel(true);
            return timedOut("QuickJS execution timed out");
        } catch (InterruptedException e) {
            future.cancel(true);
            Thread.currentThread().interrupt();
            return failed("QuickJS execution interrupted");
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            return failed(cause != null ? nonBlankMessage(cause, "QuickJS execution failed")
                    : nonBlankMessage(e, "QuickJS execution failed"));
        } catch (Throwable e) {
            return failed(nonBlankMessage(e, "QuickJS execution failed"));
        }
    }

    private static EvaluationResult evaluateScriptOnCurrentThread(ScriptRuntime runtime,
            String scriptBody, String input, long timeoutMs, String globalJavaScript) {
        if (scriptBody == null) {
            return successNoCommit();
        }
        if (runtime == null) {
            return failed("QuickJS runtime unavailable");
        }
        if (timeoutMs <= 0L) {
            return failed("QuickJS timeout must be positive");
        }

        try {
            Object value = runtime.evaluate(wrapScript(scriptBody, input, globalJavaScript));
            if (value == null) {
                return successNoCommit();
            }
            return commit(String.valueOf(value));
        } catch (QuickJsTimedOutException e) {
            return timedOut(nonBlankMessage(e, "QuickJS execution timed out"));
        } catch (Throwable e) {
            return failed(nonBlankMessage(e, "QuickJS execution failed"));
        }
    }

    public static String wrapScript(String scriptBody) {
        return wrapScript(scriptBody, "");
    }

    public static String wrapScript(String scriptBody, String input) {
        return wrapScript(scriptBody, input, "");
    }

    public static String wrapScript(String scriptBody, String input, String globalJavaScript) {
        String body = scriptBody != null ? scriptBody : "";
        String global = globalJavaScript != null ? globalJavaScript : "";
        if (global.isBlank()) {
            return "(function(input){\n" + body + "\n})(" + jsonStringLiteral(input) + ")";
        }
        return "(function(){\n"
                + global
                + "\nreturn (function(input){\n"
                + body
                + "\n})(" + jsonStringLiteral(input) + ");\n})()";
    }

    public enum AutoInputMode {
        EMPTY,
        SELECTION,
        EXTRACTED_FULL,
        SURROUNDING
    }

    public static final class AutoInputCapture {
        public static final AutoInputCapture EMPTY_CAPTURE =
                new AutoInputCapture("", AutoInputMode.EMPTY, 0, 0);

        public final String text;
        public final AutoInputMode mode;
        public final int beforeLength;
        public final int afterLength;

        public AutoInputCapture(String text, AutoInputMode mode, int beforeLength,
                int afterLength) {
            this.text = text != null ? text : "";
            this.mode = mode != null ? mode : AutoInputMode.EMPTY;
            this.beforeLength = Math.max(0, beforeLength);
            this.afterLength = Math.max(0, afterLength);
        }
    }

    public static String selectedInputText(InputConnection inputConnection) {
        if (inputConnection == null) {
            return "";
        }
        try {
            CharSequence selectedText = inputConnection.getSelectedText(0);
            if (selectedText == null || selectedText.length() == 0) {
                return "";
            }
            return selectedText.toString();
        } catch (Throwable ignored) {
            return "";
        }
    }

    public static AutoInputCapture captureScriptInput(
            InputConnection inputConnection,
            boolean autoUseAllInput) {
        if (inputConnection == null) {
            return AutoInputCapture.EMPTY_CAPTURE;
        }
        String selected = selectedInputText(inputConnection);
        if (!selected.isEmpty()) {
            return new AutoInputCapture(selected, AutoInputMode.SELECTION, 0, 0);
        }
        if (!autoUseAllInput) {
            return AutoInputCapture.EMPTY_CAPTURE;
        }
        return captureAllTextIgnoreSelection(inputConnection);
    }

    static AutoInputCapture captureAllTextIgnoreSelection(InputConnection inputConnection) {
        if (inputConnection == null) {
            return AutoInputCapture.EMPTY_CAPTURE;
        }
        try {
            inputConnection.finishComposingText();
        } catch (Throwable ignored) {
        }
        try {
            ExtractedTextRequest request = new ExtractedTextRequest();
            request.hintMaxChars = MAX_AUTO_INPUT_CHARS;
            ExtractedText extracted = inputConnection.getExtractedText(request, 0);
            if (extracted != null
                    && extracted.text != null
                    && extracted.partialStartOffset < 0
                    && extracted.startOffset == 0) {
                String fullText = extracted.text.toString();
                if (fullText.isEmpty()) {
                    return AutoInputCapture.EMPTY_CAPTURE;
                }
                return new AutoInputCapture(fullText, AutoInputMode.EXTRACTED_FULL, 0, 0);
            }
        } catch (Throwable ignored) {
        }
        try {
            CharSequence beforeCs = inputConnection.getTextBeforeCursor(
                    MAX_AUTO_INPUT_SURROUNDING_CHARS, 0);
            CharSequence afterCs = inputConnection.getTextAfterCursor(
                    MAX_AUTO_INPUT_SURROUNDING_CHARS, 0);
            String before = beforeCs != null ? beforeCs.toString() : "";
            String after = afterCs != null ? afterCs.toString() : "";
            String combined = before + after;
            if (combined.isEmpty()) {
                return AutoInputCapture.EMPTY_CAPTURE;
            }
            return new AutoInputCapture(
                    combined,
                    AutoInputMode.SURROUNDING,
                    before.length(),
                    after.length());
        } catch (Throwable ignored) {
            return AutoInputCapture.EMPTY_CAPTURE;
        }
    }

    public static void commitScriptOutput(
            InputConnection inputConnection,
            String output,
            AutoInputCapture inputCapture,
            boolean hostMutatedEditor) {
        commitScriptOutputTrackingReplace(
                inputConnection, output, inputCapture, hostMutatedEditor);
    }

    static final class CommitOutcome {
        final boolean committed;
        final boolean fullReplaced;
        final GboardScriptUndoStack.PartialSnapshot partialSnapshot;

        CommitOutcome(
                boolean committed,
                boolean fullReplaced,
                GboardScriptUndoStack.PartialSnapshot partialSnapshot) {
            this.committed = committed;
            this.fullReplaced = fullReplaced;
            this.partialSnapshot = partialSnapshot;
        }
    }

    static boolean commitScriptOutputTrackingReplace(
            InputConnection inputConnection,
            String output,
            AutoInputCapture inputCapture,
            boolean hostMutatedEditor) {
        return commitScriptOutputDetailed(
                inputConnection, output, inputCapture, hostMutatedEditor).fullReplaced;
    }

    static CommitOutcome commitScriptOutputDetailed(
            InputConnection inputConnection,
            String output,
            AutoInputCapture inputCapture,
            boolean hostMutatedEditor) {
        if (inputConnection == null || output == null) {
            return new CommitOutcome(false, false, null);
        }
        if (inputCapture == null
                || hostMutatedEditor
                || inputCapture.mode == AutoInputMode.EMPTY
                || inputCapture.mode == AutoInputMode.SELECTION
                || inputCapture.text.isEmpty()) {
            GboardScriptUndoStack.PartialSnapshot snapshot = !hostMutatedEditor
                    ? GboardScriptUndoStack.capturePartialSnapshot(
                            inputConnection, selectedInputText(inputConnection))
                    : null;
            boolean ok = inputConnection.commitText(output, 1);
            return new CommitOutcome(ok, false, snapshot);
        }
        boolean batchStarted = false;
        try {
            inputConnection.beginBatchEdit();
            batchStarted = true;
            try {
                inputConnection.finishComposingText();
            } catch (Throwable ignored) {
            }
            if (inputCapture.mode == AutoInputMode.EXTRACTED_FULL) {
                ExtractedTextRequest request = new ExtractedTextRequest();
                request.hintMaxChars = MAX_AUTO_INPUT_CHARS;
                ExtractedText current = inputConnection.getExtractedText(request, 0);
                if (current != null
                        && current.text != null
                        && current.partialStartOffset < 0
                        && current.startOffset == 0
                        && current.text.toString().equals(inputCapture.text)
                        && inputConnection.setSelection(0, current.text.length())) {
                    boolean ok = inputConnection.commitText(output, 1);
                    return new CommitOutcome(ok, ok, null);
                }
                GboardScriptUndoStack.PartialSnapshot fallbackSnapshot =
                        GboardScriptUndoStack.capturePartialSnapshot(
                                inputConnection, selectedInputText(inputConnection));
                boolean ok = inputConnection.commitText(output, 1);
                return new CommitOutcome(ok, false, fallbackSnapshot);
            }
            if (inputCapture.mode == AutoInputMode.SURROUNDING) {
                CharSequence curBefore = inputCapture.beforeLength > 0
                        ? inputConnection.getTextBeforeCursor(inputCapture.beforeLength, 0) : "";
                CharSequence curAfter = inputCapture.afterLength > 0
                        ? inputConnection.getTextAfterCursor(inputCapture.afterLength, 0) : "";
                String curCombined = (curBefore != null ? curBefore.toString() : "")
                        + (curAfter != null ? curAfter.toString() : "");
                if (curCombined.equals(inputCapture.text)) {
                    inputConnection.deleteSurroundingText(
                            inputCapture.beforeLength, inputCapture.afterLength);
                    boolean ok = inputConnection.commitText(output, 1);
                    return new CommitOutcome(ok, ok, null);
                }
                GboardScriptUndoStack.PartialSnapshot fallbackSnapshot =
                        GboardScriptUndoStack.capturePartialSnapshot(
                                inputConnection, selectedInputText(inputConnection));
                boolean ok = inputConnection.commitText(output, 1);
                return new CommitOutcome(ok, false, fallbackSnapshot);
            }
            GboardScriptUndoStack.PartialSnapshot fallbackSnapshot =
                    GboardScriptUndoStack.capturePartialSnapshot(
                            inputConnection, selectedInputText(inputConnection));
            boolean ok = inputConnection.commitText(output, 1);
            return new CommitOutcome(ok, false, fallbackSnapshot);
        } finally {
            if (batchStarted) {
                try {
                    inputConnection.endBatchEdit();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    public static Object valueFromNativeResult(QuickJsNgBridge.NativeEvalResult result) {
        if (result == null) {
            throw new RuntimeException("QuickJS native bridge returned null");
        }
        if (result.timedOut) {
            String error = result.errorString();
            throw new QuickJsTimedOutException(error != null
                    ? error : "QuickJS execution timed out");
        }
        if (!result.success) {
            String error = result.errorString();
            throw new RuntimeException(error != null ? error : "QuickJS evaluation failed");
        }
        return result.valueString();
    }

    public static final class QuickJsNgScriptRuntime implements ScriptRuntime {
        private final long timeoutMs;
        private final GboardTopRowSwipeSettings.JavaScriptRuntimeLimits javaScriptRuntimeLimits;
        private final QuickJsNgBridge.HostEnvironment hostEnvironment;
        private final Runnable onAfterEvaluate;

        public QuickJsNgScriptRuntime(long timeoutMs) {
            this(timeoutMs, GboardTopRowSwipeSettings.defaultJavaScriptRuntimeLimits(), null, null);
        }

        public QuickJsNgScriptRuntime(long timeoutMs,
                GboardTopRowSwipeSettings.JavaScriptRuntimeLimits javaScriptRuntimeLimits) {
            this(timeoutMs, javaScriptRuntimeLimits, null, null);
        }

        public QuickJsNgScriptRuntime(long timeoutMs,
                GboardTopRowSwipeSettings.JavaScriptRuntimeLimits javaScriptRuntimeLimits,
                QuickJsNgBridge.HostEnvironment hostEnvironment,
                Runnable onAfterEvaluate) {
            this.timeoutMs = timeoutMs;
            this.javaScriptRuntimeLimits = javaScriptRuntimeLimits != null
                    ? javaScriptRuntimeLimits
                    : GboardTopRowSwipeSettings.defaultJavaScriptRuntimeLimits();
            this.hostEnvironment = hostEnvironment;
            this.onAfterEvaluate = onAfterEvaluate;
        }

        @Override
        public Object evaluate(String wrappedScript) {
            QuickJsNgBridge.NativeEvalResult result = QuickJsNgBridge.nativeEvaluate(
                    wrappedScript,
                    timeoutMs,
                    javaScriptRuntimeLimits.memoryLimitBytes,
                    javaScriptRuntimeLimits.maxStackBytes,
                    javaScriptRuntimeLimits.responseBodyLimitBytes,
                    hostEnvironment);
            if (result != null && !result.timedOut && onAfterEvaluate != null) {
                try {
                    onAfterEvaluate.run();
                } catch (Throwable ignored) {
                }
            }
            return valueFromNativeResult(result);
        }
    }

    public static boolean consumePanelScript(
            Context context,
            InputMethodService inputMethodService,
            QuickJsSlotConfig config) {
        QuickJsSlotKey slotKey = null;
        try {
            if (config == null) {
                return false;
            }
            if (config.timeoutMs <= 0) {
                logWarningSafely("QuickJS slot has non-positive timeout: " + config.timeoutMs, null);
                showOverwriteToast(context, TOAST_FAILED);
                return true;
            }
            if (inputMethodService == null) {
                logWarningSafely("InputMethodService unavailable for QuickJS slot", null);
                showOverwriteToast(context, TOAST_FAILED);
                return true;
            }

            slotKey = new QuickJsSlotKey(config.rowIndex);
            if (!tryBeginSlotRun(slotKey)) {
                slotKey = null;
                showOverwriteToast(context, TOAST_ALREADY_RUNNING);
                return true;
            }

            InputConnection launchInputConnection =
                    inputMethodService.getCurrentInputConnection();
            AutoInputCapture inputCapture = captureScriptInput(
                    launchInputConnection, config.autoUseAllInput);
            GboardScriptUndoStack.PartialSnapshot partialUndoSnapshot =
                    GboardScriptUndoStack.capturePartialSnapshot(
                            launchInputConnection,
                            inputCapture.mode == AutoInputMode.SELECTION ? inputCapture.text : "");
            String preRunFullText = partialUndoSnapshot.fullTextBefore != null
                    ? partialUndoSnapshot.fullTextBefore
                    : GboardScriptUndoStack.captureFullTextForUndo(launchInputConnection);
            Context lookupContext = context != null ? context : inputMethodService;
            GboardTopRowSwipeSettings.JavaScriptRuntimeLimits javaScriptRuntimeLimits =
                    GboardTopRowSwipeSettings.readJavaScriptRuntimeLimits(lookupContext);
            String globalJavaScript =
                    GboardTopRowSwipeSettings.readGlobalJavaScript(lookupContext);

            executeSlotScript(inputMethodService, launchInputConnection, slotKey,
                    config, inputCapture, partialUndoSnapshot, preRunFullText,
                    globalJavaScript, javaScriptRuntimeLimits);
            return true;
        } catch (Throwable failure) {
            // A launch that fails before the run takes ownership must not leave the slot busy.
            finishSlotRun(slotKey);
            logWarningSafely("QuickJS slot launch failed", failure);
            try {
                showOverwriteToast(context != null ? context : inputMethodService, TOAST_FAILED);
            } catch (Throwable ignored) {
            }
            return true;
        }
    }

    public static void resetRuntimeStateForTests() {
        synchronized (EXECUTOR_LOCK) {
            quickJsExecutor.shutdownNow();
            quickJsTimeoutExecutor.shutdownNow();
            quickJsExecutor = newExecutor();
            quickJsTimeoutExecutor = newTimeoutExecutor();
        }
        RUNNING_SLOT_KEYS.clear();
        synchronized (TOAST_LOCK) {
            if (currentToastHandle != null) {
                currentToastHandle.cancel();
            }
            currentToastHandle = null;
        }
    }

    public static boolean tryBeginSlotRunForTests(QuickJsSlotKey slotKey) {
        return tryBeginSlotRun(slotKey);
    }

    public static void finishSlotRunForTests(QuickJsSlotKey slotKey) {
        finishSlotRun(slotKey);
    }

    public static void executeSlotScriptForTests(ScriptRuntime runtime,
            QuickJsSlotKey slotKey,
            QuickJsSlotConfig config,
            String input) {
        executeSlotScript(null, null, slotKey, config,
                new AutoInputCapture(input, AutoInputMode.SELECTION, 0, 0),
                null, null, "", runtime, null);
    }

    private static void executeSlotScript(
            InputMethodService inputMethodService,
            InputConnection launchInputConnection,
            QuickJsSlotKey slotKey,
            QuickJsSlotConfig config,
            AutoInputCapture inputCapture,
            GboardScriptUndoStack.PartialSnapshot partialUndoSnapshot,
            String preRunFullText,
            String globalJavaScript,
            GboardTopRowSwipeSettings.JavaScriptRuntimeLimits javaScriptRuntimeLimits) {
        long timeoutMs = config != null ? config.timeoutMs : DEFAULT_TIMEOUT_MS;
        ImeHostEnvironment hostEnvironment = new ImeHostEnvironment(
                inputMethodService,
                launchInputConnection,
                timeoutMs,
                javaScriptRuntimeLimits != null
                        ? javaScriptRuntimeLimits.storageLimitBytes
                        : GboardTopRowSwipeSettings.DEFAULT_STORAGE_LIMIT_BYTES);
        executeSlotScript(inputMethodService, launchInputConnection, slotKey,
                config, inputCapture, partialUndoSnapshot, preRunFullText, globalJavaScript,
                new QuickJsNgScriptRuntime(
                        timeoutMs,
                        javaScriptRuntimeLimits,
                        hostEnvironment,
                        hostEnvironment::persistStorageIfDirty),
                hostEnvironment);
    }

    private static final class ImeHostEnvironment implements QuickJsNgBridge.HostEnvironment {
        private final InputMethodService imeService;
        private final InputConnection launchConnection;
        private final long timeoutMs;
        private final int defaultStorageLimitBytes;
        private final AtomicBoolean editorMutated = new AtomicBoolean(false);
        private final AtomicBoolean customToastShown = new AtomicBoolean(false);
        private volatile GboardTopRowSwipeStorage.Session storageSession;

        ImeHostEnvironment(InputMethodService imeService,
                InputConnection launchConnection,
                long timeoutMs,
                int defaultStorageLimitBytes) {
            this.imeService = imeService;
            this.launchConnection = launchConnection;
            this.timeoutMs = timeoutMs;
            this.defaultStorageLimitBytes = defaultStorageLimitBytes;
        }

        boolean wasEditorMutated() {
            return editorMutated.get();
        }

        boolean wasCustomToastShown() {
            return customToastShown.get();
        }

        @Override
        public String getClipboard() {
            return runOnMainThreadSync(timeoutMs, () -> {
                if (imeService == null) {
                    throw new IllegalStateException("Clipboard host unavailable");
                }
                ClipboardManager manager = imeService.getSystemService(ClipboardManager.class);
                if (manager == null) {
                    throw new IllegalStateException("ClipboardManager unavailable");
                }
                ClipData clip = manager.getPrimaryClip();
                if (clip == null || clip.getItemCount() == 0) {
                    return "";
                }
                CharSequence text = clip.getItemAt(0).coerceToText(imeService);
                return text != null ? text.toString() : "";
            });
        }

        @Override
        public boolean setClipboard(String text) {
            return runOnMainThreadSync(timeoutMs, () -> {
                if (imeService == null) {
                    throw new IllegalStateException("Clipboard host unavailable");
                }
                ClipboardManager manager = imeService.getSystemService(ClipboardManager.class);
                if (manager == null) {
                    throw new IllegalStateException("ClipboardManager unavailable");
                }
                manager.setPrimaryClip(ClipData.newPlainText(
                        "Gboard", text != null ? text : ""));
                return Boolean.TRUE;
            }).booleanValue();
        }

        @Override
        public String getTextBeforeCursor(int maxChars) {
            return runOnMainThreadSync(timeoutMs, () -> {
                InputConnection ic = requireActiveConnection();
                CharSequence value = ic.getTextBeforeCursor(maxChars, 0);
                return value != null ? value.toString() : "";
            });
        }

        @Override
        public String getTextAfterCursor(int maxChars) {
            return runOnMainThreadSync(timeoutMs, () -> {
                InputConnection ic = requireActiveConnection();
                CharSequence value = ic.getTextAfterCursor(maxChars, 0);
                return value != null ? value.toString() : "";
            });
        }

        @Override
        public boolean deleteBeforeCursor(int count) {
            return runOnMainThreadSync(timeoutMs, () -> {
                InputConnection ic = requireActiveConnection();
                boolean ok = count == 0 || ic.deleteSurroundingText(count, 0);
                if (ok && count > 0) {
                    editorMutated.set(true);
                }
                return Boolean.valueOf(ok);
            }).booleanValue();
        }

        @Override
        public boolean deleteAfterCursor(int count) {
            return runOnMainThreadSync(timeoutMs, () -> {
                InputConnection ic = requireActiveConnection();
                boolean ok = count == 0 || ic.deleteSurroundingText(0, count);
                if (ok && count > 0) {
                    editorMutated.set(true);
                }
                return Boolean.valueOf(ok);
            }).booleanValue();
        }

        @Override
        public boolean moveCursor(int offset) {
            return runOnMainThreadSync(timeoutMs, () -> {
                InputConnection ic = requireActiveConnection();
                if (offset == 0) {
                    return Boolean.TRUE;
                }
                ExtractedText extracted = ic.getExtractedText(new ExtractedTextRequest(), 0);
                if (extracted != null && extracted.text != null && extracted.selectionEnd >= 0) {
                    int target = Math.max(0,
                            Math.min(extracted.text.length(), extracted.selectionEnd + offset));
                    return Boolean.valueOf(ic.setSelection(target, target));
                }
                int keyCode = offset < 0 ? KeyEvent.KEYCODE_DPAD_LEFT : KeyEvent.KEYCODE_DPAD_RIGHT;
                int steps = Math.min(Math.abs(offset), 256);
                for (int i = 0; i < steps; i++) {
                    ic.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, keyCode));
                    ic.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, keyCode));
                }
                return Boolean.TRUE;
            }).booleanValue();
        }

        @Override
        public boolean commitText(String text) {
            return runOnMainThreadSync(timeoutMs, () -> {
                InputConnection ic = requireActiveConnection();
                boolean ok = ic.commitText(text != null ? text : "", 1);
                if (ok) {
                    editorMutated.set(true);
                }
                return Boolean.valueOf(ok);
            }).booleanValue();
        }

        @Override
        public String storageGet(String key) {
            return ensureStorageSession().get(key);
        }

        @Override
        public void storageSet(String key, String value) {
            ensureStorageSession().set(key, value);
        }

        @Override
        public boolean storageRemove(String key) {
            return ensureStorageSession().remove(key);
        }

        @Override
        public void storageClear() {
            ensureStorageSession().clear();
        }

        @Override
        public String[] storageKeys() {
            return ensureStorageSession().keys();
        }

        @Override
        public int[] storageInfo() {
            GboardTopRowSwipeStorage.Session session = ensureStorageSession();
            return new int[] {session.usedBytes(), session.limitBytes(), session.count()};
        }

        @Override
        public boolean showToast(String message) {
            if (imeService == null) {
                return false;
            }
            String text = message != null ? message.trim() : "";
            if (text.isEmpty()) {
                return false;
            }
            customToastShown.set(true);
            showOverwriteToast(imeService, text);
            return true;
        }

        @Override
        public String getEditorInfoJson() {
            return runOnMainThreadSync(timeoutMs, () -> {
                EditorInfo info = imeService != null
                        ? imeService.getCurrentInputEditorInfo() : null;
                if (info == null) {
                    return QuickJsNgBridge.serializeEditorInfoJson("", 0, 0, false, false, "");
                }
                int inputType = info.inputType;
                int inputClass = inputType & InputType.TYPE_MASK_CLASS;
                int variation = inputType & InputType.TYPE_MASK_VARIATION;
                boolean isPassword = (inputClass == InputType.TYPE_CLASS_TEXT
                        && (variation == InputType.TYPE_TEXT_VARIATION_PASSWORD
                                || variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                                || variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD))
                        || (inputClass == InputType.TYPE_CLASS_NUMBER
                                && variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD);
                boolean isMultiLine = (inputType & InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0;
                String pkg = info.packageName != null ? info.packageName : "";
                String hint = info.hintText != null ? info.hintText.toString() : "";
                return QuickJsNgBridge.serializeEditorInfoJson(
                        pkg, inputType, info.imeOptions, isPassword, isMultiLine, hint);
            });
        }

        @Override
        public String getAllText() {
            return runOnMainThreadSync(timeoutMs, () -> {
                InputConnection ic = requireActiveConnection();
                AutoInputCapture captured = captureAllTextIgnoreSelection(ic);
                return captured.text;
            });
        }

        @Override
        public boolean replaceAllText(String text) {
            return runOnMainThreadSync(timeoutMs, () -> {
                InputConnection ic = requireActiveConnection();
                String safe = text != null ? text : "";
                AutoInputCapture captured = captureAllTextIgnoreSelection(ic);
                if (captured.mode == AutoInputMode.EMPTY) {
                    boolean ok = ic.commitText(safe, 1);
                    if (ok) {
                        editorMutated.set(true);
                    }
                    return Boolean.valueOf(ok);
                }
                commitScriptOutput(ic, safe, captured, false);
                editorMutated.set(true);
                return Boolean.TRUE;
            }).booleanValue();
        }

        @Override
        public boolean performEditorAction(int actionId) {
            return runOnMainThreadSync(timeoutMs, () -> {
                InputConnection ic = requireActiveConnection();
                int effectiveAction = actionId;
                if (effectiveAction < 0) {
                    EditorInfo info = imeService != null
                            ? imeService.getCurrentInputEditorInfo() : null;
                    int imeAction = info != null
                            ? (info.imeOptions & EditorInfo.IME_MASK_ACTION)
                            : EditorInfo.IME_ACTION_NONE;
                    if (imeAction == EditorInfo.IME_ACTION_NONE
                            || imeAction == EditorInfo.IME_ACTION_UNSPECIFIED) {
                        effectiveAction = EditorInfo.IME_ACTION_DONE;
                    } else {
                        effectiveAction = imeAction;
                    }
                }
                boolean ok = ic.performEditorAction(effectiveAction);
                if (ok) {
                    editorMutated.set(true);
                }
                return Boolean.valueOf(ok);
            }).booleanValue();
        }

        @Override
        public boolean selectAll() {
            return runOnMainThreadSync(timeoutMs, () -> {
                InputConnection ic = requireActiveConnection();
                if (ic.performContextMenuAction(android.R.id.selectAll)) {
                    return Boolean.TRUE;
                }
                ExtractedTextRequest request = new ExtractedTextRequest();
                request.hintMaxChars = MAX_AUTO_INPUT_CHARS;
                ExtractedText extracted = ic.getExtractedText(request, 0);
                if (extracted != null && extracted.text != null && extracted.partialStartOffset < 0) {
                    return Boolean.valueOf(ic.setSelection(0, extracted.text.length()));
                }
                return Boolean.FALSE;
            }).booleanValue();
        }

        @Override
        public boolean openUrl(String url) {
            return runOnMainThreadSync(timeoutMs, () -> {
                if (imeService == null) {
                    throw new IllegalStateException("openUrl host unavailable");
                }
                QuickJsNgBridge.validateExternalUrl(url);
                Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url.trim()));
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                imeService.startActivity(intent);
                return Boolean.TRUE;
            }).booleanValue();
        }

        void persistStorageIfDirty() {
            GboardTopRowSwipeStorage.Session session = storageSession;
            if (session == null || !session.isDirty() || imeService == null) {
                return;
            }
            try {
                GboardTopRowSwipeSettings.writeJavaScriptStorageJson(imeService, session.toJson());
            } catch (Throwable ignored) {
            }
        }

        private GboardTopRowSwipeStorage.Session ensureStorageSession() {
            GboardTopRowSwipeStorage.Session current = storageSession;
            if (current != null) {
                return current;
            }
            synchronized (this) {
                current = storageSession;
                if (current != null) {
                    return current;
                }
                String json = "{}";
                int limitBytes = defaultStorageLimitBytes;
                if (imeService != null) {
                    try {
                        json = GboardTopRowSwipeSettings.readJavaScriptStorageJson(imeService);
                        limitBytes = GboardTopRowSwipeSettings
                                .readJavaScriptRuntimeLimits(imeService).storageLimitBytes;
                    } catch (Throwable ignored) {
                    }
                }
                current = new GboardTopRowSwipeStorage.Session(json, limitBytes);
                storageSession = current;
                return current;
            }
        }

        private InputConnection requireActiveConnection() {
            InputConnection current = imeService != null
                    ? imeService.getCurrentInputConnection() : null;
            InputConnection verified = commitConnectionForResult(launchConnection, current);
            if (verified == null) {
                throw new IllegalStateException("InputConnection unavailable or changed");
            }
            return verified;
        }
    }

    private static <T> T runOnMainThreadSync(long timeoutMs, Callable<T> task) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            try {
                return task.call();
            } catch (RuntimeException exception) {
                throw exception;
            } catch (Throwable throwable) {
                throw new IllegalStateException(throwable.getMessage(), throwable);
            }
        }
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<T> resultRef = new AtomicReference<>();
        AtomicReference<Throwable> errorRef = new AtomicReference<>();
        new Handler(Looper.getMainLooper()).post(() -> {
            try {
                resultRef.set(task.call());
            } catch (Throwable throwable) {
                errorRef.set(throwable);
            } finally {
                latch.countDown();
            }
        });
        long waitMs = Math.max(250L, Math.min(timeoutMs, 3_000L));
        try {
            if (!latch.await(waitMs, TimeUnit.MILLISECONDS)) {
                throw new IllegalStateException("Host UI call timed out");
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Host UI call interrupted", interrupted);
        }
        Throwable failure = errorRef.get();
        if (failure != null) {
            if (failure instanceof RuntimeException runtimeException) {
                throw runtimeException;
            }
            throw new IllegalStateException(failure.getMessage(), failure);
        }
        return resultRef.get();
    }

    private static void executeSlotScript(
            InputMethodService inputMethodService,
            InputConnection launchInputConnection,
            QuickJsSlotKey slotKey,
            QuickJsSlotConfig config,
            AutoInputCapture inputCapture,
            GboardScriptUndoStack.PartialSnapshot partialUndoSnapshot,
            String preRunFullText,
            String globalJavaScript,
            ScriptRuntime runtime,
            ImeHostEnvironment hostEnvironment) {
        AutoInputCapture safeCapture = inputCapture != null
                ? inputCapture : AutoInputCapture.EMPTY_CAPTURE;
        String input = safeCapture.text;
        showOverwriteToast(inputMethodService, TOAST_RUNNING);
        if (config == null) {
            finishSlotScript(inputMethodService, launchInputConnection, slotKey,
                    failed("QuickJS slot config unavailable"), safeCapture,
                    partialUndoSnapshot, preRunFullText, hostEnvironment);
            return;
        }
        if (runtime == null) {
            finishSlotScript(inputMethodService, launchInputConnection, slotKey,
                    failed("QuickJS runtime unavailable"), safeCapture,
                    partialUndoSnapshot, preRunFullText, hostEnvironment);
            return;
        }
        if (config.timeoutMs <= 0) {
            finishSlotScript(inputMethodService, launchInputConnection, slotKey,
                    failed("QuickJS timeout must be positive"), safeCapture,
                    partialUndoSnapshot, preRunFullText, hostEnvironment);
            return;
        }

        AtomicBoolean completed = new AtomicBoolean(false);
        AtomicReference<Future<?>> workerFutureRef = new AtomicReference<>();
        AtomicReference<ScheduledFuture<?>> timeoutFutureRef = new AtomicReference<>();
        try {
            Future<?> workerFuture = executor().submit(() -> {
                EvaluationResult result = evaluateScriptOnCurrentThread(
                        runtime,
                        config.scriptSource,
                        input,
                        config.timeoutMs,
                        globalJavaScript);
                ScheduledFuture<?> timeoutFuture = timeoutFutureRef.get();
                if (timeoutFuture != null) {
                    timeoutFuture.cancel(false);
                }
                completeSlotScript(inputMethodService, launchInputConnection,
                        slotKey, result, safeCapture, partialUndoSnapshot, preRunFullText,
                        hostEnvironment, completed);
            });
            workerFutureRef.set(workerFuture);
        } catch (RejectedExecutionException e) {
            finishSlotScript(inputMethodService, launchInputConnection, slotKey,
                    failed("QuickJS executor unavailable"), safeCapture,
                    partialUndoSnapshot, preRunFullText, hostEnvironment);
            return;
        } catch (Throwable e) {
            finishSlotScript(inputMethodService, launchInputConnection, slotKey,
                    failed(nonBlankMessage(e, "QuickJS execution failed")),
                    safeCapture, partialUndoSnapshot, preRunFullText, hostEnvironment);
            return;
        }

        long timeoutDelayMs = config.timeoutMs + FUTURE_TIMEOUT_GRACE_MS;
        try {
            ScheduledFuture<?> timeoutFuture = timeoutExecutor().schedule(() -> {
                if (completed.compareAndSet(false, true)) {
                    cancelFuture(workerFutureRef.get());
                    if (!postToMainThread(() -> finishSlotScript(
                            inputMethodService,
                            launchInputConnection,
                            slotKey,
                            timedOut("QuickJS execution timed out"),
                            safeCapture,
                            partialUndoSnapshot,
                            preRunFullText,
                            hostEnvironment))) {
                        finishSlotRun(slotKey);
                    }
                }
            }, timeoutDelayMs, TimeUnit.MILLISECONDS);
            timeoutFutureRef.set(timeoutFuture);
            if (completed.get()) {
                timeoutFuture.cancel(false);
            }
        } catch (RejectedExecutionException e) {
            if (completed.compareAndSet(false, true)) {
                cancelFuture(workerFutureRef.get());
                finishSlotScript(inputMethodService, launchInputConnection, slotKey,
                        failed(nonBlankMessage(e, "QuickJS timeout guard unavailable")),
                        safeCapture, partialUndoSnapshot, preRunFullText, hostEnvironment);
            }
        } catch (Throwable e) {
            if (completed.compareAndSet(false, true)) {
                cancelFuture(workerFutureRef.get());
                finishSlotScript(inputMethodService, launchInputConnection, slotKey,
                        failed(nonBlankMessage(e, "QuickJS timeout guard failed")),
                        safeCapture, partialUndoSnapshot, preRunFullText, hostEnvironment);
            }
        }
    }

    private static void cancelFuture(Future<?> future) {
        if (future != null) {
            future.cancel(true);
        }
    }

    private static void completeSlotScript(
            InputMethodService inputMethodService,
            InputConnection launchInputConnection,
            QuickJsSlotKey slotKey,
            EvaluationResult result,
            AutoInputCapture inputCapture,
            GboardScriptUndoStack.PartialSnapshot partialUndoSnapshot,
            String preRunFullText,
            ImeHostEnvironment hostEnvironment,
            AtomicBoolean completed) {
        if (completed.compareAndSet(false, true)) {
            if (!postToMainThread(() -> finishSlotScript(
                    inputMethodService,
                    launchInputConnection,
                    slotKey,
                    result,
                    inputCapture,
                    partialUndoSnapshot,
                    preRunFullText,
                    hostEnvironment))) {
                finishSlotRun(slotKey);
            }
        }
    }

    private static void finishSlotScript(
            InputMethodService inputMethodService,
            InputConnection launchInputConnection,
            QuickJsSlotKey slotKey,
            EvaluationResult result,
            AutoInputCapture inputCapture,
            GboardScriptUndoStack.PartialSnapshot partialUndoSnapshot,
            String preRunFullText,
            ImeHostEnvironment hostEnvironment) {
        try {
            EvaluationResult safeResult = result != null
                    ? result : failed("QuickJS execution returned no result");
            boolean commitFailed = false;
            boolean mutatedByHost = hostEnvironment != null
                    && hostEnvironment.wasEditorMutated();
            boolean fullReplaced = false;
            InputConnection committedConnection = null;
            GboardScriptUndoStack.PartialSnapshot effectivePartialSnapshot = partialUndoSnapshot;
            if (safeResult.shouldCommit && safeResult.committedText != null) {
                InputConnection currentInputConnection = inputMethodService != null
                        ? inputMethodService.getCurrentInputConnection() : null;
                InputConnection inputConnection = commitConnectionForResult(
                        launchInputConnection,
                        currentInputConnection);
                if (inputConnection == null) {
                    commitFailed = true;
                    logWarningSafely(commitConnectionUnavailableMessage(
                                launchInputConnection,
                                currentInputConnection), null);
                } else {
                    try {
                        CommitOutcome outcome = commitScriptOutputDetailed(
                                inputConnection,
                                safeResult.committedText,
                                inputCapture,
                                mutatedByHost);
                        if (!outcome.committed) {
                            commitFailed = true;
                        } else {
                            fullReplaced = outcome.fullReplaced;
                            if (outcome.partialSnapshot != null) {
                                effectivePartialSnapshot = outcome.partialSnapshot;
                            }
                            committedConnection = inputConnection;
                        }
                    } catch (Throwable throwable) {
                        commitFailed = true;
                        logWarningSafely(
                                    "Failed to commit QuickJS top-row slot result",
                                    throwable);
                    }
                }
            }

            boolean succeeded = !commitFailed
                    && safeResult.success
                    && !safeResult.timedOut
                    && safeResult.errorMessage == null;
            if (succeeded && inputMethodService != null) {
                try {
                    if (mutatedByHost) {
                        InputConnection activeConnection = commitConnectionForResult(
                                launchInputConnection,
                                inputMethodService.getCurrentInputConnection());
                        if (activeConnection != null && preRunFullText != null) {
                            String postRunFullText =
                                    GboardScriptUndoStack.captureFullTextForUndo(activeConnection);
                            if (postRunFullText != null) {
                                GboardScriptUndoStack.recordFullReplace(
                                        inputMethodService, preRunFullText, postRunFullText);
                            }
                        }
                    } else if (committedConnection != null && safeResult.committedText != null) {
                        if (fullReplaced && inputCapture != null) {
                            GboardScriptUndoStack.recordFullReplace(
                                    inputMethodService,
                                    inputCapture.text,
                                    safeResult.committedText);
                        } else if (effectivePartialSnapshot != null) {
                            String actualFullAfter =
                                    effectivePartialSnapshot.fullTextBefore != null
                                            && effectivePartialSnapshot.startOffset < 0
                                            ? GboardScriptUndoStack.captureFullTextForUndo(
                                                    committedConnection)
                                            : null;
                            GboardScriptUndoStack.recordPartialReplace(
                                    inputMethodService,
                                    effectivePartialSnapshot,
                                    safeResult.committedText,
                                    actualFullAfter);
                        }
                    }
                } catch (Throwable failure) {
                    logWarningSafely("Failed to record QuickJS script undo entry", failure);
                }
            }

            if (safeResult.timedOut) {
                logWarningSafely("QuickJS top-row slot timed out: "
                            + safeResult.errorMessage, null);
            } else if (!safeResult.success || safeResult.errorMessage != null) {
                logWarningSafely("QuickJS top-row slot execution failed: "
                            + safeResult.errorMessage, null);
            }
            boolean suppressSuccessToast = !commitFailed
                    && safeResult.success
                    && !safeResult.timedOut
                    && safeResult.errorMessage == null
                    && hostEnvironment != null
                    && hostEnvironment.wasCustomToastShown();
            if (!suppressSuccessToast) {
                showOverwriteToast(inputMethodService,
                        completionToastMessage(safeResult, commitFailed));
            }
        } catch (Throwable failure) {
            logWarningSafely("QuickJS slot completion failed", failure);
        } finally {
            finishSlotRun(slotKey);
        }
    }

    public static String completionToastMessage(EvaluationResult result, boolean commitFailed) {
        if (commitFailed) {
            return TOAST_FAILED;
        }
        EvaluationResult safeResult = result != null
                ? result : failed("QuickJS execution returned no result");
        if (safeResult.timedOut) {
            return TOAST_TIMED_OUT;
        }
        if (!safeResult.success || safeResult.errorMessage != null) {
            return TOAST_FAILED;
        }
        return TOAST_FINISHED;
    }

    public static InputConnection commitConnectionForResult(
            InputConnection launchInputConnection,
            InputConnection currentInputConnection) {
        if (launchInputConnection == null || currentInputConnection == null
                || launchInputConnection != currentInputConnection) {
            return null;
        }
        return launchInputConnection;
    }

    private static String commitConnectionUnavailableMessage(
            InputConnection launchInputConnection,
            InputConnection currentInputConnection) {
        if (launchInputConnection == null || currentInputConnection == null) {
            return "InputConnection unavailable for QuickJS top-row slot";
        }
        return "InputConnection changed before QuickJS top-row slot finished";
    }

    private static boolean tryBeginSlotRun(QuickJsSlotKey slotKey) {
        return slotKey != null
                && RUNNING_SLOT_KEYS.putIfAbsent(slotKey, Boolean.TRUE) == null;
    }

    private static void finishSlotRun(QuickJsSlotKey slotKey) {
        if (slotKey != null) {
            RUNNING_SLOT_KEYS.remove(slotKey);
        }
    }

    private static EvaluationResult commit(String committedText) {
        return new EvaluationResult(true, false, true, committedText, null);
    }

    private static EvaluationResult successNoCommit() {
        return new EvaluationResult(true, false, false, null, null);
    }

    private static EvaluationResult failed(String errorMessage) {
        return new EvaluationResult(false, false, false, null, errorMessage);
    }

    private static EvaluationResult timedOut(String errorMessage) {
        return new EvaluationResult(false, true, false, null, errorMessage);
    }

    private static ExecutorService executor() {
        synchronized (EXECUTOR_LOCK) {
            if (quickJsExecutor.isShutdown() || quickJsExecutor.isTerminated()) {
                quickJsExecutor = newExecutor();
            }
            return quickJsExecutor;
        }
    }

    private static ScheduledExecutorService timeoutExecutor() {
        synchronized (EXECUTOR_LOCK) {
            if (quickJsTimeoutExecutor.isShutdown()
                    || quickJsTimeoutExecutor.isTerminated()) {
                quickJsTimeoutExecutor = newTimeoutExecutor();
            }
            return quickJsTimeoutExecutor;
        }
    }

    private static ExecutorService newExecutor() {
        ThreadFactory factory = runnable -> {
            Thread thread = new Thread(runnable,
                    "gboardpatches-quickjs-" + THREAD_COUNT.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        };
        ThreadPoolExecutor executor = new ThreadPoolExecutor(
                0,
                QUICK_JS_EXECUTOR_MAX_THREADS,
                QUICK_JS_EXECUTOR_KEEP_ALIVE_SECONDS,
                TimeUnit.SECONDS,
                new SynchronousQueue<Runnable>(),
                factory,
                new ThreadPoolExecutor.AbortPolicy());
        executor.allowCoreThreadTimeOut(true);
        return executor;
    }

    private static ScheduledExecutorService newTimeoutExecutor() {
        ThreadFactory factory = runnable -> {
            Thread thread = new Thread(runnable,
                    "gboardpatches-quickjs-timeout-" + THREAD_COUNT.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        };
        java.util.concurrent.ScheduledThreadPoolExecutor executor =
                new java.util.concurrent.ScheduledThreadPoolExecutor(1, factory);
        executor.setRemoveOnCancelPolicy(true);
        executor.setKeepAliveTime(QUICK_JS_EXECUTOR_KEEP_ALIVE_SECONDS, TimeUnit.SECONDS);
        executor.allowCoreThreadTimeOut(true);
        return executor;
    }

    private static String nonBlankMessage(Throwable throwable, String fallback) {
        if (throwable == null || throwable.getMessage() == null
                || throwable.getMessage().isBlank()) {
            return fallback;
        }
        return throwable.getMessage();
    }

    private static String jsonStringLiteral(String value) {
        String safeValue = value != null ? value : "";
        StringBuilder builder = new StringBuilder(safeValue.length() + 2);
        builder.append('"');
        for (int index = 0; index < safeValue.length(); index++) {
            char ch = safeValue.charAt(index);
            switch (ch) {
                case '"' -> builder.append("\\\"");
                case '\\' -> builder.append("\\\\");
                case '\b' -> builder.append("\\b");
                case '\f' -> builder.append("\\f");
                case '\n' -> builder.append("\\n");
                case '\r' -> builder.append("\\r");
                case '\t' -> builder.append("\\t");
                default -> {
                    if (ch < 0x20 || ch == '\u2028' || ch == '\u2029') {
                        appendUnicodeEscape(builder, ch);
                    } else {
                        builder.append(ch);
                    }
                }
            }
        }
        builder.append('"');
        return builder.toString();
    }

    private static void appendUnicodeEscape(StringBuilder builder, char ch) {
        builder.append("\\u");
        String hex = Integer.toHexString(ch);
        for (int index = hex.length(); index < 4; index++) {
            builder.append('0');
        }
        builder.append(hex);
    }

    private static void showOverwriteToast(Context context, String message) {
        if (context == null || message == null) {
            return;
        }
        postToMainThread(() -> showOverwriteToastNow(new AndroidToastPresenter(),
                context,
                message));
    }

    public static void showOverwriteToastForTests(ToastPresenter presenter, String message) {
        showOverwriteToastNow(presenter, null, message);
    }

    private static void showOverwriteToastNow(ToastPresenter presenter, Object context,
            String message) {
        if (presenter == null || message == null) {
            return;
        }
        synchronized (TOAST_LOCK) {
            if (currentToastHandle != null) {
                try {
                    currentToastHandle.cancel();
                } catch (Throwable ignored) {
                }
                currentToastHandle = null;
            }
            try {
                currentToastHandle = presenter.make(context, message);
                if (currentToastHandle != null) {
                    currentToastHandle.show();
                }
            } catch (Throwable ignored) {
                currentToastHandle = null;
            }
        }
    }

    private static final class AndroidToastPresenter implements ToastPresenter {
        @Override
        public ToastHandle make(Object rawContext, String message) {
            if (!(rawContext instanceof Context context)) {
                return null;
            }
            ToastHandle imeOverlay = makeImeOverlayToast(context, message);
            if (imeOverlay != null) {
                return imeOverlay;
            }
            return makeSystemToast(context, message);
        }
    }

    private static InputMethodService unwrapInputMethodService(Context context) {
        Context current = context;
        for (int depth = 0; current != null && depth < 12; depth++) {
            if (current instanceof InputMethodService service) {
                return service;
            }
            if (!(current instanceof android.content.ContextWrapper wrapper)) {
                return null;
            }
            Context baseContext = wrapper.getBaseContext();
            if (baseContext == current) {
                return null;
            }
            current = baseContext;
        }
        return null;
    }

    private static ToastHandle makeImeOverlayToast(Context context, String message) {
        try {
            InputMethodService inputMethodService =
                    unwrapInputMethodService(context);
            if (inputMethodService == null || inputMethodService.getWindow() == null
                    || inputMethodService.getWindow().getWindow() == null) {
                return null;
            }
            View decorView = inputMethodService.getWindow().getWindow().getDecorView();
            if (!(decorView instanceof FrameLayout host)) {
                return null;
            }
            Context viewContext = decorView.getContext() != null
                    ? decorView.getContext() : context;
            TextView toastView = new TextView(viewContext);
            toastView.setTag(TOAST_OVERLAY_TAG);
            toastView.setText(message);
            toastView.setTextColor(Color.WHITE);
            toastView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
            toastView.setGravity(Gravity.CENTER);
            int horizontalPadding = dp(viewContext, 16);
            int verticalPadding = dp(viewContext, 9);
            toastView.setPadding(horizontalPadding, verticalPadding,
                    horizontalPadding, verticalPadding);
            toastView.setBackground(toastBackground(dp(viewContext, 18)));
            toastView.setElevation(dp(viewContext, 8));

            return new ImeOverlayToastHandle(
                    host,
                    toastView,
                    buildImeOverlayLayoutParams(viewContext));
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static ToastHandle makeSystemToast(Context context, String message) {
        try {
            Toast toast = Toast.makeText(context, message, Toast.LENGTH_SHORT);
            try {
                toast.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL, 0,
                        dp(context, 72));
            } catch (Throwable ignored) {
            }
            return new SystemToastHandle(toast);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static FrameLayout.LayoutParams buildImeOverlayLayoutParams(Context context) {
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        params.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        params.bottomMargin = dp(context, TOAST_OVERLAY_BOTTOM_MARGIN_DP);
        return params;
    }

    public static FrameLayout.LayoutParams buildImeOverlayLayoutParamsForTests() {
        return buildImeOverlayLayoutParams(null);
    }

    private static GradientDrawable toastBackground(int cornerRadiusPx) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(0xDD222222);
        background.setCornerRadius(cornerRadiusPx);
        return background;
    }

    private static int dp(Context context, int value) {
        float density = context != null && context.getResources() != null
                ? context.getResources().getDisplayMetrics().density : 1f;
        return Math.round(value * density);
    }

    private static final class ImeOverlayToastHandle implements ToastHandle {
        private final FrameLayout host;
        private final TextView toastView;
        private final FrameLayout.LayoutParams layoutParams;
        private final Handler handler;
        private final AtomicBoolean cancelled = new AtomicBoolean(false);
        private volatile Runnable removal;

        ImeOverlayToastHandle(FrameLayout host, TextView toastView,
                FrameLayout.LayoutParams layoutParams) {
            this.host = host;
            this.toastView = toastView;
            this.layoutParams = layoutParams;
            this.handler = mainHandler();
        }

        @Override
        public void cancel() {
            if (!cancelled.compareAndSet(false, true)) {
                return;
            }
            Runnable pending = removal;
            removal = null;
            if (pending != null) {
                handler.removeCallbacks(pending);
            }
            synchronized (TOAST_LOCK) {
                if (currentToastHandle == this) {
                    currentToastHandle = null;
                }
            }
            try {
                if (toastView.getParent() instanceof ViewGroup parent) {
                    parent.removeView(toastView);
                }
            } catch (Throwable ignored) {
            }
        }

        @Override
        public void show() {
            if (cancelled.get()) {
                return;
            }
            removeExistingImeOverlay(host);
            host.addView(toastView, layoutParams);
            Runnable task = this::cancel;
            removal = task;
            handler.postDelayed(task, TOAST_OVERLAY_DURATION_MS);
        }
    }

    private static final class SystemToastHandle implements ToastHandle {
        private final Toast toast;

        SystemToastHandle(Toast toast) {
            this.toast = toast;
        }

        @Override
        public void cancel() {
            if (toast != null) {
                toast.cancel();
            }
        }

        @Override
        public void show() {
            if (toast != null) {
                toast.show();
            }
        }
    }

    private static void removeExistingImeOverlay(FrameLayout host) {
        if (host == null) {
            return;
        }
        for (int index = host.getChildCount() - 1; index >= 0; index--) {
            View child = host.getChildAt(index);
            if (child != null && TOAST_OVERLAY_TAG.equals(child.getTag())) {
                host.removeViewAt(index);
            }
        }
    }

    private static volatile Handler cachedMainHandler;

    private static Handler mainHandler() {
        Handler existing = cachedMainHandler;
        if (existing != null) {
            return existing;
        }
        Looper mainLooper = Looper.getMainLooper();
        if (mainLooper != null) {
            Handler created = new Handler(mainLooper);
            cachedMainHandler = created;
            return created;
        }
        return new Handler(Looper.myLooper());
    }

    private static boolean postToMainThread(Runnable runnable) {
        if (runnable == null) {
            return false;
        }
        try {
            Looper mainLooper = Looper.getMainLooper();
            if (mainLooper == null || Looper.myLooper() == mainLooper) {
                runnable.run();
                return true;
            }
            return mainHandler().post(runnable);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static void logWarningSafely(String message, Throwable failure) {
        try {
            if (failure != null) {
                Log.w(LOG_TAG, message, failure);
            } else {
                Log.w(LOG_TAG, message);
            }
        } catch (Throwable ignored) {
        }
    }
}
