package dev.jason.gboardpatches.patches.gboard.registry

import app.morphe.patcher.patch.Patch
import dev.jason.gboardpatches.patches.gboard.features.hidelongpressaccents.gboardHideLongPressAccentsFeatureMarkerPatch
import dev.jason.gboardpatches.patches.gboard.features.hidelongpressaccents.gboardHideLongPressAccentsSoftKeyPatch
import dev.jason.gboardpatches.patches.gboard.shared.GboardSoftKeyFamilyFeature
import dev.jason.gboardpatches.patches.gboard.shared.generated.GboardTargetAdmission
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class GboardHideLongPressAccentsPatchContractTest {
    @Test
    fun `hide long press accents is an independent default patch before editing shortcuts`() {
        val patch = GboardPublishedPatchCatalog.morpheRegistrations.single {
            it.name == "Hide Long-Press Accents"
        }
        assertSame(gboardHideLongPressAccentsPatch, patch)
        assertTrue(patch.default)
        assertTrue(patch.dependencies.contains(gboardHideLongPressAccentsFeatureMarkerPatch))
        assertTrue(patch.dependencies.contains(gboardHideLongPressAccentsSoftKeyPatch))
        assertNoPublicDependency(patch)
        assertEquals(
            setOf("hide_long_press_accents.soft_key"),
            GboardTargetAdmission.admittedContributionIdsByFeature["hide_long_press_accents"],
        )
        assertTrue(
            GboardSoftKeyFamilyFeature.HIDE_LONG_PRESS_ACCENTS.beforeOrder!! <
                GboardSoftKeyFamilyFeature.LONG_PRESS_QUICK_ACTIONS.beforeOrder!!,
        )
    }

    private fun assertNoPublicDependency(patch: Patch) {
        val publicNames = GboardPublishedPatchCatalog.morpheRegistrations.mapNotNull { it.name }
        assertTrue(patch.dependencies.none { it.name in publicNames })
    }
}
