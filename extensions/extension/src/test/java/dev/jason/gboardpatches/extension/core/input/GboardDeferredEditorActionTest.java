package dev.jason.gboardpatches.extension.core.input;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.inputmethodservice.InputMethodService;
import android.os.Looper;
import android.view.View;
import android.view.inputmethod.BaseInputConnection;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import dev.jason.gboardpatches.extension.editingaccesspoints.GboardEditingAccessPointsRuntime;
import dev.jason.gboardpatches.extension.toprowswipe.GboardScriptUndoStack;
import java.time.Duration;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.ConscryptMode;
import org.robolectric.annotation.LooperMode;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, manifest = Config.NONE)
@ConscryptMode(ConscryptMode.Mode.OFF)
@LooperMode(LooperMode.Mode.PAUSED)
public class GboardDeferredEditorActionTest {
    @Test public void activeEditorReceivesOneCutAfterDelay() {
        ProbeIme ime = queueCut();
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1));
        assertEquals(1, ime.cuts);
    }

    @Test public void undoAndRedoCancelEvenWhenHandledByTheHost() {
        for (boolean undo : new boolean[] {true, false}) {
            ProbeIme ime = queueCut();
            assertFalse(undo ? GboardScriptUndoStack.tryUndo(ime) : GboardScriptUndoStack.tryRedo(ime));
            assertNoCut(ime);
        }
    }

    @Test public void lifecycleResetCancelsEvenWhenEditorObjectsAreReused() {
        ProbeIme ime = queueCut();
        GboardEditingAccessPointsRuntime.end();
        assertNoCut(ime);
    }

    @Test public void finishedInputCancelsWithoutToolbarCallbacks() {
        ProbeIme ime = queueCut();
        ime.started = false;
        assertNoCut(ime);
    }

    @Test public void inputStateFailureDuringDeferredReadDoesNotEscapeOrCut() {
        ProbeIme ime = queueCut();
        ime.onRead = () -> ime.failStateLookup = true;
        assertNoCut(ime);
    }

    @Test public void editorInfoChangeCancelsEvenWithSameConnection() {
        ProbeIme ime = queueCut();
        ime.info = new EditorInfo();
        assertNoCut(ime);
    }

    @Test public void newerActionDuringSelectionReadStopsStaleSelectAll() {
        ProbeIme ime = new ProbeIme();
        ime.onRead = () -> GboardEditorActions.perform(ime, android.R.id.paste, false, () -> true);
        assertFalse(GboardEditorActions.perform(ime, android.R.id.cut, true, () -> true));
        assertFalse(ime.selected);
        assertNoCut(ime);
    }

    private static ProbeIme queueCut() {
        ProbeIme ime = new ProbeIme();
        assertTrue(GboardEditorActions.perform(ime, android.R.id.cut, true, () -> true));
        assertTrue(ime.selected);
        assertEquals(0, ime.cuts);
        return ime;
    }

    private static void assertNoCut(ProbeIme ime) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1));
        assertEquals(0, ime.cuts);
    }

    public static class ProbeIme extends InputMethodService {
        EditorInfo info = new EditorInfo();
        boolean started = true;
        boolean selected;
        boolean failStateLookup;
        int cuts;
        Runnable onRead = () -> {};
        final InputConnection connection;

        public ProbeIme() {
            attachBaseContext(RuntimeEnvironment.getApplication());
            info.inputType = android.text.InputType.TYPE_CLASS_TEXT;
            connection = new BaseInputConnection(new View(this), true) {
                @Override public CharSequence getSelectedText(int flags) {
                    onRead.run();
                    return selected ? "same text" : null;
                }

                @Override public boolean performContextMenuAction(int id) {
                    if (id == android.R.id.selectAll) selected = true;
                    if (id == android.R.id.cut) cuts++;
                    return true;
                }
            };
        }

        @Override public boolean getCurrentInputStarted() {
            if (failStateLookup) throw new IllegalStateException("editor is gone");
            return started;
        }
        @Override public InputConnection getCurrentInputConnection() { return connection; }
        @Override public EditorInfo getCurrentInputEditorInfo() { return info; }
    }
}
