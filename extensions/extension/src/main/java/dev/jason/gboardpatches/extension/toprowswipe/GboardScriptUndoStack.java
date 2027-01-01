package dev.jason.gboardpatches.extension.toprowswipe;

import android.inputmethodservice.InputMethodService;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.ExtractedText;
import android.view.inputmethod.ExtractedTextRequest;
import android.view.inputmethod.InputConnection;
import dev.jason.gboardpatches.extension.core.input.GboardEditorActions;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Lightweight, per-editor Undo/Redo stack for JavaScript script text replacements.
 *
 * <p>Operates strictly through public Android {@link InputConnection} APIs with zero Gboard
 * internal hooks. Each entry verifies that the current editor text still matches the expected
 * state before mutating, so manual typing after a script safely falls back to stock Undo/Redo.
 */
public final class GboardScriptUndoStack {
    static final int MAX_EDITORS = 6;
    static final int MAX_ENTRIES_PER_EDITOR = 10;
    static final int MAX_TRACKED_TEXT_CHARS = 32_768;
    static final int MAX_SURROUNDING_CAPTURE_CHARS = 16_384;
    static final int CONTEXT_ANCHOR_CHARS = 32;

    private static final Object LOCK = new Object();
    private static final Map<EditorScopeKey, EditorHistory> HISTORIES =
            new LinkedHashMap<EditorScopeKey, EditorHistory>(16, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<EditorScopeKey, EditorHistory> eldest) {
                    return size() > MAX_EDITORS;
                }
            };
    private static volatile Runnable stateChangedListener;

    public enum ReplaceKind {
        FULL_REPLACE,
        PARTIAL_REPLACE
    }

    public static final class PartialSnapshot {
        public final String beforeSelectedText;
        public final String prefixContext;
        public final String suffixContext;
        public final int startOffset;
        public final String fullTextBefore;
        public final boolean atStartOfText;
        public final boolean atEndOfText;

        public PartialSnapshot(
                String beforeSelectedText,
                String prefixContext,
                String suffixContext,
                int startOffset) {
            this(beforeSelectedText, prefixContext, suffixContext, startOffset, null,
                    (prefixContext == null || prefixContext.isEmpty()) && startOffset == 0,
                    suffixContext == null || suffixContext.isEmpty());
        }

        public PartialSnapshot(
                String beforeSelectedText,
                String prefixContext,
                String suffixContext,
                int startOffset,
                String fullTextBefore,
                boolean atStartOfText,
                boolean atEndOfText) {
            this.beforeSelectedText = beforeSelectedText != null ? beforeSelectedText : "";
            this.prefixContext = prefixContext != null ? prefixContext : "";
            this.suffixContext = suffixContext != null ? suffixContext : "";
            this.startOffset = startOffset;
            this.fullTextBefore = fullTextBefore;
            this.atStartOfText = atStartOfText;
            this.atEndOfText = atEndOfText;
        }
    }

    public static final class UndoEntry {
        public final ReplaceKind kind;
        public final String beforeText;
        public final String afterText;
        public final String prefixContext;
        public final String suffixContext;
        public final int startOffset;
        public final String expectedFullTextBefore;
        public final String expectedFullTextAfter;
        public final boolean atStartOfText;
        public final boolean atEndOfText;

        UndoEntry(
                ReplaceKind kind,
                String beforeText,
                String afterText,
                String prefixContext,
                String suffixContext,
                int startOffset,
                String expectedFullTextBefore,
                String expectedFullTextAfter,
                boolean atStartOfText,
                boolean atEndOfText) {
            this.kind = kind;
            this.beforeText = beforeText != null ? beforeText : "";
            this.afterText = afterText != null ? afterText : "";
            this.prefixContext = prefixContext != null ? prefixContext : "";
            this.suffixContext = suffixContext != null ? suffixContext : "";
            this.startOffset = startOffset;
            this.expectedFullTextBefore = expectedFullTextBefore;
            this.expectedFullTextAfter = expectedFullTextAfter;
            this.atStartOfText = atStartOfText;
            this.atEndOfText = atEndOfText;
        }
    }

    static final class EditorScopeKey {
        final String packageName;
        final int fieldId;
        final int inputType;
        final String fieldName;

        EditorScopeKey(String packageName, int fieldId, int inputType, String fieldName) {
            this.packageName = packageName != null ? packageName : "";
            this.fieldId = fieldId;
            this.inputType = inputType;
            this.fieldName = fieldName != null ? fieldName : "";
        }

        static EditorScopeKey from(EditorInfo info) {
            if (info == null) {
                return new EditorScopeKey("", 0, 0, "");
            }
            return new EditorScopeKey(
                    info.packageName,
                    info.fieldId,
                    info.inputType,
                    info.fieldName);
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof EditorScopeKey that)) {
                return false;
            }
            return fieldId == that.fieldId
                    && inputType == that.inputType
                    && packageName.equals(that.packageName)
                    && fieldName.equals(that.fieldName);
        }

        @Override
        public int hashCode() {
            return Objects.hash(packageName, Integer.valueOf(fieldId),
                    Integer.valueOf(inputType), fieldName);
        }
    }

    private static final class EditorHistory {
        final Deque<UndoEntry> undoStack = new ArrayDeque<>();
        final Deque<UndoEntry> redoStack = new ArrayDeque<>();
        boolean stockUndoSteppedPastRedo;
    }

    private GboardScriptUndoStack() {
    }

    public static void setStateChangedListener(Runnable listener) {
        stateChangedListener = listener;
    }

    /**
     * Captures surrounding anchor context before a partial selection replacement or insertion.
     */
    public static PartialSnapshot capturePartialSnapshot(
            InputConnection connection,
            String selectedText) {
        if (connection == null) {
            return new PartialSnapshot(selectedText, "", "", -1, null, false, false);
        }
        String safeSelected = selectedText != null ? selectedText : "";
        String prefix = "";
        String suffix = "";
        int startOffset = -1;
        String fullTextBefore = null;
        boolean atStartOfText = false;
        boolean atEndOfText = false;
        try {
            CharSequence before = connection.getTextBeforeCursor(CONTEXT_ANCHOR_CHARS, 0);
            if (before != null) {
                prefix = trimLeadingLowSurrogate(before.toString());
                atStartOfText = before.length() == 0;
            }
        } catch (Throwable ignored) {
        }
        try {
            CharSequence after = connection.getTextAfterCursor(CONTEXT_ANCHOR_CHARS, 0);
            if (after != null) {
                suffix = trimTrailingHighSurrogate(after.toString());
                atEndOfText = after.length() == 0;
            }
        } catch (Throwable ignored) {
        }
        try {
            ExtractedTextRequest request = new ExtractedTextRequest();
            request.hintMaxChars = MAX_TRACKED_TEXT_CHARS;
            ExtractedText extracted = connection.getExtractedText(request, 0);
            if (isFullExtractedText(extracted)) {
                String extractedText = extracted.text.toString();
                if (extractedText.length() <= MAX_TRACKED_TEXT_CHARS) {
                    fullTextBefore = extractedText;
                }
                int selStart = Math.min(extracted.selectionStart, extracted.selectionEnd);
                int selEnd = Math.max(extracted.selectionStart, extracted.selectionEnd);
                if (selStart >= 0 && selStart <= extractedText.length()) {
                    startOffset = selStart;
                    atStartOfText = selStart == 0;
                    if (selEnd >= selStart && selEnd <= extractedText.length()) {
                        atEndOfText = selEnd == extractedText.length();
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        if (fullTextBefore == null) {
            fullTextBefore = captureFullTextForUndo(connection);
        }
        return new PartialSnapshot(
                safeSelected,
                prefix,
                suffix,
                startOffset,
                fullTextBefore,
                atStartOfText,
                atEndOfText);
    }

    /**
     * Captures the full editor text when available and within {@link #MAX_TRACKED_TEXT_CHARS}.
     */
    public static String captureFullTextForUndo(InputConnection connection) {
        if (connection == null) {
            return null;
        }
        try {
            ExtractedTextRequest request = new ExtractedTextRequest();
            request.hintMaxChars = MAX_TRACKED_TEXT_CHARS;
            ExtractedText extracted = connection.getExtractedText(request, 0);
            if (isFullExtractedText(extracted)) {
                String full = extracted.text.toString();
                return full.length() <= MAX_TRACKED_TEXT_CHARS ? full : null;
            }
        } catch (Throwable ignored) {
        }
        try {
            CharSequence beforeCs = connection.getTextBeforeCursor(MAX_SURROUNDING_CAPTURE_CHARS, 0);
            CharSequence selectedCs = connection.getSelectedText(0);
            CharSequence afterCs = connection.getTextAfterCursor(MAX_SURROUNDING_CAPTURE_CHARS, 0);
            if (beforeCs == null || afterCs == null) {
                return null;
            }
            String before = beforeCs.toString();
            String selected = selectedCs != null ? selectedCs.toString() : "";
            String after = afterCs.toString();
            if (isSurroundingLikelyTruncated(before, after)) {
                return null;
            }
            String combined = before + selected + after;
            return combined.length() <= MAX_TRACKED_TEXT_CHARS ? combined : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static void recordFullReplace(
            InputMethodService service,
            String beforeText,
            String afterText) {
        if (service == null) {
            return;
        }
        try {
            recordFullReplace(service.getCurrentInputEditorInfo(), beforeText, afterText);
        } catch (Throwable ignored) {
        }
    }

    public static void recordFullReplace(
            EditorInfo editorInfo,
            String beforeText,
            String afterText) {
        if (beforeText == null || afterText == null || beforeText.equals(afterText)) {
            return;
        }
        if (beforeText.length() > MAX_TRACKED_TEXT_CHARS
                || afterText.length() > MAX_TRACKED_TEXT_CHARS) {
            return;
        }
        pushEntry(EditorScopeKey.from(editorInfo), new UndoEntry(
                ReplaceKind.FULL_REPLACE,
                beforeText,
                afterText,
                "",
                "",
                0,
                beforeText,
                afterText,
                true,
                true));
    }

    public static void recordPartialReplace(
            InputMethodService service,
            PartialSnapshot snapshot,
            String afterText) {
        recordPartialReplace(service, snapshot, afterText, null);
    }

    public static void recordPartialReplace(
            InputMethodService service,
            PartialSnapshot snapshot,
            String afterText,
            String actualFullTextAfter) {
        if (service == null) {
            return;
        }
        try {
            recordPartialReplace(
                    service.getCurrentInputEditorInfo(), snapshot, afterText, actualFullTextAfter);
        } catch (Throwable ignored) {
        }
    }

    public static void recordPartialReplace(
            EditorInfo editorInfo,
            PartialSnapshot snapshot,
            String afterText) {
        recordPartialReplace(editorInfo, snapshot, afterText, null);
    }

    public static void recordPartialReplace(
            EditorInfo editorInfo,
            PartialSnapshot snapshot,
            String afterText,
            String actualFullTextAfter) {
        if (snapshot == null || afterText == null) {
            return;
        }
        if (snapshot.beforeSelectedText.equals(afterText)) {
            return;
        }
        if (snapshot.beforeSelectedText.length() > MAX_TRACKED_TEXT_CHARS
                || afterText.length() > MAX_TRACKED_TEXT_CHARS) {
            return;
        }
        String expectedFullBefore = null;
        String expectedFullAfter = null;
        if (snapshot.fullTextBefore != null
                && snapshot.fullTextBefore.length() <= MAX_TRACKED_TEXT_CHARS) {
            int start = snapshot.startOffset;
            int end = start + snapshot.beforeSelectedText.length();
            if (start >= 0
                    && end <= snapshot.fullTextBefore.length()
                    && snapshot.fullTextBefore.substring(start, end)
                            .equals(snapshot.beforeSelectedText)) {
                String derivedAfter = snapshot.fullTextBefore.substring(0, start)
                        + afterText
                        + snapshot.fullTextBefore.substring(end);
                if (derivedAfter.length() <= MAX_TRACKED_TEXT_CHARS) {
                    expectedFullBefore = snapshot.fullTextBefore;
                    expectedFullAfter = derivedAfter;
                }
            } else if (actualFullTextAfter != null
                    && actualFullTextAfter.length() <= MAX_TRACKED_TEXT_CHARS) {
                expectedFullBefore = snapshot.fullTextBefore;
                expectedFullAfter = actualFullTextAfter;
            }
        }
        pushEntry(EditorScopeKey.from(editorInfo), new UndoEntry(
                ReplaceKind.PARTIAL_REPLACE,
                snapshot.beforeSelectedText,
                afterText,
                snapshot.prefixContext,
                snapshot.suffixContext,
                snapshot.startOffset,
                expectedFullBefore,
                expectedFullAfter,
                snapshot.atStartOfText,
                snapshot.atEndOfText));
    }

    public static boolean canUndo(InputMethodService service) {
        if (service == null) {
            return false;
        }
        try {
            return canUndo(service.getCurrentInputConnection(), service.getCurrentInputEditorInfo());
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean canUndo(InputConnection connection, EditorInfo editorInfo) {
        if (connection == null) {
            return false;
        }
        try {
            UndoEntry entry;
            synchronized (LOCK) {
                EditorHistory history = HISTORIES.get(EditorScopeKey.from(editorInfo));
                entry = history != null ? history.undoStack.peekFirst() : null;
            }
            return entry != null && matchesExpectedState(connection, entry, entry.afterText, true);
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean canRedo(InputMethodService service) {
        if (service == null) {
            return false;
        }
        try {
            return canRedo(service.getCurrentInputConnection(), service.getCurrentInputEditorInfo());
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean canRedo(InputConnection connection, EditorInfo editorInfo) {
        if (connection == null) {
            return false;
        }
        try {
            UndoEntry entry;
            synchronized (LOCK) {
                EditorHistory history = HISTORIES.get(EditorScopeKey.from(editorInfo));
                entry = history != null ? history.redoStack.peekFirst() : null;
            }
            return entry != null && matchesExpectedState(connection, entry, entry.beforeText, false);
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean tryUndo(InputMethodService service) {
        if (service == null) {
            return false;
        }
        try {
            GboardEditorActions.cancelPendingSelectionAction();
            return tryUndo(service.getCurrentInputConnection(), service.getCurrentInputEditorInfo());
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean tryUndo(InputConnection connection, EditorInfo editorInfo) {
        if (connection == null) {
            return false;
        }
        try {
            EditorScopeKey key = EditorScopeKey.from(editorInfo);
            UndoEntry entry;
            UndoEntry topRedo;
            synchronized (LOCK) {
                EditorHistory history = HISTORIES.get(key);
                entry = history != null ? history.undoStack.peekFirst() : null;
                topRedo = history != null ? history.redoStack.peekFirst() : null;
            }
            if (entry == null) {
                invalidateStaleRedoBranch(connection, key, topRedo);
                return false;
            }
            if (!applyTransition(connection, entry, entry.afterText, entry.beforeText, true)) {
                invalidateStaleRedoBranch(connection, key, topRedo);
                return false;
            }
            synchronized (LOCK) {
                EditorHistory history = HISTORIES.get(key);
                if (history != null && history.undoStack.peekFirst() == entry) {
                    history.undoStack.pollFirst();
                    pushBounded(history.redoStack, entry);
                    history.stockUndoSteppedPastRedo = false;
                }
            }
            notifyStateChanged();
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean tryRedo(InputMethodService service) {
        if (service == null) {
            return false;
        }
        try {
            GboardEditorActions.cancelPendingSelectionAction();
            return tryRedo(service.getCurrentInputConnection(), service.getCurrentInputEditorInfo());
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean tryRedo(InputConnection connection, EditorInfo editorInfo) {
        if (connection == null) {
            return false;
        }
        try {
            EditorScopeKey key = EditorScopeKey.from(editorInfo);
            UndoEntry entry;
            synchronized (LOCK) {
                EditorHistory history = HISTORIES.get(key);
                entry = history != null ? history.redoStack.peekFirst() : null;
            }
            if (entry == null) {
                return false;
            }
            if (!applyTransition(connection, entry, entry.beforeText, entry.afterText, false)) {
                return false;
            }
            synchronized (LOCK) {
                EditorHistory history = HISTORIES.get(key);
                if (history != null && history.redoStack.peekFirst() == entry) {
                    history.redoStack.pollFirst();
                    pushBounded(history.undoStack, entry);
                    history.stockUndoSteppedPastRedo = false;
                }
            }
            notifyStateChanged();
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static void clearAll() {
        synchronized (LOCK) {
            HISTORIES.clear();
        }
        notifyStateChanged();
    }

    public static void resetForTests() {
        synchronized (LOCK) {
            HISTORIES.clear();
        }
        stateChangedListener = null;
    }

    private static void pushEntry(EditorScopeKey key, UndoEntry entry) {
        synchronized (LOCK) {
            EditorHistory history = HISTORIES.get(key);
            if (history == null) {
                history = new EditorHistory();
                HISTORIES.put(key, history);
            }
            pushBounded(history.undoStack, entry);
            history.redoStack.clear();
            history.stockUndoSteppedPastRedo = false;
        }
        notifyStateChanged();
    }

    private static void pushBounded(Deque<UndoEntry> stack, UndoEntry entry) {
        stack.addFirst(entry);
        while (stack.size() > MAX_ENTRIES_PER_EDITOR) {
            stack.removeLast();
        }
    }

    private static void invalidateStaleRedoBranch(
            InputConnection connection,
            EditorScopeKey key,
            UndoEntry topRedo) {
        if (topRedo == null) {
            return;
        }
        synchronized (LOCK) {
            EditorHistory history = HISTORIES.get(key);
            if (history == null || history.redoStack.peekFirst() != topRedo) {
                return;
            }
            if (history.stockUndoSteppedPastRedo) {
                // Already stepping further back through stock Undo past this redo boundary;
                // preserve the script redo branch so sequential stock Redos can reach it again.
                return;
            }
        }
        if (matchesExpectedState(connection, topRedo, topRedo.beforeText, false)) {
            synchronized (LOCK) {
                EditorHistory history = HISTORIES.get(key);
                if (history != null && history.redoStack.peekFirst() == topRedo) {
                    history.stockUndoSteppedPastRedo = true;
                }
            }
            return;
        }
        boolean cleared = false;
        synchronized (LOCK) {
            EditorHistory history = HISTORIES.get(key);
            if (history != null && history.redoStack.peekFirst() == topRedo) {
                history.redoStack.clear();
                history.stockUndoSteppedPastRedo = false;
                cleared = true;
            }
        }
        if (cleared) {
            notifyStateChanged();
        }
    }

    private static String expectedFullTextFor(UndoEntry entry, boolean isUndo) {
        return isUndo ? entry.expectedFullTextAfter : entry.expectedFullTextBefore;
    }

    private static boolean matchesFullTextIfAvailable(
            InputConnection connection,
            UndoEntry entry,
            boolean isUndo) {
        String expectedFull = expectedFullTextFor(entry, isUndo);
        if (expectedFull == null) {
            return true;
        }
        String currentFull = captureFullTextForUndo(connection);
        return currentFull == null || currentFull.equals(expectedFull);
    }

    private static boolean matchesExpectedState(
            InputConnection connection,
            UndoEntry entry,
            String expectedCurrentText,
            boolean isUndo) {
        if (entry.kind == ReplaceKind.FULL_REPLACE) {
            String full = captureFullTextForUndo(connection);
            return full != null && full.equals(expectedCurrentText);
        }
        if (!matchesFullTextIfAvailable(connection, entry, isUndo)) {
            return false;
        }
        return matchesPartialAtCursor(connection, entry, expectedCurrentText)
                || matchesPartialAtOffset(connection, entry, expectedCurrentText, isUndo);
    }

    private static boolean applyTransition(
            InputConnection connection,
            UndoEntry entry,
            String expectedCurrentText,
            String replacementText,
            boolean isUndo) {
        if (entry.kind == ReplaceKind.FULL_REPLACE) {
            return applyFullReplace(connection, expectedCurrentText, replacementText);
        }
        return applyPartialReplace(connection, entry, expectedCurrentText, replacementText, isUndo);
    }

    private static boolean applyFullReplace(
            InputConnection connection,
            String expectedCurrentText,
            String replacementText) {
        boolean batchStarted = false;
        try {
            connection.beginBatchEdit();
            batchStarted = true;
            try {
                connection.finishComposingText();
            } catch (Throwable ignored) {
            }
            ExtractedText current = null;
            try {
                ExtractedTextRequest request = new ExtractedTextRequest();
                request.hintMaxChars = MAX_TRACKED_TEXT_CHARS;
                current = connection.getExtractedText(request, 0);
            } catch (Throwable ignored) {
            }
            if (isFullExtractedText(current)) {
                String currentText = current.text.toString();
                if (!currentText.equals(expectedCurrentText)) {
                    return false;
                }
                if (!connection.setSelection(0, currentText.length())) {
                    return false;
                }
                return connection.commitText(replacementText, 1);
            }
            try {
                CharSequence beforeCs = connection.getTextBeforeCursor(
                        MAX_SURROUNDING_CAPTURE_CHARS, 0);
                CharSequence selectedCs = connection.getSelectedText(0);
                CharSequence afterCs = connection.getTextAfterCursor(
                        MAX_SURROUNDING_CAPTURE_CHARS, 0);
                if (beforeCs == null || afterCs == null) {
                    return false;
                }
                String before = beforeCs.toString();
                String selected = selectedCs != null ? selectedCs.toString() : "";
                String after = afterCs.toString();
                if (isSurroundingLikelyTruncated(before, after)) {
                    return false;
                }
                String combined = before + selected + after;
                if (!combined.equals(expectedCurrentText)) {
                    return false;
                }
                if (before.length() > 0 || after.length() > 0) {
                    if (!connection.deleteSurroundingText(before.length(), after.length())) {
                        return false;
                    }
                }
                return connection.commitText(replacementText, 1);
            } catch (Throwable ignored) {
                return false;
            }
        } catch (Throwable ignored) {
            return false;
        } finally {
            if (batchStarted) {
                endBatchEditSafely(connection);
            }
        }
    }

    private static boolean applyPartialReplace(
            InputConnection connection,
            UndoEntry entry,
            String expectedCurrentText,
            String replacementText,
            boolean isUndo) {
        if (!matchesFullTextIfAvailable(connection, entry, isUndo)) {
            return false;
        }
        if (matchesPartialAtCursor(connection, entry, expectedCurrentText)) {
            boolean batchStarted = false;
            try {
                connection.beginBatchEdit();
                batchStarted = true;
                try {
                    connection.finishComposingText();
                } catch (Throwable ignored) {
                }
                if (!expectedCurrentText.isEmpty()
                        && !connection.deleteSurroundingText(expectedCurrentText.length(), 0)) {
                    return false;
                }
                return connection.commitText(replacementText, 1);
            } catch (Throwable ignored) {
                return false;
            } finally {
                if (batchStarted) {
                    endBatchEditSafely(connection);
                }
            }
        }
        if (matchesPartialAtOffset(connection, entry, expectedCurrentText, isUndo)) {
            boolean batchStarted = false;
            try {
                connection.beginBatchEdit();
                batchStarted = true;
                try {
                    connection.finishComposingText();
                } catch (Throwable ignored) {
                }
                int start = entry.startOffset;
                int end = start + expectedCurrentText.length();
                if (!connection.setSelection(start, end)) {
                    return false;
                }
                return connection.commitText(replacementText, 1);
            } catch (Throwable ignored) {
                return false;
            } finally {
                if (batchStarted) {
                    endBatchEditSafely(connection);
                }
            }
        }
        return false;
    }

    private static boolean matchesPartialAtCursor(
            InputConnection connection,
            UndoEntry entry,
            String expectedCurrentText) {
        try {
            CharSequence selected = connection.getSelectedText(0);
            if (selected != null && selected.length() > 0) {
                return false;
            }
            int neededBefore = entry.prefixContext.length() + expectedCurrentText.length();
            if (entry.prefixContext.isEmpty() && entry.atStartOfText) {
                CharSequence beforeCs = connection.getTextBeforeCursor(
                        expectedCurrentText.length() + 1, 0);
                String before = beforeCs != null ? beforeCs.toString() : "";
                if (!before.equals(expectedCurrentText)) {
                    return false;
                }
            } else if (neededBefore > 0) {
                CharSequence beforeCs = connection.getTextBeforeCursor(neededBefore, 0);
                String before = beforeCs != null ? beforeCs.toString() : "";
                String expectedBeforeTail = entry.prefixContext + expectedCurrentText;
                if (!before.endsWith(expectedBeforeTail)) {
                    return false;
                }
            }
            if (!entry.suffixContext.isEmpty()) {
                CharSequence afterCs = connection.getTextAfterCursor(
                        entry.suffixContext.length(), 0);
                String after = afterCs != null ? afterCs.toString() : "";
                if (!after.startsWith(entry.suffixContext)) {
                    return false;
                }
            } else if (entry.atEndOfText) {
                CharSequence afterAny = connection.getTextAfterCursor(1, 0);
                if (afterAny != null && afterAny.length() > 0) {
                    return false;
                }
            } else if (entry.prefixContext.isEmpty() && expectedCurrentText.isEmpty()) {
                CharSequence beforeAny = connection.getTextBeforeCursor(1, 0);
                CharSequence afterAny = connection.getTextAfterCursor(1, 0);
                if ((beforeAny != null && beforeAny.length() > 0)
                        || (afterAny != null && afterAny.length() > 0)) {
                    return false;
                }
            }
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean matchesPartialAtOffset(
            InputConnection connection,
            UndoEntry entry,
            String expectedCurrentText,
            boolean isUndo) {
        if (entry.startOffset < 0) {
            return false;
        }
        try {
            ExtractedTextRequest request = new ExtractedTextRequest();
            request.hintMaxChars = MAX_TRACKED_TEXT_CHARS;
            ExtractedText extracted = connection.getExtractedText(request, 0);
            if (!isFullExtractedText(extracted)) {
                return false;
            }
            String full = extracted.text.toString();
            String expectedFull = expectedFullTextFor(entry, isUndo);
            if (expectedFull != null && !full.equals(expectedFull)) {
                return false;
            }
            int start = entry.startOffset;
            int end = start + expectedCurrentText.length();
            if (start < 0 || end > full.length()) {
                return false;
            }
            if (!full.substring(start, end).equals(expectedCurrentText)) {
                return false;
            }
            if (!entry.prefixContext.isEmpty()) {
                int prefixStart = start - entry.prefixContext.length();
                if (prefixStart < 0
                        || !full.substring(prefixStart, start).equals(entry.prefixContext)) {
                    return false;
                }
            } else if (entry.atStartOfText && start != 0) {
                return false;
            }
            if (!entry.suffixContext.isEmpty()) {
                int suffixEnd = end + entry.suffixContext.length();
                if (suffixEnd > full.length()
                        || !full.substring(end, suffixEnd).equals(entry.suffixContext)) {
                    return false;
                }
            } else if (entry.atEndOfText && end != full.length()) {
                return false;
            }
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean isFullExtractedText(ExtractedText extracted) {
        return extracted != null
                && extracted.text != null
                && extracted.partialStartOffset < 0
                && extracted.startOffset == 0;
    }

    private static boolean isSurroundingLikelyTruncated(String before, String after) {
        // Guard against surrogate-pair clamping (returning MAX - 1 chars when truncated).
        int limit = MAX_SURROUNDING_CAPTURE_CHARS - 1;
        return before.length() >= limit || after.length() >= limit;
    }

    private static String trimLeadingLowSurrogate(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        return Character.isLowSurrogate(value.charAt(0)) ? value.substring(1) : value;
    }

    private static String trimTrailingHighSurrogate(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        int last = value.length() - 1;
        return Character.isHighSurrogate(value.charAt(last)) ? value.substring(0, last) : value;
    }

    private static void endBatchEditSafely(InputConnection connection) {
        try {
            connection.endBatchEdit();
        } catch (Throwable ignored) {
        }
    }

    private static void notifyStateChanged() {
        Runnable listener = stateChangedListener;
        if (listener != null) {
            try {
                listener.run();
            } catch (Throwable ignored) {
            }
        }
    }
}
