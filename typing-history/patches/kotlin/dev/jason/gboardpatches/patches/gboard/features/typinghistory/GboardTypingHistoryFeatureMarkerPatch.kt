package dev.jason.gboardpatches.patches.gboard.features.typinghistory

import app.morphe.patcher.patch.resourcePatch
import dev.jason.gboardpatches.patches.gboard.features.featureflags.applyFeatureMarker
import dev.jason.gboardpatches.patches.shared.Constants.COMPATIBILITY_GBOARD

/**
 * Marker patch — same pattern as GboardManualIncognitoFeatureMarkerPatch.
 * Lets the extension check at runtime whether this feature was patched in
 * (GboardPatchesFeatureAvailability.hasFeature), so the settings entry only
 * shows when the patch is actually present.
 */
internal val gboardTypingHistoryFeatureMarkerPatch = resourcePatch(
    description = "標記 Typing History feature 已被打入 target APK。",
) {
    compatibleWith(COMPATIBILITY_GBOARD)

    finalize {
        applyFeatureMarker(TYPING_HISTORY_FEATURE_MARKER)
    }
}

internal const val TYPING_HISTORY_FEATURE_MARKER =
    "dev.jason.gboardpatches.feature.typing_history"
