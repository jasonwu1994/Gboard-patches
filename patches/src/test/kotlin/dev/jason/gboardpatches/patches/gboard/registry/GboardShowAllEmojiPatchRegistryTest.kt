package dev.jason.gboardpatches.patches.gboard.registry

import dev.jason.gboardpatches.patches.gboard.shared.generated.GboardTargetAdmission
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GboardShowAllEmojiPatchRegistryTest {
    @Test
    fun showAllEmojiIsAnIndependentDefaultEnabledPublicPatch() {
        assertEquals("Show All Emoji", gboardShowAllEmojiPatch.name)
        assertTrue(gboardShowAllEmojiPatch.default)
        assertTrue(gboardShowAllEmojiPatch in GboardPublishedPatchCatalog.morpheRegistrations)
        val publicNames = GboardPublishedPatchCatalog.morpheRegistrations.mapNotNull { it.name }
        assertTrue(gboardShowAllEmojiPatch.dependencies.none { it.name in publicNames })
        assertEquals(
            setOf("show_all_emoji.renderable_check"),
            GboardTargetAdmission.admittedContributionIdsByFeature["show_all_emoji"],
        )
    }
}
