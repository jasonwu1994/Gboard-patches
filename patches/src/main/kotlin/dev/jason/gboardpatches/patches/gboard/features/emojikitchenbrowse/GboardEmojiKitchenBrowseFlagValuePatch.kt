package dev.jason.gboardpatches.patches.gboard.features.emojikitchenbrowse

import dev.jason.gboardpatches.patches.gboard.shared.GboardFlagFamilyFeature
import dev.jason.gboardpatches.patches.gboard.shared.gboardFlagFamilyFeaturePatch

internal val gboardEmojiKitchenBrowseFlagValuePatch = gboardFlagFamilyFeaturePatch(
    description = "Enforce the Emoji Kitchen browse MDD descriptor, share confirmation, and UI flags.",
    feature = GboardFlagFamilyFeature.EMOJI_KITCHEN_BROWSE,
)
