package dev.jason.gboardpatches.extension.toprowswipe;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.inputmethodservice.InputMethodService;
import android.text.Editable;
import android.view.inputmethod.BaseInputConnection;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.ExtractedText;
import android.view.inputmethod.ExtractedTextRequest;
import android.view.inputmethod.InputConnection;
import android.widget.EditText;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public final class GboardScriptUndoStackFailureBoundaryTest {

    @After
    public void tearDown() {
        GboardScriptUndoStack.resetForTests();
    }

    @Test
    public void manualAppendAfterPartialInsertDefersToNativeUndoFirstThenScriptUndo() {
        FakeEditor editor = new FakeEditor("com.example.chat", 505, "123");
        GboardScriptUndoStack.PartialSnapshot snapshot =
                GboardScriptUndoStack.capturePartialSnapshot(editor.ic, "");
        editor.ic.commitText("456", 1);
        GboardScriptUndoStack.recordPartialReplace(editor.info, snapshot, "456");

        editor.ic.commitText("789", 1);
        assertEquals("123456789", editor.text());

        assertFalse(GboardScriptUndoStack.canUndo(editor.ic, editor.info));
        assertFalse(GboardScriptUndoStack.tryUndo(editor.ic, editor.info));
        assertEquals("123456789", editor.text());

        editor.ic.deleteSurroundingText(3, 0);
        assertEquals("123456", editor.text());

        assertTrue(GboardScriptUndoStack.tryUndo(editor.ic, editor.info));
        assertEquals("123", editor.text());
        assertTrue(GboardScriptUndoStack.tryRedo(editor.ic, editor.info));
        assertEquals("123456", editor.text());
    }

    @Test
    public void throwingInputConnectionAndListenerNeverCrashCaller() {
        EditorInfo info = new EditorInfo();
        info.packageName = "com.example.broken";
        info.fieldId = 999;

        GboardScriptUndoStack.setStateChangedListener(() -> {
            throw new RuntimeException("listener exploded");
        });
        GboardScriptUndoStack.recordFullReplace(info, "before", "after");

        EditText editText = new EditText(RuntimeEnvironment.getApplication());
        InputConnection throwingIc = new BaseInputConnection(editText, true) {
            @Override
            public ExtractedText getExtractedText(ExtractedTextRequest request, int flags) {
                throw new IllegalStateException("ipc dead");
            }

            @Override
            public CharSequence getTextBeforeCursor(int length, int flags) {
                throw new IllegalStateException("ipc dead");
            }

            @Override
            public CharSequence getTextAfterCursor(int length, int flags) {
                throw new IllegalStateException("ipc dead");
            }

            @Override
            public CharSequence getSelectedText(int flags) {
                throw new IllegalStateException("ipc dead");
            }
        };

        assertFalse(GboardScriptUndoStack.canUndo(throwingIc, info));
        assertFalse(GboardScriptUndoStack.tryUndo(throwingIc, info));
        assertFalse(GboardScriptUndoStack.canRedo(throwingIc, info));
        assertFalse(GboardScriptUndoStack.tryRedo(throwingIc, info));
    }

    @Test
    public void mutationExceptionsAndThrowingServiceDegradeSafelyWithBalancedBatchEdit() {
        EditText editText = new EditText(RuntimeEnvironment.getApplication());
        editText.setText("after");
        editText.setSelection(5);
        EditorInfo info = new EditorInfo();
        info.packageName = "com.example.mutation";
        info.fieldId = 998;
        GboardScriptUndoStack.recordFullReplace(info, "before", "after");

        final int[] endBatchCalls = new int[1];
        InputConnection throwingBeginIc = new BaseInputConnection(editText, true) {
            @Override
            public boolean beginBatchEdit() {
                throw new RuntimeException("beginBatchEdit failed");
            }

            @Override
            public boolean endBatchEdit() {
                endBatchCalls[0]++;
                return true;
            }
        };
        assertFalse(GboardScriptUndoStack.tryUndo(throwingBeginIc, info));
        assertEquals(0, endBatchCalls[0]);

        final int[] beginBatchCalls = new int[1];
        InputConnection throwingCommitIc = new BaseInputConnection(editText, true) {
            @Override
            public boolean beginBatchEdit() {
                beginBatchCalls[0]++;
                return true;
            }

            @Override
            public boolean finishComposingText() {
                return true;
            }

            @Override
            public ExtractedText getExtractedText(ExtractedTextRequest request, int flags) {
                ExtractedText out = new ExtractedText();
                out.text = "after";
                out.startOffset = 0;
                out.partialStartOffset = -1;
                return out;
            }

            @Override
            public boolean setSelection(int start, int end) {
                return true;
            }

            @Override
            public boolean commitText(CharSequence text, int newCursorPosition) {
                throw new AssertionError("commitText error");
            }

            @Override
            public boolean endBatchEdit() {
                endBatchCalls[0]++;
                return true;
            }
        };
        assertFalse(GboardScriptUndoStack.tryUndo(throwingCommitIc, info));
        assertEquals(1, beginBatchCalls[0]);
        assertEquals(1, endBatchCalls[0]);

        InputMethodService throwingService = new InputMethodService() {
            @Override
            public InputConnection getCurrentInputConnection() {
                throw new IllegalStateException("service detached");
            }

            @Override
            public EditorInfo getCurrentInputEditorInfo() {
                throw new IllegalStateException("editor unavailable");
            }
        };
        GboardScriptUndoStack.recordFullReplace(throwingService, "a", "b");
        assertFalse(GboardScriptUndoStack.canUndo(throwingService));
        assertFalse(GboardScriptUndoStack.canRedo(throwingService));
        assertFalse(GboardScriptUndoStack.tryUndo(throwingService));
        assertFalse(GboardScriptUndoStack.tryRedo(throwingService));

        // Floating panel refreshUndoButton must never throw even with no active panel
        GboardTopRowFloatingPanelRuntime.refreshUndoButton();
    }

    @Test
    public void preservesScriptRedoAcrossMultipleSequentialStockUndos() {
        FakeEditor editor = new FakeEditor("com.example.docs", 997, "hello world");
        GboardScriptUndoStack.PartialSnapshot snap =
                GboardScriptUndoStack.capturePartialSnapshot(editor.ic, "");
        editor.ic.commitText("!", 1);
        GboardScriptUndoStack.recordPartialReplace(editor.info, snap, "!");
        assertEquals("hello world!", editor.text());

        assertTrue(GboardScriptUndoStack.tryUndo(editor.ic, editor.info));
        assertEquals("hello world", editor.text());

        // Sequential stock Undos back to ""
        assertFalse(GboardScriptUndoStack.tryUndo(editor.ic, editor.info));
        editor.editText.setText("hello");
        editor.editText.setSelection(5);
        assertFalse(GboardScriptUndoStack.tryUndo(editor.ic, editor.info));
        editor.editText.setText("");
        editor.editText.setSelection(0);

        // Sequential stock Redos back to "hello world"
        assertFalse(GboardScriptUndoStack.tryRedo(editor.ic, editor.info));
        editor.editText.setText("hello");
        editor.editText.setSelection(5);
        assertFalse(GboardScriptUndoStack.tryRedo(editor.ic, editor.info));
        editor.editText.setText("hello world");
        editor.editText.setSelection(11);

        // Script Redo remains available
        assertTrue(GboardScriptUndoStack.tryRedo(editor.ic, editor.info));
        assertEquals("hello world!", editor.text());
    }

    private static final class FakeEditor {
        final EditText editText;
        final EditorInfo info;
        final InputConnection ic;

        FakeEditor(String packageName, int fieldId, String initialText) {
            this.editText = new EditText(RuntimeEnvironment.getApplication());
            this.editText.setText(initialText);
            this.editText.setSelection(initialText.length());
            this.info = new EditorInfo();
            this.info.packageName = packageName;
            this.info.fieldId = fieldId;
            this.ic = new BaseInputConnection(editText, true) {
                @Override
                public Editable getEditable() {
                    return editText.getText();
                }

                @Override
                public ExtractedText getExtractedText(ExtractedTextRequest request, int flags) {
                    ExtractedText out = new ExtractedText();
                    out.text = editText.getText().toString();
                    out.startOffset = 0;
                    out.partialStartOffset = -1;
                    out.partialEndOffset = -1;
                    out.selectionStart = editText.getSelectionStart();
                    out.selectionEnd = editText.getSelectionEnd();
                    return out;
                }
            };
        }

        String text() {
            return editText.getText().toString();
        }
    }
}
