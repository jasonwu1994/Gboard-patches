package dev.jason.gboardpatches.extension.writingtools;

import org.junit.Assert;
import org.junit.Test;

public final class GboardAiWritingToolsServerModelsTest {
    private static final String SERVER = "GBOARD_SERVER";
    private static final String REJECTED = "202504090000_writing_tools_config";

    @Test
    public void serverBackendReplacesEveryModelString() {
        Assert.assertEquals("202408051448_prod_sd_config",
                GboardAiWritingToolsServerModels.serverModelValue(
                        "writing_helper_model_version", REJECTED, SERVER));
        Assert.assertEquals("202408051448_prod_sd_config",
                GboardAiWritingToolsServerModels.serverModelValue(
                        "writing_helper_voice_input_model_version", REJECTED, SERVER));
        Assert.assertEquals("composer_stylization_base",
                GboardAiWritingToolsServerModels.serverModelValue(
                        "writing_helper_text_stylization_model_version", REJECTED, SERVER));
    }

    @Test
    public void otherBackendsTypesAndFlagsKeepTheStockValue() {
        String stockModel = new String(REJECTED);
        for (String backend : new String[]{"PRIVATE_INFERENCE_AICORE",
                "PRIVATE_INFERENCE_ASTREA", "gboard_server", "", null}) {
            Assert.assertSame(String.valueOf(backend), stockModel,
                    GboardAiWritingToolsServerModels.serverModelValue(
                            "writing_helper_model_version", stockModel, backend));
        }
        for (Object stock : new Object[]{Boolean.TRUE, Long.valueOf(1L), new Object(), null}) {
            Assert.assertSame(String.valueOf(stock), stock,
                    GboardAiWritingToolsServerModels.serverModelValue(
                            "writing_helper_model_version", stock, SERVER));
        }
        String host = new String("staging");
        Assert.assertSame(host, GboardAiWritingToolsServerModels.serverModelValue(
                "writing_helper_server_target", host, SERVER));
        Assert.assertSame(host, GboardAiWritingToolsServerModels.serverModelValue(
                null, host, SERVER));
        Assert.assertFalse(GboardAiWritingToolsServerModels.isModelFlag(null));
        Assert.assertFalse(GboardAiWritingToolsServerModels.isModelFlag(
                "writing_helper_server_target"));
        Assert.assertTrue(GboardAiWritingToolsServerModels.isModelFlag(
                "writing_helper_voice_input_model_version"));
    }
}
