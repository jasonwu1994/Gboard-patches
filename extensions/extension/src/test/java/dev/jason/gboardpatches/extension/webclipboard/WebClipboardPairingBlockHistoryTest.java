package dev.jason.gboardpatches.extension.webclipboard;

import org.junit.Assert;
import org.junit.Test;

import java.util.List;

public final class WebClipboardPairingBlockHistoryTest {
    private static final long NOW_MS = 1_700_000_000_000L;
    private static final long HOUR_MS = 60L * 60L * 1_000L;

    @Test
    public void recordsANewSourceWithOneBlock() {
        String serialized = WebClipboardPairingBlockHistory.recordBlock("", "192.168.1.20", NOW_MS);

        List<WebClipboardPairingBlockHistory.Entry> entries =
                WebClipboardPairingBlockHistory.parse(serialized, NOW_MS);

        Assert.assertEquals(1, entries.size());
        Assert.assertEquals("192.168.1.20", entries.get(0).source);
        Assert.assertEquals(1, entries.get(0).blockCount);
        Assert.assertEquals(NOW_MS, entries.get(0).firstBlockedAtMs);
        Assert.assertEquals(NOW_MS, entries.get(0).lastBlockedAtMs);
    }

    @Test
    public void repeatedBlocksOfOneSourceAreCountedOnOneEntry() {
        String serialized = WebClipboardPairingBlockHistory.recordBlock(null, "10.0.0.7", NOW_MS);
        serialized = WebClipboardPairingBlockHistory.recordBlock(
                serialized, "10.0.0.7", NOW_MS + 120_000L);
        serialized = WebClipboardPairingBlockHistory.recordBlock(
                serialized, "10.0.0.7", NOW_MS + 240_000L);

        List<WebClipboardPairingBlockHistory.Entry> entries =
                WebClipboardPairingBlockHistory.parse(serialized, NOW_MS + 240_000L);

        Assert.assertEquals(1, entries.size());
        Assert.assertEquals(3, entries.get(0).blockCount);
        Assert.assertEquals(NOW_MS, entries.get(0).firstBlockedAtMs);
        Assert.assertEquals(NOW_MS + 240_000L, entries.get(0).lastBlockedAtMs);
    }

    @Test
    public void entriesAreListedMostRecentFirst() {
        String serialized = WebClipboardPairingBlockHistory.recordBlock("", "10.0.0.1", NOW_MS);
        serialized = WebClipboardPairingBlockHistory.recordBlock(
                serialized, "2001:db8:1:2::/64", NOW_MS + 2_000L);
        serialized = WebClipboardPairingBlockHistory.recordBlock(
                serialized, "10.0.0.3", NOW_MS + 1_000L);

        List<WebClipboardPairingBlockHistory.Entry> entries =
                WebClipboardPairingBlockHistory.parse(serialized, NOW_MS + 2_000L);

        Assert.assertEquals("2001:db8:1:2::/64", entries.get(0).source);
        Assert.assertEquals("10.0.0.3", entries.get(1).source);
        Assert.assertEquals("10.0.0.1", entries.get(2).source);
    }

    @Test
    public void entriesAreKeptForLessThanTwentyFourHours() {
        String serialized = WebClipboardPairingBlockHistory.recordBlock("", "10.0.0.1", NOW_MS);

        Assert.assertEquals(1, WebClipboardPairingBlockHistory
                .parse(serialized, NOW_MS + 24L * HOUR_MS - 1L).size());
        Assert.assertTrue(WebClipboardPairingBlockHistory
                .parse(serialized, NOW_MS + 24L * HOUR_MS).isEmpty());
    }

    @Test
    public void recordingABlockDropsExpiredEntries() {
        String serialized = WebClipboardPairingBlockHistory.recordBlock("", "10.0.0.1", NOW_MS);
        serialized = WebClipboardPairingBlockHistory.recordBlock(
                serialized, "10.0.0.2", NOW_MS + 25L * HOUR_MS);

        Assert.assertFalse(serialized.contains("10.0.0.1"));
        Assert.assertTrue(serialized.contains("10.0.0.2"));
    }

    @Test
    public void anExpiredSourceStartsAgainFromOneBlock() {
        String serialized = WebClipboardPairingBlockHistory.recordBlock("", "10.0.0.1", NOW_MS);
        serialized = WebClipboardPairingBlockHistory.recordBlock(
                serialized, "10.0.0.1", NOW_MS + 25L * HOUR_MS);

        List<WebClipboardPairingBlockHistory.Entry> entries =
                WebClipboardPairingBlockHistory.parse(serialized, NOW_MS + 25L * HOUR_MS);

        Assert.assertEquals(1, entries.size());
        Assert.assertEquals(1, entries.get(0).blockCount);
        Assert.assertEquals(NOW_MS + 25L * HOUR_MS, entries.get(0).firstBlockedAtMs);
    }

    @Test
    public void entriesDatedInTheFutureAreDropped() {
        String serialized = WebClipboardPairingBlockHistory.recordBlock(
                "", "10.0.0.1", NOW_MS + 2L * HOUR_MS);

        Assert.assertTrue(WebClipboardPairingBlockHistory.parse(serialized, NOW_MS).isEmpty());
    }

    @Test
    public void recordIsCappedAndKeepsTheMostRecentSources() {
        String serialized = "";
        int total = WebClipboardPairingBlockHistory.MAX_ENTRIES + 10;
        for (int index = 0; index < total; index++) {
            serialized = WebClipboardPairingBlockHistory.recordBlock(
                    serialized, "10.0." + (index / 256) + "." + (index % 256), NOW_MS + index);
        }

        List<WebClipboardPairingBlockHistory.Entry> entries =
                WebClipboardPairingBlockHistory.parse(serialized, NOW_MS + total);

        Assert.assertEquals(WebClipboardPairingBlockHistory.MAX_ENTRIES, entries.size());
        Assert.assertEquals("10.0.0." + (total - 1), entries.get(0).source);
        Assert.assertFalse(serialized.contains("10.0.0.0\t"));
    }

    @Test
    public void malformedLinesAreIgnored() {
        String good = "10.0.0.1\t2\t" + (NOW_MS - 1_000L) + "\t" + NOW_MS;
        String serialized = String.join("\n",
                "",
                "garbage",
                "10.0.0.2\t1\t" + NOW_MS,
                "10.0.0.3\tx\t" + NOW_MS + "\t" + NOW_MS,
                "10.0.0.4\t0\t" + NOW_MS + "\t" + NOW_MS,
                "10.0.0.5\t-3\t" + NOW_MS + "\t" + NOW_MS,
                "10.0.0.6\t1\t" + NOW_MS + "\t" + (NOW_MS - 5L),
                "10.0.0.7\t1\t0\t" + NOW_MS,
                "10.0.0.8\t1\t" + NOW_MS + "\t" + NOW_MS + "\textra",
                "<script>\t1\t" + NOW_MS + "\t" + NOW_MS,
                "a".repeat(65) + "\t1\t" + NOW_MS + "\t" + NOW_MS,
                "10.0.0.9\t99999999999\t" + NOW_MS + "\t" + NOW_MS,
                good);

        List<WebClipboardPairingBlockHistory.Entry> entries =
                WebClipboardPairingBlockHistory.parse(serialized, NOW_MS);

        Assert.assertEquals(1, entries.size());
        Assert.assertEquals("10.0.0.1", entries.get(0).source);
        Assert.assertEquals(2, entries.get(0).blockCount);
    }

    @Test
    public void duplicateSourceLinesKeepOnlyTheFirst() {
        String serialized = "10.0.0.1\t2\t" + NOW_MS + "\t" + NOW_MS
                + "\n10.0.0.1\t9\t" + NOW_MS + "\t" + NOW_MS;

        List<WebClipboardPairingBlockHistory.Entry> entries =
                WebClipboardPairingBlockHistory.parse(serialized, NOW_MS);

        Assert.assertEquals(1, entries.size());
        Assert.assertEquals(2, entries.get(0).blockCount);
    }

    @Test
    public void oversizedOrMissingRecordParsesAsEmpty() {
        Assert.assertTrue(WebClipboardPairingBlockHistory.parse(null, NOW_MS).isEmpty());
        Assert.assertTrue(WebClipboardPairingBlockHistory.parse("", NOW_MS).isEmpty());
        Assert.assertTrue(WebClipboardPairingBlockHistory
                .parse("x".repeat(1_000_000), NOW_MS).isEmpty());
    }

    @Test
    public void unusableSourceOrTimeIsNotRecorded() {
        String existing = WebClipboardPairingBlockHistory.recordBlock("", "10.0.0.1", NOW_MS);

        Assert.assertEquals(existing,
                WebClipboardPairingBlockHistory.recordBlock(existing, null, NOW_MS));
        Assert.assertEquals(existing,
                WebClipboardPairingBlockHistory.recordBlock(existing, "", NOW_MS));
        Assert.assertEquals(existing,
                WebClipboardPairingBlockHistory.recordBlock(existing, "bad\tsource", NOW_MS));
        Assert.assertEquals(existing,
                WebClipboardPairingBlockHistory.recordBlock(existing, "bad\nsource", NOW_MS));
        Assert.assertEquals("",
                WebClipboardPairingBlockHistory.recordBlock("", "10.0.0.1", 0L));
    }

    @Test
    public void blockWithoutAUsableTimeLeavesTheRecordUntouched() {
        String existing = WebClipboardPairingBlockHistory.recordBlock("", "10.0.0.1", NOW_MS);

        // Without a time there is nothing to judge the kept entries against.
        Assert.assertEquals(existing,
                WebClipboardPairingBlockHistory.recordBlock(existing, "10.0.0.2", 0L));
        Assert.assertEquals(existing,
                WebClipboardPairingBlockHistory.recordBlock(existing, "10.0.0.2", -1L));
        Assert.assertEquals("",
                WebClipboardPairingBlockHistory.recordBlock(null, "10.0.0.2", -1L));
    }

    @Test
    public void blockCountStopsAtItsCeiling() {
        String serialized = "10.0.0.1\t1000000\t" + NOW_MS + "\t" + NOW_MS;

        serialized = WebClipboardPairingBlockHistory.recordBlock(serialized, "10.0.0.1", NOW_MS);

        Assert.assertEquals(1_000_000,
                WebClipboardPairingBlockHistory.parse(serialized, NOW_MS).get(0).blockCount);
    }
}
