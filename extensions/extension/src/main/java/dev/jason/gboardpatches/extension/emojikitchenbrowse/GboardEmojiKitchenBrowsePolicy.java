package dev.jason.gboardpatches.extension.emojikitchenbrowse;

import java.util.Arrays;

/**
 * Restores Emoji Kitchen Browse on patched builds by enforcing the reviewed public MDD descriptor
 * and the companion Browse UI flags (Emoji-to-Browse transition, share confirmation preview popup,
 * mix animation, and Browse search language support).
 *
 * <p>Patched builds do not receive remote Phenotype configuration, so
 * {@code emoji_kitchen_mdd_data_file_group} defaults to an empty proto and causes the SQLite
 * Emoji Kitchen backend to report not ready (replacing the browse expand button with the settings
 * gear fallback), while companion Browse UI flags remain at their disabled baked defaults.
 * Enforcing the reviewed public MDD descriptor lets Gboard download the Emoji Kitchen database
 * pack directly from gstatic.
 */
public final class GboardEmojiKitchenBrowsePolicy {
    public static final String DATA_FILE_GROUP_FLAG = "emoji_kitchen_mdd_data_file_group";
    public static final String TRANSITION_FLAG =
            "enable_transition_between_emoji_and_emoji_kitchen_browse";
    public static final String SHARE_CONFIRMATION_FLAG =
            "emoji_kitchen_sticker_share_confirmation_app_restriction";
    public static final String MIX_ANIMATION_FLAG =
            "enable_play_emoji_kitchen_mix_animation";
    public static final String SEARCH_IN_BROWSE_LANGUAGES_FLAG =
            "supported_languages_for_emoji_kitchen_search_in_browse";

    private static final String ALL_ALLOWED = "*";

    // Reviewed public MDD descriptor (emoji_kitchen_data v2026082116, 852 bytes,
    // SHA-256 e9725ecdd8c834051fb337f4ef9882fff385732c129c93690efb8159b151c520).
    // Contains only public gstatic URLs, sizes, and checksums; no credentials or device tokens.
    private static final String DATA_FILE_GROUP_HEX =
            "0a12656d6f6a695f6b69746368656e5f6461746112df01126368747470733a2f2f7777772e677374"
            + "617469632e636f6d2f616e64726f69642f6b6579626f6172642f6d6f64656c7061636b2f656d6f6a"
            + "695f6b69746368656e2f323032363038323131362f6b6579776f72645f616c6c6f776c697374732e"
            + "7a6c69622097452a2839303233303664656632396438366434656663346361656536353037663561"
            + "6237393965633365383a156b6579776f72645f616c6c6f776c697374732e70625a040a020a007228"
            + "32356364663037363531616139646362616238346637323831366131656364613234343965633338"
            + "780080019b1c12cf01125b68747470733a2f2f7777772e677374617469632e636f6d2f616e64726f"
            + "69642f6b6579626f6172642f6d6f64656c7061636b2f656d6f6a695f6b69746368656e2f32303236"
            + "3038323131362f656b5f6d617070696e672e7a6c69622096462a2834346233653231623537343433"
            + "3632623633363466396434666336663639616632383463323636373a0d656b5f6d617070696e672e"
            + "70625a040a020a007228303164646531663961393663356136346532313830353166306236616261"
            + "3235396432333034356578008001da1912cd01125b68747470733a2f2f7777772e67737461746963"
            + "2e636f6d2f616e64726f69642f6b6579626f6172642f6d6f64656c7061636b2f656d6f6a695f6b69"
            + "746368656e2f323032363038323131362f656b5f64625f696e666f2e7a6c696220082a2831613665"
            + "3739663831313733633861303737653737653431393934393563313439666337626135663a0d656b"
            + "5f64625f696e666f2e70625a040a020a007228353734646161363063366135303232353735616235"
            + "61336661363931623261366134613831633665780080011012af01125e68747470733a2f2f777777"
            + "2e677374617469632e636f6d2f616e64726f69642f6b6579626f6172642f6d6f64656c7061636b2f"
            + "656d6f6a695f6b69746368656e2f323032363038323131362f656d6f6a695f6b69746368656e2e7a"
            + "6c6962208080ff052a28396334626630373734333039626438616466373638613436336539313038"
            + "356536623732613662303a10656d6f6a695f6b69746368656e2e646262040a020a007800800182c3"
            + "e6011880c60a50c49e8ec607";

    private static final byte[] DEFAULT_DATA_FILE_GROUP = decodeHex(DATA_FILE_GROUP_HEX);

    private GboardEmojiKitchenBrowsePolicy() {
    }

    public static boolean isTargetFlagName(String flagName) {
        return DATA_FILE_GROUP_FLAG.equals(flagName)
                || TRANSITION_FLAG.equals(flagName)
                || SHARE_CONFIRMATION_FLAG.equals(flagName)
                || MIX_ANIMATION_FLAG.equals(flagName)
                || SEARCH_IN_BROWSE_LANGUAGES_FLAG.equals(flagName);
    }

    public static byte[] defaultDataFileGroup() {
        return DEFAULT_DATA_FILE_GROUP.clone();
    }

    /**
     * Enforces the reviewed public MDD descriptor, Browse share-confirmation popup, mix animation,
     * Browse search language support, and Emoji-to-Browse transition flags.
     */
    public static Object apply(String flagName, Object currentResult) {
        if (flagName == null) {
            return currentResult;
        }
        if (DATA_FILE_GROUP_FLAG.equals(flagName)) {
            if (currentResult instanceof byte[] bytes) {
                return Arrays.equals(bytes, DEFAULT_DATA_FILE_GROUP)
                        ? currentResult : defaultDataFileGroup();
            }
            return currentResult;
        }
        if ((TRANSITION_FLAG.equals(flagName) || MIX_ANIMATION_FLAG.equals(flagName))
                && currentResult instanceof Boolean) {
            return Boolean.TRUE;
        }
        if ((SHARE_CONFIRMATION_FLAG.equals(flagName)
                || SEARCH_IN_BROWSE_LANGUAGES_FLAG.equals(flagName))
                && currentResult instanceof String) {
            return ALL_ALLOWED;
        }
        return currentResult;
    }

    /** Safe static entry point for flag-getter callbacks. */
    @SuppressWarnings("unused")
    public static Object applyFlagValue(String flagName, Object currentResult) {
        try {
            return apply(flagName, currentResult);
        } catch (Throwable unavailable) {
            return currentResult;
        }
    }

    static byte[] decodeHex(String hex) {
        if (hex == null || (hex.length() & 1) != 0) {
            throw new IllegalArgumentException("Hex payload must be non-null with even length");
        }
        byte[] bytes = new byte[hex.length() / 2];
        for (int i = 0; i < bytes.length; i++) {
            int high = Character.digit(hex.charAt(i * 2), 16);
            int low = Character.digit(hex.charAt(i * 2 + 1), 16);
            if (high < 0 || low < 0) {
                throw new IllegalArgumentException("Invalid hex digit at index " + (i * 2));
            }
            bytes[i] = (byte) ((high << 4) | low);
        }
        return bytes;
    }
}
