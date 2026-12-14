package dev.jason.gboardpatches.patches.gboard.registry

import com.google.gson.JsonParser
import dev.jason.gboardpatches.patches.gboard.features.signaturebypass.gboardEdgeToEdgeKeyboardFlagValuePatch
import dev.jason.gboardpatches.patches.gboard.features.signaturebypass.gboardSignatureBypassBytecodePatch
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GboardEdgeToEdgeKeyboardPatchContractTest {
    @Test
    fun `signature bypass restores the edge-to-edge keyboard flags through the flag reader`() {
        val patch = gboardSignatureBypassPatch
        assertEquals("Add Gboard Signature Bypass", patch.name)
        assertTrue(patch.default)
        assertEquals(
            listOf(gboardSignatureBypassBytecodePatch, gboardEdgeToEdgeKeyboardFlagValuePatch),
            patch.dependencies.toList(),
        )

        val catalog = JsonParser.parseString(
            Files.readString(repositoryRoot().resolve(CATALOG_PATH), StandardCharsets.UTF_8),
        ).asJsonObject
        val feature = catalog.getAsJsonArray("features").map { it.asJsonObject }.single {
            it["feature_id"].asString == "add_gboard_signature_bypass"
        }
        assertEquals(
            listOf("signaturebypass", "flag.reader"),
            feature.getAsJsonArray("target_family_ids").map { it.asString },
        )
        val contribution = feature.getAsJsonArray("contributions").map { it.asJsonObject }.single {
            it["contribution_id"].asString == "add_gboard_signature_bypass.edge_to_edge_flag"
        }
        assertEquals("flag_bool_getter", contribution["anchor_family_id"].asString)
        assertEquals(1700, contribution["order"].asInt)
        assertEquals(
            listOf("EDGE_TO_EDGE_KEYBOARD_RUNTIME_APPLY_FLAG_VALUE"),
            contribution.getAsJsonArray("runtime_calls").map { it.asString },
        )
    }

    private fun repositoryRoot(): Path {
        val workingDirectory = Path.of("").toAbsolutePath().normalize()
        return generateSequence(workingDirectory) { it.parent }
            .firstOrNull { candidate ->
                Files.isRegularFile(candidate.resolve("settings.gradle.kts"))
            } ?: error("Could not locate repository root from $workingDirectory")
    }

    private companion object {
        const val CATALOG_PATH =
            "patches/src/main/resources/gboard/gboard-port-product-catalog.json"
    }
}
