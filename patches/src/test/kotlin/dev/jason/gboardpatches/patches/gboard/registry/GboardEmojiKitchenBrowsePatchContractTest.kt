package dev.jason.gboardpatches.patches.gboard.registry

import com.google.gson.JsonParser
import dev.jason.gboardpatches.patches.gboard.features.emojikitchenbrowse.EMOJI_KITCHEN_BROWSE_FEATURE_MARKER
import dev.jason.gboardpatches.patches.gboard.features.emojikitchenbrowse.gboardEmojiKitchenBrowseFeatureMarkerPatch
import dev.jason.gboardpatches.patches.gboard.features.emojikitchenbrowse.gboardEmojiKitchenBrowseFlagValuePatch
import dev.jason.gboardpatches.patches.gboard.shared.gboardPatchesExtensionCarrierPatch
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class GboardEmojiKitchenBrowsePatchContractTest {
    @Test
    fun `emoji kitchen browse is independently selectable, default enabled, and requires no settings UI`() {
        val patch = gboardEmojiKitchenBrowsePatch
        assertEquals("Emoji Kitchen Browse", patch.name)
        assertTrue(patch.default)
        assertEquals(
            listOf(
                gboardPatchesExtensionCarrierPatch,
                gboardEmojiKitchenBrowseFeatureMarkerPatch,
                gboardEmojiKitchenBrowseFlagValuePatch,
            ),
            patch.dependencies.toList(),
        )
        assertSame(
            patch,
            GboardPublishedPatchCatalog.morpheRegistrations.single {
                it.name == "Emoji Kitchen Browse"
            },
        )

        val catalog = JsonParser.parseString(
            Files.readString(repositoryRoot().resolve(CATALOG_PATH), StandardCharsets.UTF_8),
        ).asJsonObject
        val feature = catalog.getAsJsonArray("features").map { it.asJsonObject }.single {
            it["feature_id"].asString == "emoji_kitchen_browse"
        }
        assertEquals("version-sensitive", feature["migration_scope"].asString)
        assertEquals(
            listOf("flag.reader"),
            feature.getAsJsonArray("target_family_ids").map { it.asString },
        )
        assertEquals(EMOJI_KITCHEN_BROWSE_FEATURE_MARKER, feature["feature_marker"].asString)
        val contribution = feature.getAsJsonArray("contributions").map { it.asJsonObject }.single()
        assertEquals("emoji_kitchen_browse.flag", contribution["contribution_id"].asString)
        assertEquals("flag_bool_getter", contribution["anchor_family_id"].asString)
        assertEquals(
            listOf("EMOJI_KITCHEN_BROWSE_RUNTIME_APPLY_FLAG_VALUE"),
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
