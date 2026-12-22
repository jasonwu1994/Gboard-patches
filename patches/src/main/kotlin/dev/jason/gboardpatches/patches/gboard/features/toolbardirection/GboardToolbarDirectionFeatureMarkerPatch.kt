package dev.jason.gboardpatches.patches.gboard.features.toolbardirection

import app.morphe.patcher.patch.resourcePatch
import dev.jason.gboardpatches.patches.gboard.features.featureflags.applyFeatureMarker
import dev.jason.gboardpatches.patches.shared.Constants.COMPATIBILITY_GBOARD

internal const val FIXED_TOOLBAR_DIRECTION_FEATURE_MARKER =
    "dev.jason.gboardpatches.feature.fixed_toolbar_direction"

internal val gboardToolbarDirectionFeatureMarkerPatch = resourcePatch(
    description = "Mark the independently selected Fixed Toolbar Direction feature.",
) {
    compatibleWith(COMPATIBILITY_GBOARD)
    finalize { applyFeatureMarker(FIXED_TOOLBAR_DIRECTION_FEATURE_MARKER) }
}
