package dev.jason.gboardpatches.extension.writingtools;

import org.junit.Assert;
import org.junit.Test;

public final class GboardAiWritingToolsServerConfigTest {
    private static final String SERVER = "GBOARD_SERVER";
    private static final String REJECTED = "202504090000_writing_tools_config";

    @Test
    public void serverBackendReplacesEveryModelString() {
        Assert.assertEquals("202408051448_prod_sd_config",
                GboardAiWritingToolsServerConfig.serverValue(
                        "writing_helper_model_version", REJECTED, SERVER));
        Assert.assertEquals("202408051448_prod_sd_config",
                GboardAiWritingToolsServerConfig.serverValue(
                        "writing_helper_voice_input_model_version", REJECTED, SERVER));
        Assert.assertEquals("composer_stylization_base",
                GboardAiWritingToolsServerConfig.serverValue(
                        "writing_helper_text_stylization_model_version", REJECTED, SERVER));
    }

    @Test
    public void onlyServerBackendOverridesBothHostStrings() {
        String staging = "staging-gboard-imagen-pa.sandbox.googleapis.com";
        for (String flag : new String[]{"writing_helper_server_target", "gboard_imagen_api_host"}) {
            Assert.assertEquals(flag, "gboardimagen-pa.googleapis.com",
                    GboardAiWritingToolsServerConfig.serverValue(flag, staging, SERVER));
            for (String backend : new String[]{"PRIVATE_INFERENCE_AICORE",
                    "PRIVATE_INFERENCE_ASTREA", "UNKNOWN", null}) {
                Assert.assertSame(flag, staging,
                        GboardAiWritingToolsServerConfig.serverValue(flag, staging, backend));
            }
            for (Object stock : new Object[]{Boolean.TRUE, Long.valueOf(1L), null}) {
                Assert.assertSame(flag, stock,
                        GboardAiWritingToolsServerConfig.serverValue(flag, stock, SERVER));
            }
        }
    }

    @Test
    public void otherBackendsTypesAndFlagsKeepTheStockValue() {
        String stockModel = new String(REJECTED);
        for (String backend : new String[]{"PRIVATE_INFERENCE_AICORE",
                "PRIVATE_INFERENCE_ASTREA", "gboard_server", "", null}) {
            Assert.assertSame(String.valueOf(backend), stockModel,
                    GboardAiWritingToolsServerConfig.serverValue(
                            "writing_helper_model_version", stockModel, backend));
        }
        for (Object stock : new Object[]{Boolean.TRUE, Long.valueOf(1L), new Object(), null}) {
            Assert.assertSame(String.valueOf(stock), stock,
                    GboardAiWritingToolsServerConfig.serverValue(
                            "writing_helper_model_version", stock, SERVER));
        }
        String host = new String("staging");
        Assert.assertSame(host, GboardAiWritingToolsServerConfig.serverValue(
                "unrelated_server_target", host, SERVER));
        Assert.assertSame(host, GboardAiWritingToolsServerConfig.serverValue(
                null, host, SERVER));
        Assert.assertFalse(GboardAiWritingToolsServerConfig.isServerFlag(null));
        Assert.assertFalse(GboardAiWritingToolsServerConfig.isServerFlag(
                "unrelated_server_target"));
        Assert.assertTrue(GboardAiWritingToolsServerConfig.isServerFlag(
                "writing_helper_voice_input_model_version"));
    }
}
