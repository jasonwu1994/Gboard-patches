package dev.jason.gboardpatches.patches.gboard.features.featureflags

import dev.jason.gboardpatches.patches.gboard.shared.GboardFlagFamilyFeature
import dev.jason.gboardpatches.patches.gboard.shared.gboardFlagFamilyFeaturePatch

internal val gboardDeviceIntelligenceFlagValuePatch = gboardFlagFamilyFeaturePatch(
    description = "Force only the selected Device Intelligence rollout flag.",
    feature = GboardFlagFamilyFeature.DEVICE_INTELLIGENCE,
)

internal val gboardGrammarCheckerFlagValuePatch = gboardFlagFamilyFeaturePatch(
    description = "Force only the selected Grammar Checker rollout flag.",
    feature = GboardFlagFamilyFeature.GRAMMAR_CHECKER,
)

internal val gboardInlineSuggestionsFlagValuePatch = gboardFlagFamilyFeaturePatch(
    description = "Apply the Smart Compose flags and next word threshold normally sent remotely.",
    feature = GboardFlagFamilyFeature.INLINE_SUGGESTIONS,
    verifyTarget = { verifyInlineSuggestionsOverrideLayer() },
)

internal val gboardKeyShapeSelectionFlagValuePatch = gboardFlagFamilyFeaturePatch(
    description = "Force only the selected Key Shape Selection rollout flag.",
    feature = GboardFlagFamilyFeature.KEY_SHAPE_SELECTION,
)
