package dev.jason.gboardpatches.patches.gboard.features.emojikitchenbrowse

import app.morphe.patcher.patch.resourcePatch
import dev.jason.gboardpatches.patches.gboard.features.featureflags.applyFeatureMarker
import dev.jason.gboardpatches.patches.shared.Constants.COMPATIBILITY_GBOARD

internal const val EMOJI_KITCHEN_BROWSE_FEATURE_MARKER =
    "dev.jason.gboardpatches.feature.emoji_kitchen_browse"

internal val gboardEmojiKitchenBrowseFeatureMarkerPatch = resourcePatch(
    description = "Mark the independently selected Emoji Kitchen browse feature.",
) {
    compatibleWith(COMPATIBILITY_GBOARD)

    finalize {
        applyFeatureMarker(EMOJI_KITCHEN_BROWSE_FEATURE_MARKER)
    }
}
