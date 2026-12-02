package dev.jason.gboardpatches.patches.gboard.registry

import dev.jason.gboardpatches.patches.gboard.shared.generated.GboardTargetAdmission
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GboardLineBreakAutoSpacePatchRegistryTest {
    @Test
    fun lineBreakAutoSpaceIsAnIndependentPublicPatch() {
        assertEquals("Auto-Space Before Line Breaks", gboardLineBreakAutoSpacePatch.name)
        assertTrue(gboardLineBreakAutoSpacePatch.default)
        assertTrue(gboardLineBreakAutoSpacePatch in GboardPublishedPatchCatalog.morpheRegistrations)
        assertEquals(
            setOf("line_break_auto_space.dispatch"),
            GboardTargetAdmission.admittedContributionIdsByFeature["line_break_auto_space"],
        )
    }
}
