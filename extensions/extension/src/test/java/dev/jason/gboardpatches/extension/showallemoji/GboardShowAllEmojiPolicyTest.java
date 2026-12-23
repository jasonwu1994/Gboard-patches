package dev.jason.gboardpatches.extension.showallemoji;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.ConscryptMode;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, manifest = Config.NONE)
@ConscryptMode(ConscryptMode.Mode.OFF)
public class GboardShowAllEmojiPolicyTest {
    @Test
    public void recognisesEmojiSequences() {
        String[] emoji = {
                "\u2764\uFE0F",
                "\uD83D\uDE00",
                "\u2764\uFE0F\u200D\uD83D\uDD25",
                "\uD83D\uDC4D\uD83C\uDFFD",
                "\uD83C\uDDF9\uD83C\uDDFC",
                "1\uFE0F\u20E3",
                "\uD83C\uDFF4\uDB40\uDC67\uDB40\uDC62\uDB40\uDC7F",
        };
        for (String text : emoji) {
            assertTrue(GboardEmojiImageLoader.imageName(text),
                    GboardShowAllEmojiPolicy.isEmojiText(text));
        }
    }

    @Test
    public void recognisesEmojiNewerThanTheDevice() {
        // Unicode 18 additions; the device in this test only knows Unicode 14.
        for (int codePoint : new int[] {
                0x1FAEB, 0x1FAFA, 0x1FAF9, 0x1FA8B, 0x1FACC, 0x1FADD, 0x1F6D9, 0x1FA8D, 0x1FA8C}) {
            assertTrue(Integer.toHexString(codePoint),
                    GboardShowAllEmojiPolicy.isEmojiText(new String(Character.toChars(codePoint))));
        }
    }

    @Test
    public void ordinaryCharactersKeepTheFontResult() {
        // Checks made by the handwriting and Japanese keyboards.
        String[] others = {null, "", "1", "#", "A", "\u2423", "\uD82C\uDC01", "\uD80C\uDCF1",
                "\u7947\uDB40\uDD00", "\uD83D\uDE00A", "\uFE0F", "\u200D"};
        for (String text : others) {
            assertFalse(String.valueOf(text), GboardShowAllEmojiPolicy.isEmojiText(text));
        }
    }
}
