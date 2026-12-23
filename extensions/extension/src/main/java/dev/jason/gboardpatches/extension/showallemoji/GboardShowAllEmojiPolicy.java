package dev.jason.gboardpatches.extension.showallemoji;

import android.icu.lang.UCharacter;
import android.icu.lang.UProperty;

/** Decides which renderable checks may be answered with "yes" on behalf of the system font. */
public final class GboardShowAllEmojiPolicy {
    private static final int ZERO_WIDTH_JOINER = 0x200D;
    private static final int EMOJI_PRESENTATION = 0xFE0F;
    private static final int KEYCAP = 0x20E3;

    private GboardShowAllEmojiPolicy() {
    }

    /**
     * True when the whole text is one emoji sequence. Gboard runs the same check for ordinary
     * characters, such as rare kana and the visible space sign, and those keep the font's answer.
     *
     * <p>Code points reserved for future emoji already carry the Extended_Pictographic property,
     * so emoji newer than the device's Unicode data are recognised as well.
     */
    public static boolean isEmojiText(String text) {
        if (text == null || text.isEmpty()) {
            return false;
        }
        boolean hasEmojiBase = false;
        for (int index = 0; index < text.length(); ) {
            int codePoint = text.codePointAt(index);
            index += Character.charCount(codePoint);
            if (codePoint == KEYCAP || isRegionalIndicator(codePoint)
                    || UCharacter.hasBinaryProperty(codePoint, UProperty.EXTENDED_PICTOGRAPHIC)) {
                hasEmojiBase = true;
            } else if (!isSequencePart(codePoint)) {
                return false;
            }
        }
        return hasEmojiBase;
    }

    private static boolean isRegionalIndicator(int codePoint) {
        return codePoint >= 0x1F1E6 && codePoint <= 0x1F1FF;
    }

    private static boolean isSequencePart(int codePoint) {
        return codePoint == ZERO_WIDTH_JOINER
                || codePoint == EMOJI_PRESENTATION
                || (codePoint >= 0x1F3FB && codePoint <= 0x1F3FF)
                || (codePoint >= 0xE0020 && codePoint <= 0xE007F)
                || (codePoint >= '0' && codePoint <= '9')
                || codePoint == '#'
                || codePoint == '*';
    }
}
