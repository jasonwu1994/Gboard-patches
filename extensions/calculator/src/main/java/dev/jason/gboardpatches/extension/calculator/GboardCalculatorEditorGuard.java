package dev.jason.gboardpatches.extension.calculator;

import android.text.InputType;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;

/** Validates the editor's bounded text window before and after a replacement. */
final class GboardCalculatorEditorGuard {
    static final int LOOKBACK = 256;

    private GboardCalculatorEditorGuard() {
    }

    static boolean readable(EditorInfo editor) {
        if (editor == null) return false;
        int type = editor.inputType & (InputType.TYPE_MASK_CLASS | InputType.TYPE_MASK_VARIATION);
        return type != (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD)
                && type != (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD)
                && type != (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD)
                && type != (InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
    }

    static GboardCalculatorSuggestion.Candidate candidate(CharSequence before, int cursor,
            GboardCalculatorSuggestion.Candidate visible) {
        if (before == null || before.length() > LOOKBACK || before.length() > cursor) return null;
        GboardCalculatorSuggestion.Candidate next =
                GboardCalculatorSuggestion.fromTextBeforeCursor(before, visible);
        // A capped response with no preceding character may be just part of a longer formula.
        if (next != null && before.length() < cursor
                && next.getDeleteBeforeCursorCount() == before.length()) return null;
        return next;
    }

    static boolean deletionConfirmed(String before, int count, int cursor, InputConnection connection) {
        CharSequence remaining = connection.getTextBeforeCursor(LOOKBACK, 0);
        if (remaining == null || remaining.length() > Math.min(LOOKBACK, cursor - count)) return false;
        String after = remaining.toString();
        String prefix = before.substring(0, before.length() - count);
        // Some editors cap responses below LOOKBACK. Only a truncated window can
        // reveal older text. An acknowledged but ignored delete must never append.
        return cursor > before.length()
                ? !before.equals(after) && after.endsWith(prefix)
                : after.equals(prefix);
    }
}
