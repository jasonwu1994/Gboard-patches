package dev.jason.gboardpatches.patches.gboard.features.showallemoji

import app.morphe.patcher.patch.resourcePatch
import dev.jason.gboardpatches.patches.gboard.features.featureflags.applyFeatureMarker
import dev.jason.gboardpatches.patches.shared.Constants.COMPATIBILITY_GBOARD

internal const val SHOW_ALL_EMOJI_FEATURE_MARKER =
    "dev.jason.gboardpatches.feature.show_all_emoji"

internal val gboardShowAllEmojiFeatureMarkerPatch = resourcePatch(
    description = "標記 Show All Emoji feature 已被打入 target APK，供共用設定頁過濾。",
) {
    compatibleWith(COMPATIBILITY_GBOARD)

    finalize {
        applyFeatureMarker(SHOW_ALL_EMOJI_FEATURE_MARKER)
    }
}
