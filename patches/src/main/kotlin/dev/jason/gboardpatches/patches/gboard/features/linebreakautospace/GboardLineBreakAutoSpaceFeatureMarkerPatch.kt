package dev.jason.gboardpatches.patches.gboard.features.linebreakautospace

import app.morphe.patcher.patch.resourcePatch
import dev.jason.gboardpatches.patches.gboard.features.featureflags.applyFeatureMarker
import dev.jason.gboardpatches.patches.shared.Constants.COMPATIBILITY_GBOARD

internal val gboardLineBreakAutoSpaceFeatureMarkerPatch = resourcePatch(
    description = "標記換行前自動加空格 feature 已被打入 target APK，共用 settings UI 過濾。",
) {
    compatibleWith(COMPATIBILITY_GBOARD)

    finalize {
        applyFeatureMarker(LINE_BREAK_AUTO_SPACE_FEATURE_MARKER_NAME)
    }
}

private const val LINE_BREAK_AUTO_SPACE_FEATURE_MARKER_NAME =
    "dev.jason.gboardpatches.feature.line_break_auto_space"
