package dev.jason.gboardpatches.extension.rambler;

import java.io.ByteArrayOutputStream;
import java.util.Arrays;

/**
 * Local storage settings for Rambler's voice corrections list.
 *
 * <p>The list keeps its words in the on-device user feature cache store MUSE_STATS. Two
 * serialized-proto flags must allow it: the cache's feature list must contain MUSE_STATS, and the
 * input actions processor params must carry a MuseStats config with a word limit above zero.
 * Values that do not parse are returned unchanged.
 */
public final class GboardRamblerVoiceCorrectionsConfig {
    /** Repeated feature list: each entry is {@code 1: {<feature field>: {}}}. */
    static final int MUSE_STATS_FEATURE_FIELD = 23;
    /** Processor params field that holds the MuseStats config. */
    static final int MUSE_STATS_CONFIG_FIELD = 8;
    /** MuseStats config fields: minimum occurrences, learned word budget, list word limit. */
    static final int MIN_OCCURRENCE_FIELD = 8;
    static final int LEARNED_WORD_BUDGET_FIELD = 16;
    static final int WORD_LIMIT_FIELD = 17;
    /** Gboard's own values when no MuseStats config is present. */
    static final int DEFAULT_MIN_OCCURRENCE = 3;
    static final int DEFAULT_LEARNED_WORD_BUDGET = 20;
    public static final int WORD_LIMIT = 500;

    private static final int WIRE_VARINT = 0;
    private static final int WIRE_FIXED64 = 1;
    private static final int WIRE_LENGTH = 2;
    private static final int WIRE_FIXED32 = 5;

    private GboardRamblerVoiceCorrectionsConfig() {
    }

    /** Adds MUSE_STATS to a non-empty cache feature list that lacks it. */
    public static byte[] withMuseStatsFeature(byte[] features) {
        if (features == null || features.length == 0) {
            return features;
        }
        int offset = 0;
        while (offset < features.length) {
            Field entry = Field.read(features, offset);
            if (entry == null || entry.number != 1 || entry.wireType != WIRE_LENGTH) {
                return features;
            }
            Field feature = Field.read(features, entry.valueStart);
            if (feature == null || feature.end > entry.end) {
                return features;
            }
            if (feature.number == MUSE_STATS_FEATURE_FIELD) {
                return features;
            }
            offset = entry.end;
        }
        byte[] feature = lengthField(MUSE_STATS_FEATURE_FIELD, new byte[0]);
        return concat(features, lengthField(1, feature));
    }

    /**
     * Gives the MuseStats config a word limit when it has none. A missing config is added with
     * Gboard's own defaults for the other two values; an existing one is merged so only the
     * limit is added.
     */
    public static byte[] withMuseStatsWordLimit(byte[] params) {
        if (params == null) {
            return null;
        }
        boolean hasConfig = false;
        int offset = 0;
        while (offset < params.length) {
            Field field = Field.read(params, offset);
            if (field == null) {
                return params;
            }
            if (field.number == MUSE_STATS_CONFIG_FIELD) {
                if (field.wireType != WIRE_LENGTH) {
                    return params;
                }
                hasConfig = true;
                Integer limit = varintField(params, field.valueStart, field.end, WORD_LIMIT_FIELD);
                if (limit == null) {
                    return params;
                }
                if (limit.intValue() > 0) {
                    return params;
                }
            }
            offset = field.end;
        }
        ByteArrayOutputStream config = new ByteArrayOutputStream();
        if (!hasConfig) {
            writeVarintField(config, MIN_OCCURRENCE_FIELD, DEFAULT_MIN_OCCURRENCE);
            writeVarintField(config, LEARNED_WORD_BUDGET_FIELD, DEFAULT_LEARNED_WORD_BUDGET);
        }
        writeVarintField(config, WORD_LIMIT_FIELD, WORD_LIMIT);
        return concat(params, lengthField(MUSE_STATS_CONFIG_FIELD, config.toByteArray()));
    }

    /** Returns the last value of a varint field, 0 when absent, or null when malformed. */
    private static Integer varintField(byte[] bytes, int start, int end, int number) {
        int value = 0;
        int offset = start;
        while (offset < end) {
            Field field = Field.read(bytes, offset);
            if (field == null || field.end > end) {
                return null;
            }
            if (field.number == number) {
                if (field.wireType != WIRE_VARINT) {
                    return null;
                }
                value = field.varint;
            }
            offset = field.end;
        }
        return Integer.valueOf(value);
    }

    private static byte[] lengthField(int number, byte[] value) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        writeVarint(out, (number << 3) | WIRE_LENGTH);
        writeVarint(out, value.length);
        out.write(value, 0, value.length);
        return out.toByteArray();
    }

    private static void writeVarintField(ByteArrayOutputStream out, int number, int value) {
        writeVarint(out, (number << 3) | WIRE_VARINT);
        writeVarint(out, value);
    }

    private static void writeVarint(ByteArrayOutputStream out, int value) {
        while ((value & ~0x7f) != 0) {
            out.write((value & 0x7f) | 0x80);
            value >>>= 7;
        }
        out.write(value);
    }

    private static byte[] concat(byte[] first, byte[] second) {
        byte[] result = Arrays.copyOf(first, first.length + second.length);
        System.arraycopy(second, 0, result, first.length, second.length);
        return result;
    }

    /** One top-level field: tag, value position and end offset. */
    private static final class Field {
        final int number;
        final int wireType;
        final int valueStart;
        final int end;
        final int varint;

        private Field(int number, int wireType, int valueStart, int end, int varint) {
            this.number = number;
            this.wireType = wireType;
            this.valueStart = valueStart;
            this.end = end;
            this.varint = varint;
        }

        static Field read(byte[] bytes, int offset) {
            long[] tag = readVarint(bytes, offset);
            if (tag == null || tag[0] > Integer.MAX_VALUE || (tag[0] >>> 3) == 0) {
                return null;
            }
            int number = (int) (tag[0] >>> 3);
            int wireType = (int) (tag[0] & 7);
            int position = (int) tag[1];
            switch (wireType) {
                case WIRE_VARINT: {
                    long[] value = readVarint(bytes, position);
                    return value == null ? null
                            : new Field(number, wireType, position, (int) value[1],
                                    (int) value[0]);
                }
                case WIRE_FIXED64:
                    return position + 8 > bytes.length ? null
                            : new Field(number, wireType, position, position + 8, 0);
                case WIRE_FIXED32:
                    return position + 4 > bytes.length ? null
                            : new Field(number, wireType, position, position + 4, 0);
                case WIRE_LENGTH: {
                    long[] length = readVarint(bytes, position);
                    if (length == null || length[0] > bytes.length) {
                        return null;
                    }
                    int start = (int) length[1];
                    long end = start + length[0];
                    return end > bytes.length ? null
                            : new Field(number, wireType, start, (int) end, 0);
                }
                default:
                    return null;
            }
        }

        /** Returns {value, nextOffset}, or null when truncated or longer than ten bytes. */
        private static long[] readVarint(byte[] bytes, int offset) {
            long value = 0;
            for (int shift = 0; shift < 64 && offset < bytes.length; shift += 7) {
                int b = bytes[offset++] & 0xff;
                value |= (long) (b & 0x7f) << shift;
                if ((b & 0x80) == 0) {
                    return new long[] {value, offset};
                }
            }
            return null;
        }
    }
}
