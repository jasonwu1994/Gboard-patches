package dev.jason.gboardpatches.patches.gboard.registry

import dev.jason.gboardpatches.patches.gboard.features.accessibilitylayout.gboardAccessibilityLayoutFeatureMarkerPatch
import dev.jason.gboardpatches.patches.gboard.features.accessibilitylayout.gboardAccessibilityLayoutFlagValuePatch
import dev.jason.gboardpatches.patches.gboard.features.cursortrackpad.gboardCursorTrackpadFeatureMarkerPatch
import dev.jason.gboardpatches.patches.gboard.features.cursortrackpad.gboardCursorTrackpadFlagValuePatch
import dev.jason.gboardpatches.patches.gboard.features.cursortrackpad.gboardCursorTrackpadPreferencePatch
import dev.jason.gboardpatches.patches.gboard.features.splitkeyboard.gboardSplitKeyboardFeatureMarkerPatch
import dev.jason.gboardpatches.patches.gboard.features.splitkeyboard.gboardSplitKeyboardAccessPointPatch
import dev.jason.gboardpatches.patches.gboard.features.splitkeyboard.gboardSplitKeyboardModePatch
import dev.jason.gboardpatches.patches.gboard.shared.gboardPatchesSettingsPatch
import java.nio.file.Files
import java.nio.file.Path
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GboardFiveFlagPatchesContractTest {
    @Test
    fun flagPublicPatchesRemainIndependentAndSingleVersionOnly() {
        val expectedDependencies = mapOf(
            gboardCursorTrackpadPatch to listOf(
                gboardPatchesSettingsPatch,
                gboardCursorTrackpadFeatureMarkerPatch,
                gboardCursorTrackpadFlagValuePatch,
                gboardCursorTrackpadPreferencePatch,
            ),
            gboardSplitKeyboardPatch to listOf(
                gboardPatchesSettingsPatch,
                gboardSplitKeyboardFeatureMarkerPatch,
                gboardSplitKeyboardAccessPointPatch,
                gboardSplitKeyboardModePatch,
            ),
            gboardAccessibilityLayoutPatch to listOf(
                gboardPatchesSettingsPatch,
                gboardAccessibilityLayoutFeatureMarkerPatch,
                gboardAccessibilityLayoutFlagValuePatch,
            ),
        )

        assertEquals(
            listOf(
                "Enable cursor trackpad mode",
                "Enable split keyboard",
                "Enable accessibility layout",
            ).toSet(),
            expectedDependencies.keys.map { it.name }.toSet(),
        )
        expectedDependencies.forEach { (patch, dependencies) ->
            assertTrue(patch.default)
            assertEquals(dependencies, patch.dependencies.toList())
            assertEquals(
                "18.8.3.1022711984-release-arm64-v8a",
                patch.compatibility!!.single().targets.single().version,
            )
        }
    }

    @Test
    fun generatedCatalogContainsExactlyOneRowForEachFeature() {
        val names = GboardPublishedPatchCatalog.morpheRegistrations.map { it.name }
        listOf(
            "Enable cursor trackpad mode",
            "Enable split keyboard",
            "Enable accessibility layout",
        ).forEach { expected ->
            assertEquals(1, names.count { it == expected })
        }
    }

    @Test
    fun splitKeyboardInstallsItsAccessPointAndModePatchesWithoutPromotionFlagOverride() {
        val registry = Files.readString(Path.of(
            "src/main/kotlin/dev/jason/gboardpatches/patches/gboard/registry/" +
                "GboardPatchRegistry.kt",
        ))
        val splitKeyboardBlock = registry.substringAfter("val gboardSplitKeyboardPatch")
            .substringBefore("val gboardAccessibilityLayoutPatch")

        assertTrue(splitKeyboardBlock.contains("gboardSplitKeyboardAccessPointPatch"))
        assertTrue(splitKeyboardBlock.contains("gboardSplitKeyboardModePatch"))
        assertTrue(!splitKeyboardBlock.contains("gboardSplitKeyboardFlagValuePatch"))
    }
}
