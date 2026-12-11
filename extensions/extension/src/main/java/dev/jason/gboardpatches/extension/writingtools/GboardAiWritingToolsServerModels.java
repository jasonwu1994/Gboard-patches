package dev.jason.gboardpatches.extension.writingtools;

/**
 * Model configuration strings sent with Gboard server Writing Tools requests.
 *
 * <p>The server answers {@code INTERNAL} for {@code 202504090000_writing_tools_config}, which is
 * the value devices with on-device inference receive. It still accepts
 * {@code 202408051448_prod_sd_config} for proofread and {@code composer_stylization_base} for
 * rephrase and the tone styles. These values are applied only while the server backend is selected
 * and only when the stock reader returned a string.
 */
public final class GboardAiWritingToolsServerModels {
    public static final String FLAG_MODEL_VERSION = "writing_helper_model_version";
    public static final String FLAG_VOICE_INPUT_MODEL_VERSION =
            "writing_helper_voice_input_model_version";
    public static final String FLAG_TEXT_STYLIZATION_MODEL_VERSION =
            "writing_helper_text_stylization_model_version";

    public static final String PROOFREAD_MODEL = "202408051448_prod_sd_config";
    public static final String STYLIZATION_MODEL = "composer_stylization_base";

    private GboardAiWritingToolsServerModels() {
    }

    public static boolean isModelFlag(String flagName) {
        return FLAG_MODEL_VERSION.equals(flagName)
                || FLAG_VOICE_INPUT_MODEL_VERSION.equals(flagName)
                || FLAG_TEXT_STYLIZATION_MODEL_VERSION.equals(flagName);
    }

    public static Object serverModelValue(String flagName, Object originalResult,
            String backendType) {
        if (!(originalResult instanceof String)
                || !GboardAiWritingToolsEntrancePolicy.BACKEND_GBOARD_SERVER.equals(backendType)) {
            return originalResult;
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
