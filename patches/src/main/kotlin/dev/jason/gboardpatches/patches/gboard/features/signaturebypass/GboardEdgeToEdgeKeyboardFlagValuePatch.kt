package dev.jason.gboardpatches.patches.gboard.features.signaturebypass

import dev.jason.gboardpatches.patches.gboard.shared.GboardFlagFamilyFeature
import dev.jason.gboardpatches.patches.gboard.shared.gboardFlagFamilyFeaturePatch

/**
 * A re-signed Gboard receives no remote flag configuration, so the edge-to-edge keyboard flags keep
 * their disabled baked defaults and the landscape keyboard leaves an empty strip beside the camera
 * cutout. Restore the released values with the signature bypass that creates this condition.
 */
internal val gboardEdgeToEdgeKeyboardFlagValuePatch = gboardFlagFamilyFeaturePatch(
    description = "Restore the released edge-to-edge keyboard flags so landscape fills the camera cutout area.",
    feature = GboardFlagFamilyFeature.EDGE_TO_EDGE_KEYBOARD,
)
