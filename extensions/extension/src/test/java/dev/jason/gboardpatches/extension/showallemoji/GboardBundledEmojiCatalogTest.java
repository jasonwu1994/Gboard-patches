package dev.jason.gboardpatches.extension.showallemoji;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.ConscryptMode;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;
import java.util.List;
import java.util.Map;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, manifest = Config.NONE)
@ConscryptMode(ConscryptMode.Mode.OFF)
public class GboardBundledEmojiCatalogTest {
    private static final String FACES = "\uD83D\uDE00\n\u2764\uFE0F\n";
    private static final String PEOPLE =
            "\uD83D\uDC4D,\uD83D\uDC4D,\uD83D\uDC4D\uD83C\uDFFB,\uD83D\uDC4D\uD83C\uDFFF\r\n"
                    + "\uD83E\uDDD1,\uD83E\uDDD1,\uD83D\uDC68,\uD83D\uDC69\r\n";
    private static final String OLD_PEOPLE = "\uD83D\uDC4D\n\uD83D\uDC68\n\uD83D\uDC69\n";

    @Test
    public void otherWordListsAreIgnored() throws IOException {
        assertTrue(parse("Abel,able\nAdam,atom\n").isEmpty());
        assertTrue(parse("").isEmpty());
    }

    @Test
    public void countsPanelEntriesAndVariantsSeparately() throws IOException {
        GboardBundledEmojiCatalog catalog = GboardBundledEmojiCatalog.merge(
                List.of(parse(FACES), parse(PEOPLE)));

        GboardBundledEmojiCatalog.Missing missing = catalog.findMissing(
                text -> !text.startsWith("\uD83D\uDC4D"));

        assertEquals(4, missing.checkedCount);
        assertEquals(1, missing.emoji.size());
        assertEquals("\uD83D\uDC4D", missing.emoji.get(0).emoji);
        assertTrue(missing.contains("\uD83D\uDC4D"));
        assertEquals(3, missing.countWithVariants);
        assertEquals(0, catalog.findMissing(text -> true).countWithVariants);
    }

    @Test
    public void neighborsFollowThePanelAndStopAtTheCategoryEdge() throws IOException {
        GboardBundledEmojiCatalog.Missing missing = GboardBundledEmojiCatalog.merge(
                List.of(parse(OLD_PEOPLE), parse(FACES + "\uD83E\uDEEB\n"),
                        parse(PEOPLE))).findMissing(text -> false);

        assertNeighbors(missing.emoji.get(0), null, "\u2764\uFE0F");
        assertNeighbors(missing.emoji.get(1), "\uD83D\uDE00", "\uD83E\uDEEB");
        assertNeighbors(missing.emoji.get(2), "\u2764\uFE0F", null);
        assertNeighbors(missing.emoji.get(3), null, "\uD83E\uDDD1");
    }

    private static void assertNeighbors(
            GboardBundledEmojiCatalog.Entry entry, String before, String after) {
        assertEquals(before, entry.before);
        assertEquals(after, entry.after);
    }

    @Test
    public void olderEditionOfACategoryIsNotCountedTwice() throws IOException {
        GboardBundledEmojiCatalog catalog = GboardBundledEmojiCatalog.merge(
                List.of(parse(OLD_PEOPLE), parse(FACES), parse(PEOPLE)));

        assertEquals(4, catalog.findMissing(text -> true).checkedCount);
    }

    private static Map<String, List<String>> parse(String text) throws IOException {
        return GboardBundledEmojiCatalog.parse(new BufferedReader(new StringReader(text)));
    }
}
