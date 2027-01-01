package dev.jason.gboardpatches.extension.writingtools;

import java.util.Map;

/**
 * Host and model settings for server-backed Writing Tools requests.
 *
 * <p>The server answers {@code INTERNAL} for {@code 202504090000_writing_tools_config}, which is
 * the value devices with on-device inference receive. It still accepts
 * {@code 202408051448_prod_sd_config} for proofread and {@code composer_stylization_base} for
 * rephrase and the tone styles. These values are applied only while the server backend is selected
 * and only when the stock reader returned a string.
 */
public final class GboardAiWritingToolsServerConfig {
    private static final String FLAG_SERVER_TARGET = "writing_helper_server_target";
    private static final String FLAG_IMAGEN_API_HOST = "gboard_imagen_api_host";
    private static final String PRODUCTION_HOST = "gboardimagen-pa.googleapis.com";

    public static final String FLAG_MODEL_VERSION = "writing_helper_model_version";
    public static final String FLAG_VOICE_INPUT_MODEL_VERSION =
            "writing_helper_voice_input_model_version";
    public static final String FLAG_TEXT_STYLIZATION_MODEL_VERSION =
            "writing_helper_text_stylization_model_version";

    public static final String PROOFREAD_MODEL = "202408051448_prod_sd_config";
    public static final String STYLIZATION_MODEL = "composer_stylization_base";

    private GboardAiWritingToolsServerConfig() {
    }

    /**
     * Missing keys use the normal first-run defaults. An unreadable store or malformed
     * preference must not authorize a host change through the backend settings fallback.
     */
    public static boolean allowsHostOverride(Map<String, ?> values, String enabledKey,
            String backendKey, boolean acceptStringEnabled) {
        if (values == null) {
            return false;
        }
        Object enabled = values.get(enabledKey);
        return (!values.containsKey(enabledKey) || Boolean.TRUE.equals(enabled)
                    || (acceptStringEnabled && "true".equals(enabled)))
                && (!values.containsKey(backendKey)
                    || GboardAiWritingToolsEntrancePolicy.BACKEND_GBOARD_SERVER.equals(
                            values.get(backendKey)));
    }

    public static boolean isHostFlag(String flagName) {
        return FLAG_SERVER_TARGET.equals(flagName) || FLAG_IMAGEN_API_HOST.equals(flagName);
    }

    public static boolean isServerFlag(String flagName) {
        return isHostFlag(flagName)
                || FLAG_MODEL_VERSION.equals(flagName)
                || FLAG_VOICE_INPUT_MODEL_VERSION.equals(flagName)
                || FLAG_TEXT_STYLIZATION_MODEL_VERSION.equals(flagName);
    }

    public static Object serverValue(String flagName, Object originalResult,
            String backendType) {
        if (!(originalResult instanceof String)
                || !GboardAiWritingToolsEntrancePolicy.BACKEND_GBOARD_SERVER.equals(backendType)) {
            return originalResult;
        }
        if (isHostFlag(flagName)) {
            return PRODUCTION_HOST;
        }
        if (FLAG_MODEL_VERSION.equals(flagName)
                || FLAG_VOICE_INPUT_MODEL_VERSION.equals(flagName)) {
            return PROOFREAD_MODEL;
        }
        if (FLAG_TEXT_STYLIZATION_MODEL_VERSION.equals(flagName)) {
            return STYLIZATION_MODEL;
        }
        return originalResult;
    }
}
