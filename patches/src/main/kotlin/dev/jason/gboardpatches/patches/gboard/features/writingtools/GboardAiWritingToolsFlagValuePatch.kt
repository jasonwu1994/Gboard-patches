package dev.jason.gboardpatches.patches.gboard.features.writingtools

import dev.jason.gboardpatches.patches.gboard.shared.GboardFlagFamilyFeature
import dev.jason.gboardpatches.patches.gboard.shared.gboardFlagFamilyFeaturePatch

internal val gboardAiWritingToolsFlagValuePatch = gboardFlagFamilyFeaturePatch(
    description = "以 typed flag tuple 啟用 Writing Tools 與官方 backend selector。",
    feature = GboardFlagFamilyFeature.AI_WRITING_TOOLS,
)
