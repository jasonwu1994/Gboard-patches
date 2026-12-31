package dev.jason.gboardpatches.extension.toprowswipe;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.os.Looper;
import android.widget.ListView;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import dev.jason.gboardpatches.extension.toprowswipe.QuickJsErrorHistory.Entry;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public final class QuickJsErrorHistoryTest {
    private Activity activity;

    @Before
    public void setUp() throws Exception {
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        QuickJsErrorHistory.clear(activity);
    }

    @After
    public void tearDown() throws Exception {
        QuickJsErrorHistory.clear(activity);
        activity.finish();
    }

    private static Entry entry(long timestamp, String label) {
        return new Entry(timestamp, true, label,
                "Global.js:3:5\nReferenceError: missing\nAction.js:12:2", 41, 1500);
    }

    @Test public void fullDiagnosticsQueueDoesNotCrashSettingsOrEraseHistory() throws Exception {
        QuickJsErrorHistory.append(activity, entry(System.currentTimeMillis(), "saved"));
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var drained = new CountDownLatch(QuickJsErrorHistory.MAX_ENTRIES);
        QuickJsErrorHistory.execute(() -> {
            entered.countDown();
            try {
                release.await(5, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        try {
            assertTrue(entered.await(2, TimeUnit.SECONDS));
            for (int i = 0; i < QuickJsErrorHistory.MAX_ENTRIES; i++) {
                QuickJsErrorHistory.execute(drained::countDown);
            }
            QuickJsErrorHistoryDialog.show(activity);
            assertEquals(1, QuickJsErrorHistory.read(activity).size());
        } finally {
            release.countDown();
            assertTrue(drained.await(3, TimeUnit.SECONDS));
        }
    }

    @Test
    public void storesOnlyRecentErrorsInDescendingOrderAcrossBothSources() throws Exception {
        long now = System.currentTimeMillis();
        assertFalse(entry(now, "").current(now + QuickJsErrorHistory.WINDOW_MS));
        assertTrue(entry(now, "").current(now + QuickJsErrorHistory.WINDOW_MS - 1));
        QuickJsErrorHistory.append(activity, entry(now + 60000, "future"));
        QuickJsErrorHistory.append(activity, entry(now - QuickJsErrorHistory.WINDOW_MS, "old"));
        QuickJsErrorHistory.append(activity, entry(now, "editor"));
        QuickJsErrorHistory.appendKeyboardError(activity, entry(now - 1, "panel").toBundle());
        List<Entry> saved = QuickJsErrorHistory.read(activity);
        assertEquals(2, saved.size());
        assertEquals("editor", saved.get(0).action);
        assertTrue(saved.get(0).test);
        assertFalse(saved.get(1).test);
        assertEquals("panel", saved.get(1).action);
        assertEquals(1500, saved.get(1).timeoutMs);
        assertEquals(41, saved.get(1).elapsedMs);
    }

    @Test
    public void recoversFromPartialFilesAndPrunesExpiredContentOnRead() throws Exception {
        var path = activity.getNoBackupFilesDir().toPath().resolve("snippets-errors.bin");
        java.nio.file.Files.write(path, new byte[] {1, 2});
        long now = System.currentTimeMillis();
        QuickJsErrorHistory.append(activity, entry(now, "Recovered"));
        assertEquals("Recovered", QuickJsErrorHistory.read(activity).get(0).action);
        try (java.io.RandomAccessFile file = new java.io.RandomAccessFile(path.toFile(), "rw")) {
            file.seek(8);
            file.writeLong(now - QuickJsErrorHistory.WINDOW_MS);
        }
        assertTrue(QuickJsErrorHistory.read(activity).isEmpty());
        assertFalse(java.nio.file.Files.exists(path));
    }

    @Test
    public void upgradesExistingHistoryAndKeepsScriptIdsAcrossKeyboardAndEditor() throws Exception {
        var path = activity.getNoBackupFilesDir().toPath().resolve("snippets-errors.bin");
        long now = System.currentTimeMillis();
        try (var out = new java.io.DataOutputStream(java.nio.file.Files.newOutputStream(path))) {
            out.writeInt(1);
            out.writeInt(1);
            out.writeLong(now - 1000);
            out.writeBoolean(true);
            out.writeUTF("previous");
            out.writeUTF("Global.js:3");
            out.writeLong(10);
            out.writeLong(1000);
        }
        Entry entry = new Entry(now, false, "action", "named.js:1", "stable-id", 10, 1000);
        QuickJsErrorHistory.appendKeyboardError(activity, entry.toBundle());
        List<Entry> entries = QuickJsErrorHistory.read(activity);
        assertEquals(2, entries.size());
        assertEquals("stable-id", entries.get(0).globalId);
        assertEquals("", entries.get(1).globalId);
        assertEquals("Global.js:3", entries.get(1).error);
    }

    @Test
    public void detailOpensTheRecordedIdEvenIfTheScriptWasRenamed() throws Exception {
        Entry entry = new Entry(System.currentTimeMillis(), false, "Action", "old.js:2",
                "stable", 20, 1000);
        QuickJsErrorHistory.appendKeyboardError(activity, entry.toBundle());
        var opened = new java.util.ArrayList<String>();
        QuickJsErrorHistoryDialog.show(activity, "stable"::equals, opened::add);
        ListView list = awaitDialog().findViewById(android.R.id.list);
        list.performItemClick(null, 0, 0);
        AlertDialog detail = ShadowAlertDialog.getLatestAlertDialog();
        detail.getButton(AlertDialog.BUTTON_NEUTRAL).performClick();
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals(List.of("stable"), opened);
    }

    @Test
    public void capsHistoryAndIgnoresMissingMessages() throws Exception {
        long now = System.currentTimeMillis();
        QuickJsErrorHistory.appendKeyboardError(activity, new android.os.Bundle());
        assertTrue(QuickJsErrorHistory.read(activity).isEmpty());
        for (int i = 0; i < 102; i++) {
            QuickJsErrorHistory.append(activity, entry(now - 102 + i, "Action " + i));
        }
        List<Entry> saved = QuickJsErrorHistory.read(activity);
        assertEquals(100, saved.size());
        assertEquals("Action 101", saved.get(0).action);
        assertEquals("Action 2", saved.get(99).action);
    }

    @Test
    public void copiesOneOrAllAsSensitiveTextAndConfirmsClear() throws Exception {
        long now = System.currentTimeMillis();
        QuickJsErrorHistory.append(activity, entry(now - 1, "Other action"));
        QuickJsErrorHistory.appendKeyboardError(activity, entry(now, "Active action").toBundle());
        QuickJsErrorHistoryDialog.show(activity);
        AlertDialog listDialog = awaitDialog();
        ListView list = listDialog.findViewById(android.R.id.list);
        assertEquals(2, list.getCount());
        list.performItemClick(null, 0, 0);
        AlertDialog detail = ShadowAlertDialog.getLatestAlertDialog();
        detail.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        ClipboardManager clipboard = activity.getSystemService(ClipboardManager.class);
        ClipData one = clipboard.getPrimaryClip();
        assertTrue(one.getDescription().getExtras().getBoolean("android.content.extra.IS_SENSITIVE"));
        String text = one.getItemAt(0).getText().toString();
        assertTrue(text.contains("Active action"));
        assertFalse(text.contains("Other action"));
        assertTrue(text.contains("Global.js:3:5\nReferenceError: missing\nAction.js:12:2"));
        assertTrue(text.contains("1500"));
        detail.dismiss();
        listDialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        String all = clipboard.getPrimaryClip().getItemAt(0).getText().toString();
        assertTrue(all.startsWith(text));
        assertTrue(all.contains("Other action"));
        listDialog.getButton(AlertDialog.BUTTON_NEUTRAL).performClick();
        AlertDialog confirmation = ShadowAlertDialog.getLatestAlertDialog();
        assertEquals(2, QuickJsErrorHistory.read(activity).size());
        confirmation.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        shadowOf(Looper.getMainLooper()).idle();
        awaitDialog();
        assertTrue(QuickJsErrorHistory.read(activity).isEmpty());
    }

    @Test public void brokenRecycledRowCannotCrashTheListOrExposeOldText() throws Exception {
        QuickJsErrorHistory.append(activity, entry(System.currentTimeMillis(), "current"));
        QuickJsErrorHistoryDialog.show(activity);
        ListView list = awaitDialog().findViewById(android.R.id.list);
        var broken = new android.widget.TextView(activity) {
            @Override public void setMaxLines(int max) { throw new AssertionError("detached"); }
        };
        broken.setText("previous diagnostic");
        var row = list.getAdapter().getView(0, broken, list);
        assertTrue(row != null && row != broken);
        assertTrue(list.getAdapter().getView(0, row, list) instanceof android.widget.TextView);
    }

    private AlertDialog awaitDialog() throws InterruptedException {
        CountDownLatch loaded = new CountDownLatch(1);
        QuickJsErrorHistory.execute(loaded::countDown);
        assertTrue(loaded.await(5, TimeUnit.SECONDS));
        shadowOf(Looper.getMainLooper()).idle();
        return ShadowAlertDialog.getLatestAlertDialog();
    }
}
