package dev.jason.gboardpatches.extension.core.input;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.inputmethodservice.InputMethodService;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.InputType;
import android.view.KeyCharacterMap;
import android.view.KeyEvent;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BooleanSupplier;

/** Public Android editor actions. A true result means queued or dispatched, not confirmed by the app. */
public final class GboardEditorActions {
    private static final long SELECT_ALL_SETTLE_MS = 32;

    // A newer shortcut supersedes a queued cut even if the selected text is unchanged.
    private static final AtomicLong ACTION_GENERATION = new AtomicLong();

    private GboardEditorActions() {}

    /** Called on input lifecycle changes and shortcuts that bypass the context menu. */
    public static void cancelPendingSelectionAction() {
        ACTION_GENERATION.incrementAndGet();
    }

    private static boolean isCopyOrCut(int actionId) {
        return actionId == android.R.id.copy || actionId == android.R.id.cut;
    }

    public static boolean perform(InputMethodService service, int actionId,
            boolean selectAllWhenUnselected, BooleanSupplier isCurrentEditor) {
        if (service == null || actionId == 0 || !isCurrentEditor.getAsBoolean()) {
            return false;
        }
        InputConnection connection = service.getCurrentInputConnection();
        EditorInfo info = service.getCurrentInputEditorInfo();
        if (connection == null) {
            return false;
        }
        boolean needsActiveInput = selectAllWhenUnselected && isCopyOrCut(actionId);
        BooleanSupplier current = () -> isCurrentEditor.getAsBoolean()
                && service.getCurrentInputConnection() == connection
                && service.getCurrentInputEditorInfo() == info
                && (!needsActiveInput || (info != null && service.getCurrentInputStarted()));
        if ((actionId == android.R.id.paste || actionId == android.R.id.pasteAsPlainText)
                && info != null
                && (info.inputType & InputType.TYPE_MASK_CLASS) == InputType.TYPE_NULL) {
            // Raw editors may acknowledge context-menu delivery without implementing Paste.
            // Choose the text route before sending anything; never send a second paste as fallback.
            cancelPendingSelectionAction();
            return pasteRawText(service, connection, current);
        }
        return perform(connection, actionId, selectAllWhenUnselected, current);
    }

    public static boolean sendKey(InputMethodService service, int keyCode,
            BooleanSupplier isCurrentEditor) {
        if (service == null || keyCode <= 0 || !isCurrentEditor.getAsBoolean()) {
            return false;
        }
        InputConnection connection = service.getCurrentInputConnection();
        EditorInfo info = service.getCurrentInputEditorInfo();
        if (connection == null) {
            return false;
        }
        BooleanSupplier current = () -> isCurrentEditor.getAsBoolean()
                && service.getCurrentInputConnection() == connection
                && service.getCurrentInputEditorInfo() == info;
        return sendKey(connection, keyCode, current);
    }

    public static boolean sendKey(InputConnection connection, int keyCode,
            BooleanSupplier isCurrentEditor) {
        if (connection == null || keyCode <= 0 || !isCurrentEditor.getAsBoolean()) {
            return false;
        }
        cancelPendingSelectionAction();
        long eventTime = SystemClock.uptimeMillis();
        int flags = KeyEvent.FLAG_SOFT_KEYBOARD | KeyEvent.FLAG_KEEP_TOUCH_MODE;
        KeyEvent down = new KeyEvent(eventTime, eventTime, KeyEvent.ACTION_DOWN,
                keyCode, 0, 0, KeyCharacterMap.VIRTUAL_KEYBOARD, 0, flags);
        if (!connection.sendKeyEvent(down)) {
            return false;
        }
        KeyEvent up = new KeyEvent(eventTime, SystemClock.uptimeMillis(), KeyEvent.ACTION_UP,
                keyCode, 0, 0, KeyCharacterMap.VIRTUAL_KEYBOARD, 0, flags);
        return connection.sendKeyEvent(up);
    }

    private static boolean pasteRawText(InputMethodService service, InputConnection connection,
            BooleanSupplier isCurrentEditor) {
        ClipboardManager clipboard = service.getSystemService(ClipboardManager.class);
        ClipData clip = clipboard == null ? null : clipboard.getPrimaryClip();
        if (clip == null || clip.getItemCount() == 0) {
            return false;
        }
        CharSequence value = clip.getItemAt(0).getText();
        if (value == null) {
            return false; // Media/URI-only clips must not become terminal input.
        }
        String text = value.toString();
        if (text.isEmpty() || !isCurrentEditor.getAsBoolean()) {
            return false;
        }
        connection.beginBatchEdit();
        try {
            if (!isCurrentEditor.getAsBoolean()) {
                return false;
            }
            connection.finishComposingText();
            return isCurrentEditor.getAsBoolean() && connection.commitText(text, 1);
        } finally {
            connection.endBatchEdit();
        }
    }

    public static boolean perform(InputConnection connection, int actionId,
            boolean selectAllWhenUnselected, BooleanSupplier isCurrentEditor) {
        if (connection == null || actionId == 0 || !isCurrentEditor.getAsBoolean()) {
            return false;
        }
        long generation = ACTION_GENERATION.incrementAndGet();
        if (isCopyOrCut(actionId)) {
            BooleanSupplier stillCurrent = () -> isCurrentEditor.getAsBoolean()
                    && generation == ACTION_GENERATION.get();
            CharSequence selected = connection.getSelectedText(0);
            // Editor callbacks can replace the session while a selection query is in flight.
            if (!stillCurrent.getAsBoolean()) {
                return false;
            }
            if (selected == null || selected.length() == 0) {
                if (!selectAllWhenUnselected
                        || !connection.performContextMenuAction(android.R.id.selectAll)
                        || !stillCurrent.getAsBoolean()) {
                    return false;
                }
                selected = connection.getSelectedText(0);
                if (selected == null || selected.length() == 0
                        || !stillCurrent.getAsBoolean()) {
                    return false;
                }
                return deferAfterSelectAll(connection, actionId, selected.toString(), stillCurrent);
            }
        }
        return connection.performContextMenuAction(actionId);
    }

    // Some editors expose the selection before their copy/cut handler sees it.
    private static boolean deferAfterSelectAll(InputConnection connection, int actionId,
            String expected, BooleanSupplier stillCurrent) {
        return new Handler(Looper.getMainLooper()).postDelayed(() -> {
            try {
                if (!stillCurrent.getAsBoolean()) {
                    return;
                }
                CharSequence current = connection.getSelectedText(0);
                if (current != null && expected.contentEquals(current) && stillCurrent.getAsBoolean()) {
                    connection.performContextMenuAction(actionId);
                }
            } catch (Throwable ignored) {
                // The editor may have disappeared. Never retry a possibly delivered cut.
            }
        }, SELECT_ALL_SETTLE_MS);
    }
}
