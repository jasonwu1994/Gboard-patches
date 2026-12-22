package dev.jason.gboardpatches.patches.gboard.features.toolbardirection

import app.morphe.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import dev.jason.gboardpatches.patches.gboard.features.editingaccesspoints.GboardEditingAccessPointsTargets
import dev.jason.gboardpatches.patches.gboard.shared.GboardMethodTarget
import dev.jason.gboardpatches.patches.gboard.shared.applyVoidExitLifecycleDelegate
import dev.jason.gboardpatches.patches.gboard.shared.findMutableMethodOrThrow
import dev.jason.gboardpatches.patches.gboard.shared.gboardPatchesExtensionCarrierPatch
import dev.jason.gboardpatches.patches.gboard.shared.runtimeabi.RuntimeCallId
import dev.jason.gboardpatches.patches.shared.Constants.COMPATIBILITY_GBOARD

/** Gboard's InputMethodService.onComputeInsets override (same owner as the lifecycle targets). */
internal val GBOARD_ON_COMPUTE_INSETS = GboardMethodTarget(
    "Lpki;",
    "onComputeInsets",
    listOf("Landroid/inputmethodservice/InputMethodService\$Insets;"),
    "V",
)

/**
 * Hands the IME service to the Fixed Toolbar Direction runtime once the input view has started,
 * and lets the steady-insets runtime adjust the insets Gboard computes before they are reported.
 */
internal val gboardToolbarDirectionLifecyclePatch = bytecodePatch(
    description = "Hook onStartInputView and onComputeInsets for Fixed Toolbar Direction.",
) {
    compatibleWith(COMPATIBILITY_GBOARD)
    dependsOn(gboardPatchesExtensionCarrierPatch)
    execute {
        findMutableMethodOrThrow(GboardEditingAccessPointsTargets.startView)
            .applyVoidExitLifecycleDelegate(RuntimeCallId.FIXED_TOOLBAR_DIRECTION_START, "p0 .. p0")

        val computeInsets = findMutableMethodOrThrow(GBOARD_ON_COMPUTE_INSETS)
        val implementation = computeInsets.implementation
            ?: error("No body: ${GBOARD_ON_COMPUTE_INSETS.reference}")
        // p0 (this) and p1 (insets) are the last two registers; the exit delegate reads them.
        val parameterRegisters = setOf(implementation.registerCount - 2, implementation.registerCount - 1)
        check(implementation.instructions.none { instruction ->
            instruction is OneRegisterInstruction && instruction.opcode.setsRegister() &&
                (instruction.registerA in parameterRegisters ||
                    instruction.opcode.setsWideRegister() && instruction.registerA + 1 in parameterRegisters)
        }) { "onComputeInsets overwrites its parameters; the insets delegate would read stale values" }
        computeInsets.applyVoidExitLifecycleDelegate(
            RuntimeCallId.FIXED_TOOLBAR_DIRECTION_AFTER_COMPUTE_INSETS, "p0 .. p1")
    }
}
