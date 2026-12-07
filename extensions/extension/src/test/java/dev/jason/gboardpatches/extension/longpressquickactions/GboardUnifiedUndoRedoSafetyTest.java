package dev.jason.gboardpatches.extension.longpressquickactions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.inputmethodservice.InputMethodService;
import android.text.Editable;
import android.view.KeyEvent;
import android.view.View;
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

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import dev.jason.gboardpatches.extension.toprowswipe.GboardScriptUndoStack;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public final class GboardUnifiedUndoRedoSafetyTest {

    @After
    public void tearDown() {
        GboardScriptUndoStack.resetForTests();
    }

    @Test
    public void globeDragUndoDispatchesNativeActionFirstAndFallsBackSafelyOnException() {
        EditText editText = new EditText(RuntimeEnvironment.getApplication());
        editText.setText("123");
        editText.setSelection(3);
        EditorInfo info = new EditorInfo();
        info.packageName = "com.example.notes";
        info.fieldId = 707;
        List<KeyEvent> sentKeys = new ArrayList<>();
        InputConnection ic = editableInputConnection(editText, sentKeys);
        InputMethodService service = fakeService(ic, info);

        GboardScriptUndoStack.PartialSnapshot snapshot =
                GboardScriptUndoStack.capturePartialSnapshot(ic, "");
        ic.commitText("456", 1);
        GboardScriptUndoStack.recordPartialReplace(info, snapshot, "456");
        ic.commitText("789", 1);
        assertEquals("123456789", editText.getText().toString());

        AtomicBoolean reentrantFlagObserved = new AtomicBoolean(false);
        GboardGlobeDragPort nativePort = fakeGlobePort((svc, shortcut) -> {
            reentrantFlagObserved.set(GboardGlobeDragRuntime.isDispatchingNativeAction());
            ic.deleteSurroundingText(3, 0);
            return true;
        });

        // 1st Undo defers to native Gboard Undo (no Ctrl+Z sent)
        assertTrue(GboardGlobeDragRuntime.performShortcut(
                nativePort, new WeakReference<>(service),
                GboardEditingShortcutPolicy.Shortcut.UNDO));
        assertTrue(reentrantFlagObserved.get());
        assertFalse(GboardGlobeDragRuntime.isDispatchingNativeAction());
        assertTrue(sentKeys.isEmpty());
        assertEquals("123456", editText.getText().toString());

        // 2nd Undo runs script undo
        assertTrue(GboardGlobeDragRuntime.performShortcut(
                nativePort, new WeakReference<>(service),
                GboardEditingShortcutPolicy.Shortcut.UNDO));
        assertEquals("123", editText.getText().toString());

        // Throwing native dispatch must never crash and must reset reentrancy flag + fall back to Ctrl+Z
        GboardGlobeDragPort throwingPort = fakeGlobePort((svc, shortcut) -> {
            throw new IllegalStateException("native dispatch failed");
        });
        assertTrue(GboardGlobeDragRuntime.performShortcut(
                throwingPort, new WeakReference<>(service),
                GboardEditingShortcutPolicy.Shortcut.UNDO));
        assertFalse(GboardGlobeDragRuntime.isDispatchingNativeAction());
        assertEquals(4, sentKeys.size());
        assertEquals(KeyEvent.KEYCODE_Z, sentKeys.get(1).getKeyCode());
    }

    @Test
    public void nativeUndoRedoPolicyRecognizesStockActionCodes() {
        assertEquals(GboardEditingShortcutPolicy.Shortcut.UNDO,
                GboardLongPressQuickActionsPolicy.nativeUndoRedoShortcut(-0x273d));
        assertEquals(GboardEditingShortcutPolicy.Shortcut.REDO,
                GboardLongPressQuickActionsPolicy.nativeUndoRedoShortcut(-0x27a3));
        assertEquals(-0x273d,
                GboardLongPressQuickActionsPolicy.nativeUndoRedoActionCode(
                        GboardEditingShortcutPolicy.Shortcut.UNDO));
        assertEquals(-0x27a3,
                GboardLongPressQuickActionsPolicy.nativeUndoRedoActionCode(
                        GboardEditingShortcutPolicy.Shortcut.REDO));
    }

    @Test
    public void globeDragRedoResetsDispatchGuardAndFallsBackToCtrlYOnNativeError() {
        EditText editText = new EditText(RuntimeEnvironment.getApplication());
        editText.setText("manual");
        editText.setSelection(6);
        EditorInfo info = new EditorInfo();
        info.packageName = "com.example.notes";
        info.fieldId = 708;
        List<KeyEvent> sentKeys = new ArrayList<>();
        InputConnection ic = editableInputConnection(editText, sentKeys);
        InputMethodService service = fakeService(ic, info);

        GboardGlobeDragPort throwingPort = fakeGlobePort((svc, shortcut) -> {
            throw new AssertionError("native redo boom");
        });
        assertTrue(GboardGlobeDragRuntime.performShortcut(
                throwingPort, new WeakReference<>(service),
                GboardEditingShortcutPolicy.Shortcut.REDO));
        assertFalse(GboardGlobeDragRuntime.isDispatchingNativeAction());
        assertEquals(4, sentKeys.size());
        assertEquals(KeyEvent.KEYCODE_Y, sentKeys.get(1).getKeyCode());
    }

    @Test
    public void runtimeHooksAndScriptUndoDegradeSafelyWhenServiceThrows() {
        InputMethodService throwingService = new InputMethodService() {
            @Override
            public InputConnection getCurrentInputConnection() {
                throw new IllegalStateException("ic exploded");
            }

            @Override
            public EditorInfo getCurrentInputEditorInfo() {
                throw new IllegalStateException("editor exploded");
            }
        };
        assertFalse(GboardLongPressQuickActionsRuntime.maybeHandleScriptUndoRedo(
                throwingService, GboardEditingShortcutPolicy.Shortcut.UNDO));
        assertFalse(GboardLongPressQuickActionsRuntime.maybeHandleScriptUndoRedo(
                throwingService, GboardEditingShortcutPolicy.Shortcut.REDO));
        assertFalse(GboardLongPressQuickActionsRuntime.maybeHandleInputEvent(
                throwingService, new Object()));
        Object rawMetadata = new Object();
        assertEquals(rawMetadata,
                GboardLongPressQuickActionsRuntime.maybePatchMetadata(rawMetadata, null));
    }

    private interface NativeDispatcher {
        boolean dispatch(InputMethodService service,
                GboardEditingShortcutPolicy.Shortcut shortcut) throws Throwable;
    }

    private static InputConnection editableInputConnection(
            EditText editText, List<KeyEvent> sentKeyEvents) {
        return new BaseInputConnection(editText, true) {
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

            @Override
            public boolean sendKeyEvent(KeyEvent event) {
                if (sentKeyEvents != null) {
                    sentKeyEvents.add(event);
                    return true;
                }
                return super.sendKeyEvent(event);
            }
        };
    }

    private static InputMethodService fakeService(InputConnection ic, EditorInfo info) {
        return new InputMethodService() {
            @Override
            public InputConnection getCurrentInputConnection() {
                return ic;
            }

            @Override
            public EditorInfo getCurrentInputEditorInfo() {
                return info;
            }
        };
    }

    private static GboardGlobeDragPort fakeGlobePort(NativeDispatcher dispatcher) {
        return new GboardGlobeDragPort() {
            @Override
            public boolean isGlobeView(View view) {
                return false;
            }

            @Override
            public Object patchGlobeMetadata(Object metadata, Object marker) {
                return null;
            }

            @Override
            public Object extractSoftKeyMetadata(Object softKeyView) {
                return null;
            }

            @Override
            public void observeBoundKey(Object metadata, View view) {
            }

            @Override
            public InputSignal inspectInputEvent(Object event, Object marker) {
                return null;
            }

            @Override
            public GestureSignal inspectGesture(Object actionType, Object entry, Object metadata) {
                return null;
            }

            @Override
            public TargetSignal inspectPointerTarget(Object softKeyView, Object metadata) {
                return null;
            }

            @Override
            public TargetSignal inspectTerminalTarget(Object metadata, int selectedCode) {
                return null;
            }

            @Override
            public boolean cancelScheduledLongPress(Object pointerTracker) {
                return false;
            }

            @Override
            public boolean dispatchNativeUndoRedo(
                    InputMethodService service,
                    GboardEditingShortcutPolicy.Shortcut shortcut) throws Throwable {
                return dispatcher.dispatch(service, shortcut);
            }
        };
    }
}
