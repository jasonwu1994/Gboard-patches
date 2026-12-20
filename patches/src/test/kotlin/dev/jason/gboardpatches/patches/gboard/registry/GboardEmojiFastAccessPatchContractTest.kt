package dev.jason.gboardpatches.patches.gboard.registry

import dev.jason.gboardpatches.patches.gboard.features.emojifastaccess.gboardEmojiFastAccessFeatureMarkerPatch
import dev.jason.gboardpatches.patches.gboard.features.emojifastaccess.gboardEmojiFastAccessFlagValuePatch
import dev.jason.gboardpatches.patches.gboard.shared.gboardPatchesSettingsPatch
import org.junit.Assert.*
import org.junit.Test

class GboardEmojiFastAccessPatchContractTest {
    @Test fun `emoji fast access is independently selectable and opt-in`() {
        val patch = gboardEmojiFastAccessAllAppsPatch
        assertEquals("Emoji Fast Access in All Apps", patch.name)
        assertFalse(patch.default)
        assertEquals(listOf(gboardPatchesSettingsPatch, gboardEmojiFastAccessFeatureMarkerPatch,
            gboardEmojiFastAccessFlagValuePatch), patch.dependencies.toList())
        assertSame(patch, GboardPublishedPatchCatalog.morpheRegistrations.single {
            it.name == "Emoji Fast Access in All Apps"
        })
    }
}
