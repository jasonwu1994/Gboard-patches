package dev.jason.gboardpatches.extension.linebreakautospace;

/**
 * Version-neutral rules for restoring Gboard's auto-space after punctuation when a line break,
 * rather than the end of the text, follows the cursor. Holds no Gboard type or editor reference.
 */
public final class LineBreakAutoSpacePolicy {
    public enum Action { NONE, INSERT_SPACE, MOVE_SPACE }

    // Decoder proto field numbers: the request wraps KeyboardRuntimeParams in field 1.
    private static final int RUNTIME_PARAMS_FIELD = 1;
    private static final int AUTOSPACE_AFTER_PUNCTUATION_FIELD = 35;
    private static final int DECODE_MODE_FIELD = 56;
    private static final long DECODE_MODE_PHYSICAL_KEYBOARD = 2;
    private static final int WIRE_VARINT = 0;
    private static final int WIRE_LENGTH_DELIMITED = 2;

    private LineBreakAutoSpacePolicy() {}

    public static boolean isAutoSpacePunctuation(int character) {
        return character == '.' || character == ',' || character == '?' || character == '!';
    }

    /**
     * Decides the edit for a just-typed punctuation mark, mirroring stock end-of-text behaviour.
     *
     * @param before text ending at the cursor; its last character is the typed punctuation
     * @param after text starting at the cursor
     * @param ownSpaceBefore whether the character before the punctuation is a space this feature added
     */
    public static Action decide(CharSequence before, CharSequence after, boolean ownSpaceBefore) {
        if (before == null || after == null || after.length() == 0) return Action.NONE;
        char next = after.charAt(0);
        if (next != '\n' && next != '\r') return Action.NONE;
        int length = before.length();
        if (length < 2 || !isAutoSpacePunctuation(before.charAt(length - 1))) return Action.NONE;
        char previous = before.charAt(length - 2);
        if (previous == ' ') {
            return ownSpaceBefore && length >= 3 && isAutoSpacePunctuation(before.charAt(length - 3))
                    ? Action.MOVE_SPACE : Action.NONE;
        }
        if (isAutoSpacePunctuation(previous)) return Action.INSERT_SPACE;
        return Character.isLetter(Character.codePointBefore(before, length - 1))
                ? Action.INSERT_SPACE : Action.NONE;
    }

    /**
     * Reads the decoder's own auto-space decision (user setting and field eligibility combined)
     * from a serialized runtime-params request. Null for physical-keyboard params or bad input.
     */
    public static Boolean autoSpaceAfterPunctuation(byte[] request) {
        if (request == null) return null;
        try {
            Reader outer = new Reader(request, 0, request.length);
            Reader params = null;
            while (outer.hasMore()) {
                long key = outer.varint();
                if ((int) (key >>> 3) == RUNTIME_PARAMS_FIELD && (key & 7) == WIRE_LENGTH_DELIMITED) {
                    params = outer.embedded();
                } else {
                    outer.skip((int) (key & 7));
                }
            }
            boolean autoSpace = false;
            long mode = 0;
            while (params != null && params.hasMore()) {
                long key = params.varint();
                int field = (int) (key >>> 3);
                int wireType = (int) (key & 7);
                if (field == AUTOSPACE_AFTER_PUNCTUATION_FIELD && wireType == WIRE_VARINT) {
                    autoSpace = params.varint() != 0;
                } else if (field == DECODE_MODE_FIELD && wireType == WIRE_VARINT) {
                    mode = params.varint();
                } else {
                    params.skip(wireType);
                }
            }
            return mode == DECODE_MODE_PHYSICAL_KEYBOARD ? null : autoSpace;
        } catch (IllegalArgumentException malformed) {
            return null;
        }
    }

    private static final class Reader {
        private final byte[] data;
        private final int end;
        private int position;

        Reader(byte[] data, int position, int end) {
            this.data = data;
            this.position = position;
            this.end = end;
        }

        boolean hasMore() {
            return position < end;
        }

        long varint() {
            long result = 0;
            for (int shift = 0; shift < 64; shift += 7) {
                if (position >= end) throw new IllegalArgumentException("Truncated varint");
                byte value = data[position++];
                result |= (long) (value & 0x7f) << shift;
                if ((value & 0x80) == 0) return result;
            }
            throw new IllegalArgumentException("Malformed varint");
        }

        Reader embedded() {
            int length = length();
            Reader nested = new Reader(data, position, position + length);
            position += length;
            return nested;
        }

        void skip(int wireType) {
            switch (wireType) {
                case 0 -> varint();
                case 1 -> advance(8);
                case 2 -> advance(length());
                case 5 -> advance(4);
                default -> throw new IllegalArgumentException("Unsupported wire type " + wireType);
            }
        }

        private int length() {
            long length = varint();
            if (length < 0 || length > end - position) {
                throw new IllegalArgumentException("Bad length");
            }
            return (int) length;
        }

        private void advance(int count) {
            if (count > end - position) throw new IllegalArgumentException("Truncated field");
            position += count;
        }
    }
}
