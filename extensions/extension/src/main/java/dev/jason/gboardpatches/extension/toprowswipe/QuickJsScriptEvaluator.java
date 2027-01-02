package dev.jason.gboardpatches.extension.toprowswipe;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.text.InputType;
import android.widget.Toast;

import java.util.concurrent.Callable;
import java.util.concurrent.TimeUnit;

import dev.jason.gboardpatches.extension.quickjs.QuickJsNgBridge;

public final class QuickJsScriptEvaluator {
    static String checkSyntax(Context context, QuickJsGlobals.Script draft, String body) {
        var preferences = GboardTopRowSwipeSettings.preferences(context);
        QuickJsGlobals globals = GboardTopRowSwipeSettingsStore.readGlobals(preferences);
        if (draft != null) globals = globals.with(draft.enabled(true));
        var limits = GboardTopRowSwipeSettingsStore.readJavaScriptRuntimeLimits(preferences);
        String wrapped = GboardQuickJsFeature.wrapScript(body, "", globals.source);
        var result = QuickJsNgBridge.checkSyntax(wrapped, limits.timeoutMaxMs,
                limits.memoryLimitBytes, limits.maxStackBytes);
        if (result.success) return "";
        String error = result.errorString();
        if (error == null || error.isBlank()) throw new IllegalStateException("Missing compiler diagnostic");
        return QuickJsErrorDetails.format(error, globals, body, "").message;
    }

    public static final class Result {
        public final boolean success;
        public final boolean timedOut;
        public final boolean shouldCommit;
        public final String committedText;
        public final String errorMessage;
        final String globalId;

        public final String console;
        public final int httpCount;
        public final String httpDetails;
        final long elapsedMs;
        final QuickJsSession.Panel panel;
        final String editorText;

        private Result(GboardQuickJsFeature.EvaluationResult result, SettingsTestHostEnvironment host) {
            elapsedMs = TimeUnit.NANOSECONDS.toMillis(host.clock.elapsed());
            console = host.session.console();
            httpCount = host.session.httpCount();
            httpDetails = host.session.httpDetails();
            panel = result != null && result.success ? host.session.panel() : null;
            editorText = host.changedText();
            this.globalId = result != null ? result.globalId : "";
            this.success = result != null && result.success;
            this.timedOut = result != null && result.timedOut;
            this.shouldCommit = result != null && result.shouldCommit;
            this.committedText = result != null ? result.committedText : null;
            this.errorMessage = result != null ? result.errorMessage
                    : "QuickJS evaluation returned no result";
        }
    }

    private QuickJsScriptEvaluator() {
    }

    public static Result evaluate(String scriptBody, String input, long timeoutMs) {
        return evaluate(scriptBody, input, timeoutMs, "");
    }

    public static Result evaluate(String scriptBody, String input, long timeoutMs,
            String globalJavaScript) {
        return evaluate(scriptBody, input, timeoutMs, globalJavaScript,
                GboardTopRowSwipeSettings.defaultJavaScriptRuntimeLimits());
    }

    public static Result evaluate(String scriptBody, String input, long timeoutMs,
            String globalJavaScript,
            GboardTopRowSwipeSettings.JavaScriptRuntimeLimits javaScriptRuntimeLimits) {
        return evaluate(scriptBody, input, timeoutMs, globalJavaScript,
                javaScriptRuntimeLimits, null, input, 0, input == null ? 0 : input.length());
    }

    public static Result evaluate(String scriptBody, String input, long timeoutMs,
            String globalJavaScript,
            GboardTopRowSwipeSettings.JavaScriptRuntimeLimits javaScriptRuntimeLimits,
            Context context,
            String sampleText,
            int selectionStart,
            int selectionEnd) {
        return evaluateWithGlobals(scriptBody, input, timeoutMs,
                QuickJsGlobals.legacy(globalJavaScript, "Global"), javaScriptRuntimeLimits,
                context, sampleText, selectionStart, selectionEnd);
    }

    static Result evaluateWithGlobals(String scriptBody, String input, long timeoutMs,
            QuickJsGlobals globals, GboardTopRowSwipeSettings.JavaScriptRuntimeLimits javaScriptRuntimeLimits,
            Context context, String sampleText, int selectionStart, int selectionEnd) {
        GboardTopRowSwipeSettings.JavaScriptRuntimeLimits limits = javaScriptRuntimeLimits != null
                ? javaScriptRuntimeLimits
                : GboardTopRowSwipeSettings.defaultJavaScriptRuntimeLimits();
        SettingsTestHostEnvironment hostEnvironment = new SettingsTestHostEnvironment(
                context, sampleText, selectionStart, selectionEnd, limits.storageLimitBytes, input, timeoutMs);
        return new Result(GboardQuickJsFeature.evaluateWithGlobals(
                new GboardQuickJsFeature.QuickJsNgScriptRuntime(
                        timeoutMs,
                        limits,
                        hostEnvironment,
                        hostEnvironment::persistIfDirty),
                scriptBody,
                input,
                timeoutMs,
                globals, hostEnvironment.clock,
                context instanceof android.app.Activity activity
                        ? (question, reply) -> QuickJsResultPanel.ask(activity, question, reply)
                        : null), hostEnvironment);
    }

    static final class SettingsTestHostEnvironment
            implements QuickJsNgBridge.HostEnvironment, QuickJsSession.Editor {
        private final QuickJsRun.Clock clock = new QuickJsRun.Clock();
        private final QuickJsSession session;
        private final QuickJsEditorState launch;
        private final String input;
        private final String source;
        private final Context context;
        private final long timeoutMs;
        private final StringBuilder buffer;
        private int cursorStart;
        private int cursorEnd;
        private final GboardTopRowSwipeStorage.Session storage;

        SettingsTestHostEnvironment(Context context, String sampleText,
                int selectionStart, int selectionEnd, int storageLimitBytes, String input) {
            this(context, sampleText, selectionStart, selectionEnd, storageLimitBytes, input,
                    GboardTopRowSwipeSettings.DEFAULT_TIMEOUT_MAX_MS);
        }

        private SettingsTestHostEnvironment(Context context, String sampleText,
                int selectionStart, int selectionEnd, int storageLimitBytes, String input, long timeoutMs) {
            this.timeoutMs = timeoutMs;
            this.context = context;
            String safeText = sampleText != null ? sampleText : "";
            this.buffer = new StringBuilder(safeText);
            int s = Math.max(0, Math.min(safeText.length(), selectionStart));
            int e = Math.max(0, Math.min(safeText.length(), selectionEnd));
            this.cursorStart = Math.min(s, e);
            this.cursorEnd = Math.max(s, e);
            this.input = input != null ? input : "";
            launch = new QuickJsEditorState(safeText, cursorStart, cursorEnd);
            source = this.input.isEmpty() ? "empty" : cursorStart != cursorEnd ? "selection" : "extracted";
            session = new QuickJsSession(this, source, this.input, true);
            String initialJson = context != null
                    ? GboardTopRowSwipeSettings.readJavaScriptStorageJson(context)
                    : "{}";
            this.storage = new GboardTopRowSwipeStorage.Session(initialJson, storageLimitBytes);
        }

        @Override public QuickJsSession session() { return session; }

        synchronized String changedText() {
            return launch.text().contentEquals(buffer) ? null : buffer.toString();
        }

        private boolean canTrack() {
            return QuickJsEditorState.canTrack(buffer, cursorStart, cursorEnd);
        }

        @Override public synchronized String selectionJson() {
            return canTrack() ? QuickJsSession.selectionJson(buffer, cursorStart, cursorEnd) : "null";
        }

        @Override public synchronized boolean editRange(String template, int start, int end) {
            if (!canTrack()) return false;
            if (template == null ? !QuickJsSession.validRange(buffer, start, end)
                    : !QuickJsEditorState.canInsert(buffer.length(), cursorStart, cursorEnd, template, start, end))
                return false;
            int offset = template == null ? 0 : cursorStart;
            if (template != null) commitText(template);
            cursorStart = offset + start;
            cursorEnd = offset + end;
            return true;
        }

        @Override public synchronized boolean replaceUnchanged(String text) {
            if (!canTrack() || !launch.matchesInput(source, input) || !launch.text().contentEquals(buffer)
                    || launch.start() != cursorStart || launch.end() != cursorEnd) return false;
            return source.equals("extracted") ? replaceAllText(text) : commitText(text);
        }

        @Override
        public String getClipboard() {
            if (context == null) {
                return "";
            }
            return runOnMain(() -> {
                ClipboardManager cm = context.getSystemService(ClipboardManager.class);
                if (cm == null) {
                    return "";
                }
                ClipData clip = cm.getPrimaryClip();
                if (clip == null || clip.getItemCount() == 0) {
                    return "";
                }
                CharSequence text = clip.getItemAt(0).coerceToText(context);
                return text != null ? text.toString() : "";
            });
        }

        @Override
        public boolean setClipboard(String text) {
            if (context == null) {
                return false;
            }
            return runOnMain(() -> {
                ClipboardManager cm = context.getSystemService(ClipboardManager.class);
                if (cm == null) {
                    return Boolean.FALSE;
                }
                cm.setPrimaryClip(ClipData.newPlainText("Gboard", text != null ? text : ""));
                return Boolean.TRUE;
            }).booleanValue();
        }

        @Override
        public synchronized String getTextBeforeCursor(int maxChars) {
            int start = Math.max(0, cursorStart - Math.max(0, maxChars));
            return buffer.substring(start, cursorStart);
        }

        @Override
        public synchronized String getTextAfterCursor(int maxChars) {
            int end = Math.min(buffer.length(), cursorEnd + Math.max(0, maxChars));
            return buffer.substring(cursorEnd, end);
        }

        @Override
        public synchronized boolean deleteBeforeCursor(int count) {
            int toDelete = Math.min(cursorStart, Math.max(0, count));
            if (toDelete > 0) {
                buffer.delete(cursorStart - toDelete, cursorStart);
                cursorStart -= toDelete;
                cursorEnd -= toDelete;
            }
            return true;
        }

        @Override
        public synchronized boolean deleteAfterCursor(int count) {
            int toDelete = Math.min(buffer.length() - cursorEnd, Math.max(0, count));
            if (toDelete > 0) {
                buffer.delete(cursorEnd, cursorEnd + toDelete);
            }
            return true;
        }

        @Override
        public synchronized boolean moveCursor(int offset) {
            int target = Math.max(0, Math.min(buffer.length(), cursorEnd + offset));
            cursorStart = target;
            cursorEnd = target;
            return true;
        }

        @Override
        public synchronized boolean commitText(String text) {
            String safe = text != null ? text : "";
            buffer.replace(cursorStart, cursorEnd, safe);
            int nextPos = cursorStart + safe.length();
            cursorStart = nextPos;
            cursorEnd = nextPos;
            return true;
        }

        @Override
        public String storageGet(String key) {
            return storage.get(key);
        }

        @Override
        public void storageSet(String key, String value) {
            storage.set(key, value);
        }

        @Override
        public boolean storageRemove(String key) {
            return storage.remove(key);
        }

        @Override
        public void storageClear() {
            storage.clear();
        }

        @Override
        public String[] storageKeys() {
            return storage.keys();
        }

        @Override
        public int[] storageInfo() {
            return new int[] {storage.usedBytes(), storage.limitBytes(), storage.count()};
        }

        @Override
        public boolean showToast(String message) {
            String text = message != null ? message.trim() : "";
            if (text.isEmpty()) {
                return false;
            }
            if (context != null) {
                runOnMain(() -> {
                    Toast.makeText(context, text, Toast.LENGTH_SHORT).show();
                    return Boolean.TRUE;
                });
            }
            return true;
        }

        @Override
        public String getEditorInfoJson() {
            String pkg = context != null && context.getPackageName() != null
                    ? context.getPackageName() : "";
            int inputType = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE;
            return QuickJsNgBridge.serializeEditorInfoJson(pkg, inputType, 0, false, true, "");
        }

        @Override
        public synchronized String getAllText() {
            return buffer.toString();
        }

        @Override
        public synchronized boolean replaceAllText(String text) {
            String safe = text != null ? text : "";
            buffer.setLength(0);
            buffer.append(safe);
            cursorStart = safe.length();
            cursorEnd = safe.length();
            return true;
        }

        @Override
        public boolean performEditorAction(int actionId) {
            return true;
        }

        @Override
        public synchronized boolean selectAll() {
            cursorStart = 0;
            cursorEnd = buffer.length();
            return true;
        }

        @Override
        public boolean openUrl(String url) {
            QuickJsNgBridge.validateExternalUrl(url);
            if (context == null) {
                return true;
            }
            return runOnMain(() -> {
                Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url.trim()));
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(intent);
                return Boolean.TRUE;
            }).booleanValue();
        }

        void persistIfDirty() {
            if (context != null && storage.isDirty()) {
                GboardTopRowSwipeSettingsStore.mergeJavaScriptStorage(context, storage);
            }
        }

        private <T> T runOnMain(Callable<T> task) {
            return QuickJsUiCall.invoke(clock, timeoutMs, 2000L, task);
        }
    }
}
