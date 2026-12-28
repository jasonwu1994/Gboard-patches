package dev.jason.gboardpatches.patches.gboard.features.clipboard

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.OffsetInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import dev.jason.gboardpatches.patches.gboard.shared.VerifiedTransformationPlan
import dev.jason.gboardpatches.patches.gboard.shared.VerifiedTransformationState
import dev.jason.gboardpatches.patches.gboard.shared.applyVerified
import dev.jason.gboardpatches.patches.gboard.shared.gboardStructuralFingerprint
import dev.jason.gboardpatches.patches.gboard.shared.isInvoke
import dev.jason.gboardpatches.patches.gboard.shared.isMethodReferenceInClass
import dev.jason.gboardpatches.patches.gboard.shared.isOpcode

internal fun MutableMethod.requireExactClipboardTarget(
    owner: String,
    methodName: String,
    methodReturnType: String,
    methodParameterTypes: List<String>,
) {
    check(
        definingClass == owner &&
            name == methodName &&
            returnType == methodReturnType &&
            parameterTypes == methodParameterTypes,
    ) {
        "Refusing non-target Clipboard method $definingClass->$name" +
            "(${parameterTypes.joinToString("")})$returnType"
    }
}

internal fun MutableMethod.p0Register(): Int {
    val implementation = implementation ?: error("No instructions in $definingClass->$name")
    return implementation.registerCount - parameterTypes.size - 1
}

internal fun Instruction.isExactRangeInvoke(
    descriptor: String,
    startRegister: Int,
    registerCount: Int,
): Boolean =
    isInvoke(
        "INVOKE_STATIC_RANGE",
        descriptor,
        *(startRegister until startRegister + registerCount).toList().toIntArray(),
    )

internal fun Iterable<Instruction>.clipboardRuntimeReferenceCount(): Int = count {
    it.isMethodReferenceInClass(CLIPBOARD_RUNTIME_CLASS)
}

internal fun MutableMethod.clipboardStructuralFingerprint(): String =
    gboardStructuralFingerprint()

internal fun List<Instruction>.hasExactBranchTarget(
    branchIndex: Int,
    targetIndex: Int,
): Boolean {
    val branch = getOrNull(branchIndex) as? OffsetInstruction ?: return false
    if (targetIndex !in indices) return false
    return codeAddressOf(branchIndex) + branch.codeOffset == codeAddressOf(targetIndex)
}

private fun List<Instruction>.codeAddressOf(index: Int): Int =
    take(index).sumOf { instruction -> instruction.codeUnits }

// Both operations return void. A true result means the runtime owns the operation.
internal fun MutableMethod.applyClipboardBooleanGate(descriptor: String, invocation: String) {
    check(!AccessFlags.STATIC.isSet(accessFlags) && p0Register() > 0) {
        "Clipboard gate needs an instance and a local register in $definingClass->$name"
    }
    applyVerified(
        VerifiedTransformationPlan(
            targetName = "$definingClass->$name()V",
            classify = { it.classifyClipboardBooleanGate(descriptor) },
            mutate = { method ->
                method.addInstructions(0, """
                    $invocation
                    move-result v0
                    if-eqz v0, :stock
                    return-void
                    :stock
                    nop
                """.trimIndent())
                method
            },
        ),
    )
}

private fun MutableMethod.classifyClipboardBooleanGate(descriptor: String): VerifiedTransformationState {
    val instructions = implementation?.instructions
        ?: error("No instructions in $definingClass->$name")
    return when (instructions.clipboardRuntimeReferenceCount()) {
        0 -> VerifiedTransformationState.STOCK
        1 -> if (instructions.size > 5 &&
            instructions[0].isExactRangeInvoke(descriptor, p0Register(), 1) &&
            instructions[1].isOpcode("MOVE_RESULT") &&
            (instructions[1] as? OneRegisterInstruction)?.registerA == 0 &&
            instructions[2].isOpcode("IF_EQZ") &&
            (instructions[2] as? OneRegisterInstruction)?.registerA == 0 &&
            instructions.hasExactBranchTarget(2, 4) &&
            instructions[3].isOpcode("RETURN_VOID") &&
            instructions[4].isOpcode("NOP")
        ) {
            VerifiedTransformationState.PATCHED
        } else {
            VerifiedTransformationState.MALFORMED
        }
        else -> VerifiedTransformationState.MALFORMED
    }
}
