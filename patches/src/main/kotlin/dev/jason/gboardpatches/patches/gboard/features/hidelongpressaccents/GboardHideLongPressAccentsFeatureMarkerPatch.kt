package dev.jason.gboardpatches.patches.gboard.features.hidelongpressaccents

import app.morphe.patcher.patch.resourcePatch
import dev.jason.gboardpatches.patches.gboard.features.featureflags.applyFeatureMarker
import dev.jason.gboardpatches.patches.shared.Constants.COMPATIBILITY_GBOARD

internal val gboardHideLongPressAccentsFeatureMarkerPatch = resourcePatch(
    description = "標記 Hide Long-Press Accents feature 已被打入 target APK，供共用設定頁過濾。",
) {
    compatibleWith(COMPATIBILITY_GBOARD)

    finalize {
        applyFeatureMarker(HIDE_LONG_PRESS_ACCENTS_FEATURE_MARKER)
    }
}

internal const val HIDE_LONG_PRESS_ACCENTS_FEATURE_MARKER =
    "dev.jason.gboardpatches.feature.hide_long_press_accents"
