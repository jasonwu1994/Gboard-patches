package dev.jason.gboardpatches.patches.gboard.registry

import dev.jason.gboardpatches.patches.gboard.features.toolbardirection.gboardToolbarDirectionFeatureMarkerPatch
import dev.jason.gboardpatches.patches.gboard.features.toolbardirection.gboardToolbarDirectionLifecyclePatch
import dev.jason.gboardpatches.patches.gboard.shared.gboardPatchesSettingsPatch
import org.junit.Assert.*
import org.junit.Test

class GboardFixedToolbarDirectionPatchContractTest {
    @Test fun `fixed toolbar direction is independently selectable and opt-in`() {
        val patch = gboardFixedToolbarDirectionPatch
        assertEquals("Fixed Toolbar Direction", patch.name)
        assertFalse(patch.default)
        assertEquals(listOf(gboardPatchesSettingsPatch, gboardToolbarDirectionFeatureMarkerPatch,
            gboardToolbarDirectionLifecyclePatch), patch.dependencies.toList())
        assertSame(patch, GboardPublishedPatchCatalog.morpheRegistrations.single {
            it.name == "Fixed Toolbar Direction"
        })
    }
}
