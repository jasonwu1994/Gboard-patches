package dev.jason.gboardpatches.patches.gboard.features.secondtoolbar

import app.morphe.patcher.patch.bytecodePatch
import dev.jason.gboardpatches.patches.gboard.features.editingaccesspoints.GboardEditingAccessPointsTargets
import dev.jason.gboardpatches.patches.gboard.shared.applyEntryLifecycleDelegate
import dev.jason.gboardpatches.patches.gboard.shared.applyVoidExitLifecycleDelegate
import dev.jason.gboardpatches.patches.gboard.shared.findMutableMethodOrThrow
import dev.jason.gboardpatches.patches.gboard.shared.gboardPatchesExtensionCarrierPatch
import dev.jason.gboardpatches.patches.gboard.shared.runtimeabi.RuntimeCallId
import dev.jason.gboardpatches.patches.shared.Constants.COMPATIBILITY_GBOARD

internal val gboardSecondToolbarLifecyclePatch = bytecodePatch(
    description = "接入 Second Toolbar Row 的 input session lifecycle。",
) {
    compatibleWith(COMPATIBILITY_GBOARD)
    dependsOn(gboardPatchesExtensionCarrierPatch)
    execute {
        GboardEditingAccessPointsTargets.validate(this)
        GboardEditingAccessPointsTargets.resetMethods.forEach { target ->
            findMutableMethodOrThrow(target)
                .applyEntryLifecycleDelegate(RuntimeCallId.SECOND_TOOLBAR_END)
        }
        findMutableMethodOrThrow(GboardEditingAccessPointsTargets.startView)
            .applyVoidExitLifecycleDelegate(RuntimeCallId.SECOND_TOOLBAR_START, "p0 .. p0")
    }
}
