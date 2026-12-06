package dev.jason.gboardpatches.patches.gboard.registry

import java.nio.file.Files
import java.nio.file.Path
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import dev.jason.gboardpatches.patches.gboard.features.typinghistory.gboardTypingHistoryFeatureMarkerPatch
import dev.jason.gboardpatches.patches.gboard.features.typinghistory.gboardTypingHistoryLifecyclePatch
import dev.jason.gboardpatches.patches.gboard.features.typinghistory.gboardTypingHistoryManifestPatch
import dev.jason.gboardpatches.patches.gboard.shared.gboardPatchesSettingsPatch
import org.junit.Test

class GboardTypingHistoryPatchContractTest {
    @Test
    fun `typing history stays an independent public patch default off`() {
        val patch = gboardTypingHistoryPatch
        assertEquals("Typing History", patch.name)
        assertFalse(patch.default)
        assertEquals(
            listOf(
                gboardPatchesSettingsPatch,
                gboardTypingHistoryFeatureMarkerPatch,
                gboardTypingHistoryManifestPatch,
                gboardTypingHistoryLifecyclePatch,
            ),
            patch.dependencies.toList(),
        )
        assertSame(
            patch,
            GboardPublishedPatchCatalog.morpheRegistrations.single {
                it.name == "Typing History"
            },
        )
    }

    @Test
    fun `marker and lifecycle stay thin delegates with no storage logic`() {
        val marker = read(
            "patches/src/main/kotlin/dev/jason/gboardpatches/patches/gboard/features/" +
                "typinghistory/GboardTypingHistoryFeatureMarkerPatch.kt",
        )
        val lifecycle = read(
            "patches/src/main/kotlin/dev/jason/gboardpatches/patches/gboard/features/" +
                "typinghistory/GboardTypingHistoryLifecyclePatch.kt",
        )
        assertTrue(marker.contains("dev.jason.gboardpatches.feature.typing_history"))
        assertTrue(lifecycle.contains("TypingHistoryCapture"))
        assertTrue(lifecycle.contains("TYPING_HISTORY_RUNTIME_ON_INPUT_STARTED"))
        assertTrue(lifecycle.contains("TYPING_HISTORY_RUNTIME_ON_INPUT_FINISHED"))
        // No DB / save logic may live in the bytecode patch.
        assertFalse(lifecycle.contains("getWritableDatabase"))
        assertFalse(lifecycle.contains("TypingHistoryStore"))
        assertFalse(lifecycle.contains("insert("))
    }

    private fun read(relative: String): String =
        Files.readString(repositoryRoot().resolve(relative))

    private fun repositoryRoot(): Path =
        generateSequence(Path.of("").toAbsolutePath()) { it.parent }
            .first { Files.isRegularFile(it.resolve("settings.gradle.kts")) }
}
