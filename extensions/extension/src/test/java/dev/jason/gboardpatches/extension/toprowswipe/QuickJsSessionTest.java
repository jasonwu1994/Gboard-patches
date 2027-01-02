package dev.jason.gboardpatches.extension.toprowswipe;

import static org.junit.Assert.*;

import android.app.Activity;
import android.content.ClipboardManager;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "en-w375dp-h667dp-port-night-mdpi")
public class QuickJsSessionTest {
    @Test public void storageDeltaRespectsTheLatestQuotaWithoutDroppingKeys() {
        var session = new GboardTopRowSwipeStorage.Session("{\"keep\":\"v\",\"old\":\"old\"}", 8192);
        session.remove("old");
        session.set("added", "new");
        assertEquals("{\"old\":\"old\"}", session.changedEntries(true));
        assertEquals("{\"added\":\"new\"}", session.changedEntries(false));
        String latest = "{\"keep\":\"latest\",\"other\":\"b\",\"old\":\"old\"}";
        assertEquals("{\"keep\":\"latest\",\"other\":\"b\",\"added\":\"new\"}",
                GboardTopRowSwipeStorage.mergeChanges(latest,
                        GboardTopRowSwipeStorage.parseJsonStrict(session.changedEntries(true)),
                        GboardTopRowSwipeStorage.parseJsonStrict(session.changedEntries(false)), 4096));
        assertNull(session.mergeInto("{\"other\":\"" + "x".repeat(4080) + "\"}", 4096));
        var full = new java.util.LinkedHashMap<String, String>();
        for (int i = 0; i < 256; i++) full.put("k" + i, "v");
        var merged = session.mergeInto(GboardTopRowSwipeStorage.serializeJson(full), 8192);
        assertEquals(257, GboardTopRowSwipeStorage.parseJsonStrict(merged).size());
        var large = new GboardTopRowSwipeStorage.Session(merged, 3 * 1024 * 1024);
        String key = "鍵".repeat(128);
        String value = "x".repeat(1024 * 1024);
        large.set(key, value);
        var restored = new GboardTopRowSwipeStorage.Session(large.toJson(), 3 * 1024 * 1024);
        assertEquals(value, restored.get(key));
        assertEquals(258, restored.count());
    }

    @Test public void testLaunchFailureReEnablesTheEditorAndDetachedOwnerRejectsLateReports() throws Exception {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        var owner = new View(activity) {
            @Override public void addOnAttachStateChangeListener(OnAttachStateChangeListener listener) {
                throw new AssertionError("cannot attach");
            }
        };
        activity.setContentView(owner);
        var shown = new AtomicReference<QuickJsTestReport>();
        QuickJsTestReport.startTest(owner, () -> null, shown::set, "start");
        assertTrue(owner.isEnabled());
        assertNotNull(shown.get());
        View running = new View(activity);
        activity.setContentView(running);
        shown.set(null);
        var entered = new java.util.concurrent.CountDownLatch(1);
        var worker = new AtomicReference<Thread>();
        QuickJsTestReport.startTest(running, () -> {
            worker.set(Thread.currentThread());
            entered.countDown();
            try { Thread.sleep(5000); } catch (InterruptedException expected) { }
            return new QuickJsTestReport("late", "", null);
        }, shown::set, "detach");
        assertTrue(entered.await(2, java.util.concurrent.TimeUnit.SECONDS));
        activity.setContentView(new View(activity));
        worker.get().join(2000);
        assertFalse(worker.get().isAlive());
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        assertNull(shown.get());
    }

    @Test public void suspendedSessionPreservesNewerWritesAndDeletions() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        GboardTopRowSwipeSettings.writeJavaScriptStorageJson(activity,
                "{\"same\":\"old\",\"remove\":\"x\",\"changed\":\"old\",\"gone\":\"old\"}");
        var first = new QuickJsScriptEvaluator.SettingsTestHostEnvironment(activity, "", 0, 0, 4096, "");
        var second = new QuickJsScriptEvaluator.SettingsTestHostEnvironment(activity, "", 0, 0, 4096, "");
        second.storageSet("other", "b");
        second.storageSet("same", "latest");
        second.storageSet("changed", "latest");
        second.storageRemove("gone");
        second.persistIfDirty();
        GboardTopRowSwipeSettingsStore.editStorageEntry(activity, "user", "user", "manual");
        first.storageClear();
        first.storageSet("same", "stale");
        first.storageSet("gone", "stale");
        first.storageSet("added", "a");
        first.persistIfDirty();
        var saved = GboardTopRowSwipeStorage.parseJson(GboardTopRowSwipeSettings.readJavaScriptStorageJson(activity));
        assertEquals("manual", saved.get("user"));
        assertEquals("b", saved.get("other"));
        assertEquals("latest", saved.get("same"));
        assertEquals("latest", saved.get("changed"));
        assertNull(saved.get("gone"));
        assertNull(saved.get("remove"));
        assertEquals("a", saved.get("added"));
    }

    @Test public void failedSelectionRestoreStillEndsBatchEdit() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        class Editor extends android.view.inputmethod.BaseInputConnection {
            int end = 1;
            boolean finished;
            Editor() { super(new View(activity), false); }
            @Override public boolean beginBatchEdit() { return true; }
            @Override public boolean finishComposingText() { return true; }
            @Override public boolean endBatchEdit() { return finished = true; }
            @Override public android.view.inputmethod.ExtractedText getExtractedText(
                    android.view.inputmethod.ExtractedTextRequest request, int flags) {
                var snapshot = new android.view.inputmethod.ExtractedText();
                snapshot.text = "abc";
                snapshot.partialStartOffset = -1;
                snapshot.selectionStart = end == 1 ? 1 : 0;
                snapshot.selectionEnd = end;
                return snapshot;
            }
            @Override public boolean setSelection(int start, int to) {
                if (start != 0) throw new AssertionError("connection closed");
                end = to;
                return true;
            }
            @Override public boolean commitText(CharSequence text, int position) { return false; }
        }
        var editor = new Editor();
        assertFalse(new QuickJsEditorState("abc", 1, 1).replace(editor, "extracted", "abc", "out", () -> true));
        assertTrue(editor.finished);
    }

    @Test
    public void testEditorReportsSourceAndSelectionWithoutChangingOriginalInput() throws Exception {
        var editor = new QuickJsScriptEvaluator.SettingsTestHostEnvironment(null, "hi 😃", 5, 3, 1024, "😃");
        QuickJsSession session = editor.session();
        JSONObject info = new JSONObject(session.inputInfo());
        assertEquals("selection", info.getString("source"));
        assertTrue(info.getBoolean("isTest"));
        assertTrue(info.getBoolean("hasSelection"));
        assertEquals(2, info.getInt("length"));
        assertEquals("😃", new JSONObject(session.selectionJson()).getString("text"));
        assertFalse(session.editRange("[null,4,5]"));
        assertFalse(session.editRange("[null,1,99]"));
        assertTrue(session.editRange("[null,0,0]"));
        assertFalse(session.replaceUnchanged("bad"));
        assertTrue(session.editRange("[\"[name]\",1,5]"));
        assertEquals("name", new JSONObject(session.selectionJson()).getString("text"));
        assertEquals("[name]hi 😃", editor.changedText());
        assertEquals("selection", new JSONObject(session.inputInfo()).getString("source"));
    }

    @Test
    public void testEditorReplacesOnlyVerifiedTextAndPreservesTestIsolation() throws Exception {
        var first = new QuickJsScriptEvaluator.SettingsTestHostEnvironment(null, "abc", 1, 1, 1024, "abc");
        var second = new QuickJsScriptEvaluator.SettingsTestHostEnvironment(null, "abc", 1, 1, 1024, "");
        assertEquals("extracted", new JSONObject(first.session().inputInfo()).getString("source"));
        assertTrue(first.session().replaceUnchanged("hello"));
        assertFalse(first.session().replaceUnchanged("again"));
        assertEquals("hello", first.changedText());
        assertEquals("empty", new JSONObject(second.session().inputInfo()).getString("source"));
        assertTrue(second.session().replaceUnchanged("!"));
        assertEquals("a!bc", second.changedText());
        assertFalse(new QuickJsSession(null, "empty", "", false).trace("private"));
        first.session().trace("A".repeat(18000));
        assertEquals(16384, first.session().console().length());
        first.session().beginHttp("GET", 400, () -> 27);
        first.session().finishHttp("200", 13);
        assertEquals("#1  GET  ·  200\n13 / 400 ms  ·  27 B", first.session().httpDetails());
        assertEquals("", second.session().httpDetails());
        assertEquals(1, first.session().httpCount());
        assertEquals("", second.session().console());
        assertEquals(0, second.session().httpCount());
    }

    @Test public void testEditorHonorsKeyboardSnapshotLimitsAndSurrogateBoundaries() throws Exception {
        String limit = "x".repeat(GboardScriptUndoStack.MAX_TRACKED_TEXT_CHARS);
        var editor = new QuickJsScriptEvaluator.SettingsTestHostEnvironment(null, limit, 0, 0, 1024, limit);
        assertFalse(editor.editRange("!", 0, 1));
        assertNull(editor.changedText());
        assertTrue(editor.editRange(null, 0, 1));
        assertTrue(editor.editRange("!", 0, 1));
        var big = new QuickJsScriptEvaluator.SettingsTestHostEnvironment(null, limit + "!", 0, 0, 1024, "");
        var split = new QuickJsScriptEvaluator.SettingsTestHostEnvironment(null, "😀", 1, 1, 1024, "");
        for (var invalid : List.of(big, split)) {
            assertEquals("null", invalid.selectionJson());
            assertFalse(invalid.editRange(null, 0, 0));
            assertFalse(invalid.editRange("!", 0, 1));
            assertFalse(invalid.replaceUnchanged("!"));
            assertNull(invalid.changedText());
        }
    }

    @Test public void lostKeyboardAbortsExactlyOnceEvenWhenHostOrDismissThrows() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        var replies = new java.util.ArrayList<Integer>();
        var data = new QuickJsSession.Panel("choice", "", "", List.of("A"));
        var panel = new QuickJsResultPanel(activity, 0, data,
                () -> { throw new IllegalStateException("lost IME"); }, null,
                () -> { throw new IllegalStateException("detached"); }, replies::add);
        find(panel, "A").performClick();
        find(panel, "Cancel").performClick();
        assertEquals(List.of(QuickJsRun.ABORT), replies);
    }

    @Test public void timedOutOrInterruptedUiWritesAreNeverDispatchedLater() throws Exception {
        var called = new java.util.concurrent.atomic.AtomicInteger();
        for (boolean interrupt : new boolean[]{false, true}) {
            var result = new AtomicReference<Throwable>();
            var worker = new Thread(() -> {
                try {
                    QuickJsUiCall.invoke(new QuickJsRun.Clock(), 3000, interrupt ? 2500 : 40,
                            called::incrementAndGet);
                } catch (IllegalStateException failure) {
                    result.set(failure.getCause());
                }
            });
            worker.start();
            if (interrupt) worker.interrupt();
            worker.join(2000);
            assertFalse(worker.isAlive());
            assertTrue(interrupt ? result.get() instanceof InterruptedException
                    : result.get() instanceof java.util.concurrent.TimeoutException);
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
            assertEquals(0, called.get());
        }
    }

    @Test public void previewRequiresTheRealOriginalEvenInTestMode() throws Exception {
        for (boolean test : new boolean[]{false, true}) {
            var session = new QuickJsSession(null, "selection", "abc", test);
            String json = "{\"kind\":\"preview\",\"title\":\"\",\"original\":\"xyz\",\"items\":[\"ABC\"]}";
            assertThrows(IllegalArgumentException.class, () -> session.queuePanel(json));
            assertNull(session.panel());
            assertTrue(session.queuePanel(json.replace("xyz", "abc")));
        }
    }

    @Test
    public void queuedResultHasOneBoundedPayload() throws Exception {
        var session = new QuickJsSession(null, "empty", "", true);
        String header = "{\"kind\":\"picker\",\"title\":\"Title\",\"original\":\"\",\"items\":";
        assertFalse(session.queuePanel(header + "[]}"));
        assertFalse(session.queuePanel(header + "[\"  \"]}"));
        assertFalse(session.queuePanel(header + "[\"a\"," + "\"b\",".repeat(49) + "\"c\"]}"));
        assertFalse(session.queuePanel(header + "[\"" + "X".repeat(65537) + "\"]}"));
        assertTrue(session.queuePanel(header + "[\"One\",\"Two\"]}"));
        assertFalse(session.queuePanel(header + "[\"overwrite\"]}"));
        assertEquals(List.of("One", "Two"), session.panel().items());
    }

    @Test
    public void panelAppliesOneChoiceOrCancelsWithoutCommitting() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        var selection = new AtomicReference<String>();
        int[] closes = {0};
        var data = new QuickJsSession.Panel("picker", "Test", "", List.of("First", "Second"));
        var panel = new QuickJsResultPanel(activity, 1, data, () -> true,
                text -> { selection.set(text); return true; }, () -> closes[0]++);
        find(panel, "Cancel").performClick();
        assertNull(selection.get());
        assertEquals(1, closes[0]);
        find(panel, "Second").performClick();
        assertNull(selection.get());
        var next = new QuickJsResultPanel(activity, 1, data, () -> true,
                text -> { selection.set(text); return true; }, () -> closes[0]++);
        find(next, "Second").performClick();
        find(next, "First").performClick();
        assertEquals("Second", selection.get());
        assertEquals(2, closes[0]);
    }

    @Test
    public void stalePreviewStaysOpenForCopyAndTestLogsCanBeCopiedSeparately() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        int[] closes = {0};
        var data = new QuickJsSession.Panel("preview", "", "Old", List.of("New"));
        var panel = new QuickJsResultPanel(activity, 1, data, () -> true,
                text -> false, () -> closes[0]++);
        assertNotNull(find(panel, "Old"));
        find(panel, "Apply").performClick();
        assertEquals(0, closes[0]);
        assertEquals(View.VISIBLE, find(panel,
                "Could not verify the original text and selection. Nothing was applied.").getVisibility());
        find(panel, "Copy").performClick();
        ClipboardManager clips = activity.getSystemService(ClipboardManager.class);
        assertEquals("New", clips.getPrimaryClip().getItemAt(0).getText());
        assertEquals(1, closes[0]);
        var report = new QuickJsTestReport("Output", "INFO test", data);
        LinearLayout tools = new LinearLayout(activity);
        report.render(activity, new TextView(activity), tools);
        find(tools, "Copy console").performClick();
        assertEquals("INFO test", clips.getPrimaryClip().getItemAt(0).getText());
        find(tools, "Copy").performClick();
        assertEquals("Output\n\nConsole\nINFO test", clips.getPrimaryClip().getItemAt(0).getText());
    }

    @Test public void httpDetailsAreTestOnlyBoundedAndSeparatelyCopyable() {
        var live = new QuickJsSession(null, "empty", "", false);
        var test = new QuickJsSession(null, "empty", "", true);
        for (var session : List.of(test, live)) {
            for (int i = 0; i < 27; ++i) {
                session.beginHttp("POST", 300, () -> 9);
                session.finishHttp("HTTP_TIMEOUT", 301);
            }
        }
        var interrupted = new QuickJsSession(null, "empty", "", true);
        interrupted.beginHttp("GET", 500, () -> 13);
        String cancelled = interrupted.httpDetails();
        assertTrue(cancelled.contains("HTTP_CANCELLED"));
        assertTrue(cancelled.contains("/ 500 ms  ·  13 B"));
        interrupted.finishHttp("200", 501);
        assertEquals(cancelled, interrupted.httpDetails());
        assertEquals("", live.httpDetails());
        assertEquals(27, test.httpCount());
        assertTrue(test.httpDetails().contains("#24  POST"));
        assertFalse(test.httpDetails().contains("#25"));
        assertTrue(test.httpDetails().endsWith("… +3"));
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        var tools = new LinearLayout(activity);
        var result = new TextView(activity);
        new QuickJsTestReport("Private output", "Private console", null, test.httpDetails())
                .render(activity, result, tools);
        assertTrue(result.getText().toString().contains("301 / 300 ms"));
        find(tools, "Copy HTTP log").performClick();
        var clips = activity.getSystemService(ClipboardManager.class);
        assertEquals(test.httpDetails(), clips.getPrimaryClip().getItemAt(0).getText());
    }

    @Test public void questionsAreNotFinalResultsAndUseOptionIndexes() throws Exception {
        String json = "{\"kind\":\"choice\",\"title\":\"Pick\",\"items\":[\"same\",\"same\"]}";
        assertNull(QuickJsSession.Panel.parse(json, false));
        assertNull(QuickJsSession.Panel.parse(json.replace("same", " "), true));
        var data = QuickJsSession.Panel.parse(json, true);
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        var replies = new java.util.ArrayList<Integer>();
        var panel = new QuickJsResultPanel(activity, 1, data, () -> true, null, () -> {}, replies::add);
        var rows = (LinearLayout) ((android.widget.ScrollView) panel.getChildAt(1)).getChildAt(0);
        rows.getChildAt(1).performClick();
        rows.getChildAt(0).performClick();
        assertEquals(List.of(1), replies);
    }

    @Test public void keyboardReparentKeepsThePendingQuestionButPermanentDetachAbortsIt() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        var context = new android.view.ContextThemeWrapper(activity, android.R.style.Theme_Material);
        var root = new android.widget.FrameLayout(context);
        activity.setContentView(root);
        var question = new QuickJsSession.Panel("choice", "Title", "", List.of("First"));
        var replies = new java.util.ArrayList<Integer>();
        for (boolean remount : new boolean[]{true, false}) {
            var panel = new QuickJsResultPanel(context, 1, question, () -> true, null,
                    () -> {}, replies::add);
            root.addView(panel);
            root.removeView(panel);
            if (remount) root.addView(panel);
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
            if (remount) {
                assertTrue(replies.isEmpty());
                find(panel, "First").performClick();
                root.removeView(panel);
            }
        }
        assertEquals(List.of(0, QuickJsRun.ABORT), replies);
        activity.finish();
    }

    @Test public void confirmationButtonsCancelOrResumeAndDetachAborts() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        var question = new QuickJsSession.Panel("confirmation", "Title", "",
                List.of("Continue?"), "Yes", "Stop");
        var replies = new java.util.ArrayList<Integer>();
        for (String action : List.of("Stop", "Yes", "detach")) {
            var panel = new QuickJsResultPanel(activity, 1, question, () -> true, null, () -> {}, replies::add);
            activity.setContentView(panel);
            if (!action.equals("detach")) find(panel, action).performClick();
            activity.setContentView(new View(activity));
        }
        assertEquals(List.of(QuickJsRun.CANCEL, 0, QuickJsRun.ABORT), replies);
    }

    private static TextView find(View root, String text) {
        if (root instanceof TextView label && text.contentEquals(label.getText())) return label;
        if (root instanceof ViewGroup children) {
            for (int i = 0; i < children.getChildCount(); i++) {
                TextView found = find(children.getChildAt(i), text);
                if (found != null) return found;
            }
        }
        return null;
    }
}
