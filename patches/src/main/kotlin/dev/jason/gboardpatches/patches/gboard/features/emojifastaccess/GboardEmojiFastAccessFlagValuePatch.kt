package dev.jason.gboardpatches.patches.gboard.features.emojifastaccess

import dev.jason.gboardpatches.patches.gboard.shared.GboardFlagFamilyFeature
import dev.jason.gboardpatches.patches.gboard.shared.gboardFlagFamilyFeaturePatch

internal val gboardEmojiFastAccessFlagValuePatch = gboardFlagFamilyFeaturePatch(
    description = "Override fast_access_bar_app_whitelist with \"*\" through the existing flag reader.",
    feature = GboardFlagFamilyFeature.EMOJI_FAST_ACCESS_ALL_APPS,
)
