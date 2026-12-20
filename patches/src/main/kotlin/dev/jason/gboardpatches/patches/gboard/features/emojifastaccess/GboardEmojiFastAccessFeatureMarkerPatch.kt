package dev.jason.gboardpatches.patches.gboard.features.emojifastaccess

import app.morphe.patcher.patch.resourcePatch
import dev.jason.gboardpatches.patches.gboard.features.featureflags.applyFeatureMarker
import dev.jason.gboardpatches.patches.shared.Constants.COMPATIBILITY_GBOARD

internal const val EMOJI_FAST_ACCESS_ALL_APPS_FEATURE_MARKER =
    "dev.jason.gboardpatches.feature.emoji_fast_access_all_apps"

internal val gboardEmojiFastAccessFeatureMarkerPatch = resourcePatch(
    description = "Mark the independently selected Emoji Fast Access in All Apps feature.",
) {
    compatibleWith(COMPATIBILITY_GBOARD)
    finalize { applyFeatureMarker(EMOJI_FAST_ACCESS_ALL_APPS_FEATURE_MARKER) }
}
