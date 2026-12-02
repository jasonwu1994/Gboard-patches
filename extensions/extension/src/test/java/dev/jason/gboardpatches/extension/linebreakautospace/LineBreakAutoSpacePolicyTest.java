package dev.jason.gboardpatches.extension.linebreakautospace;

import static dev.jason.gboardpatches.extension.linebreakautospace.LineBreakAutoSpacePolicy.Action.INSERT_SPACE;
import static dev.jason.gboardpatches.extension.linebreakautospace.LineBreakAutoSpacePolicy.Action.MOVE_SPACE;
import static dev.jason.gboardpatches.extension.linebreakautospace.LineBreakAutoSpacePolicy.Action.NONE;
import static dev.jason.gboardpatches.extension.linebreakautospace.LineBreakAutoSpacePolicy.autoSpaceAfterPunctuation;
import static dev.jason.gboardpatches.extension.linebreakautospace.LineBreakAutoSpacePolicy.decide;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import org.junit.Test;

public class LineBreakAutoSpacePolicyTest {
    @Test public void letterBeforePunctuationAddsSpaceOnlyBeforeLineBreaks() {
        for (String typed : new String[] {".", ",", "?", "!"}) {
            assertEquals(INSERT_SPACE, decide("lo" + typed, "\nNext", false));
        }
        assertEquals(INSERT_SPACE, decide("lo.", "\r\nNext", false));
        assertEquals(INSERT_SPACE, decide("lo.", "\r", false));
        assertEquals(NONE, decide("lo.", "", false));
        assertEquals(NONE, decide("lo.", " \n", false));
        assertEquals(NONE, decide("lo.", "x", false));
        assertEquals(NONE, decide("lo.", null, false));
    }

    @Test public void digitsAndOtherSymbolsBeforePunctuationNeverAddSpace() {
        assertEquals(NONE, decide(" 3.", "\n", false));
        assertEquals(NONE, decide(" 1,", "\n", false));
        for (String before : new String[] {"o).", "o\".", "o:.", "o-.", "o .", "\n.", "."}) {
            assertEquals(before, NONE, decide(before, "\n", false));
        }
        assertEquals(NONE, decide("lo:", "\n", false));
    }

    @Test public void repeatedPunctuationMovesOnlyOurOwnSpace() {
        assertEquals(INSERT_SPACE, decide("t..", "\n", false));
        assertEquals(INSERT_SPACE, decide("t?!", "\n", false));
        assertEquals(MOVE_SPACE, decide(". .", "\n", true));
        assertEquals(MOVE_SPACE, decide("? !", "\n", true));
        assertEquals(NONE, decide(". .", "\n", false));
        assertEquals(NONE, decide("a .", "\n", true));
    }

    @Test public void lettersOutsideTheBasicPlaneCount() {
        assertEquals(INSERT_SPACE, decide(new String(Character.toChars(0x1D400)) + ".", "\n", false));
        assertEquals(INSERT_SPACE, decide("é.", "\n", false));
    }

    @Test public void runtimeParamsExposeTheDecoderDecisionForOnScreenKeyboards() {
        assertTrue(autoSpaceAfterPunctuation(request(params(true, 1))));
        assertFalse(autoSpaceAfterPunctuation(request(params(false, 1))));
        assertTrue(autoSpaceAfterPunctuation(request(params(true, -1))));
        assertNull(autoSpaceAfterPunctuation(request(params(true, 2))));
        assertFalse(autoSpaceAfterPunctuation(new byte[0]));
        assertNull(autoSpaceAfterPunctuation(new byte[] {0x0a, 0x05, 0x01}));
        assertNull(autoSpaceAfterPunctuation(null));
    }

    private static byte[] params(boolean autoSpace, int mode) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        tag(out, 1, 0); varint(out, 1);
        tag(out, 26, 2); varint(out, 3); out.writeBytes(new byte[] {1, 2, 3});
        tag(out, 35, 0); varint(out, autoSpace ? 1 : 0);
        tag(out, 41, 1); out.writeBytes(new byte[8]);
        if (mode >= 0) { tag(out, 56, 0); varint(out, mode); }
        return out.toByteArray();
    }

    private static byte[] request(byte[] params) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        tag(out, 1, 2); varint(out, params.length); out.writeBytes(params);
        tag(out, 2, 0); varint(out, 1234567890123L);
        return out.toByteArray();
    }

    private static void tag(ByteArrayOutputStream out, int field, int wireType) {
        varint(out, ((long) field << 3) | wireType);
    }

    private static void varint(ByteArrayOutputStream out, long value) {
        while ((value & ~0x7fL) != 0) {
            out.write((int) ((value & 0x7f) | 0x80));
            value >>>= 7;
        }
        out.write((int) value);
    }
}
