package dev.jason.gboardpatches.extension.toprowswipe;

import android.view.inputmethod.ExtractedText;
import android.view.inputmethod.ExtractedTextRequest;
import android.view.inputmethod.InputConnection;

import java.util.function.BooleanSupplier;

/** Absolute UTF-16 offsets. Unknown, partial or inconsistent snapshots are never guessed. */
final class QuickJsEditorState {
    private final String text;
    private final int start;
    private final int end;

    QuickJsEditorState(String text, int start, int end) {
        this.text = text;
        this.start = start;
        this.end = end;
    }

    String text() { return text; }
    int start() { return start; }
    int end() { return end; }

    @Override public boolean equals(Object other) {
        return other instanceof QuickJsEditorState state && start == state.start && end == state.end
                && text.equals(state.text);
    }

    @Override public int hashCode() {
        return java.util.Objects.hash(text, start, end);
    }

    static QuickJsEditorState read(InputConnection connection) {
        if (connection == null) return null;
        try {
            ExtractedTextRequest request = new ExtractedTextRequest();
            request.hintMaxChars = GboardScriptUndoStack.MAX_TRACKED_TEXT_CHARS;
            ExtractedText value = connection.getExtractedText(request, 0);
            if (value == null || value.text == null || value.startOffset != 0
                    || value.partialStartOffset >= 0) return null;
            int start = Math.min(value.selectionStart, value.selectionEnd);
            int end = Math.max(value.selectionStart, value.selectionEnd);
            return canTrack(value.text, start, end)
                    ? new QuickJsEditorState(value.text.toString(), start, end) : null;
        } catch (RuntimeException unavailable) {
            return null;
        }
    }

    static boolean canTrack(CharSequence text, int start, int end) {
        return text.length() <= GboardScriptUndoStack.MAX_TRACKED_TEXT_CHARS
                && QuickJsSession.validRange(text, start, end);
    }

    static boolean canInsert(int length, int start, int end, String template, int from, int to) {
        return QuickJsSession.validRange(template, from, to)
                && (long) length - (end - start) + template.length() <= GboardScriptUndoStack.MAX_TRACKED_TEXT_CHARS;
    }

    String selectionJson() {
        return QuickJsSession.selectionJson(text, start, end);
    }

    boolean matchesInput(String source, String input) {
        return switch (source) {
            case "selection" -> start != end && text.substring(start, end).equals(input);
            case "extracted" -> start == end && text.equals(input);
            case "empty" -> start == end && input.isEmpty();
            default -> false;
        };
    }

    // null template selects an absolute range. Otherwise the range is relative to inserted text.
    static boolean edit(InputConnection connection, String template, int from, int to,
            BooleanSupplier active, Runnable onMutation) {
        if (connection == null || !active.getAsBoolean()) return false;
        boolean batch = connection.beginBatchEdit();
        try {
            if (template != null) connection.finishComposingText();
            QuickJsEditorState now = read(connection);
            if (now == null || !active.getAsBoolean()) return false;
            if (template == null) {
                return QuickJsSession.validRange(now.text, from, to) && connection.setSelection(from, to);
            }
            if (!canInsert(now.text.length(), now.start, now.end, template, from, to)
                    || !connection.commitText(template, 1)) return false;
            onMutation.run();
            QuickJsEditorState after = read(connection);
            if (after == null || !active.getAsBoolean()
                    || !after.text.startsWith(template, now.start)
                    || after.start != now.start + template.length() || after.end != after.start) return false;
            return connection.setSelection(now.start + from, now.start + to);
        } finally {
            if (batch) GboardTopRowSwipeUiSafety.run("End script edit", connection::endBatchEdit);
        }
    }

    /** Never fall back to committing at a new cursor, even if the same string occurs twice. */
    boolean replace(InputConnection connection, String source, String input, String replacement,
            BooleanSupplier active) {
        if (!matchesInput(source, input) || connection == null || !active.getAsBoolean()) return false;
        boolean batch = connection.beginBatchEdit();
        boolean selectedAll = false;
        boolean committed = false;
        try {
            connection.finishComposingText();
            if (!equals(read(connection)) || !active.getAsBoolean()) return false;
            if (source.equals("extracted")) {
                if (!connection.setSelection(0, text.length())) return false;
                selectedAll = true;
                QuickJsEditorState selected = read(connection);
                if (selected == null || selected.start != 0 || selected.end != text.length()
                        || !text.equals(selected.text) || !active.getAsBoolean()) return false;
            }
            committed = connection.commitText(replacement, 1);
            return committed;
        } finally {
            if (selectedAll && !committed) {
                GboardTopRowSwipeUiSafety.run("Restore script selection", () -> {
                    QuickJsEditorState selected = read(connection);
                    if (selected != null && selected.start == 0 && selected.end == text.length()
                            && text.equals(selected.text)) connection.setSelection(start, end);
                });
            }
            if (batch) GboardTopRowSwipeUiSafety.run("End script edit", connection::endBatchEdit);
        }
    }
}
