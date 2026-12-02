package dev.jason.gboardpatches.patches.gboard.features.linebreakautospace

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import dev.jason.gboardpatches.patches.gboard.shared.findMutableMethodOrThrow
import dev.jason.gboardpatches.patches.gboard.shared.gboardPatchesExtensionCarrierPatch
import dev.jason.gboardpatches.patches.gboard.shared.isMethodReference
import dev.jason.gboardpatches.patches.gboard.shared.methodCallIndices
import dev.jason.gboardpatches.patches.gboard.shared.runtimeabi.RuntimeAbiCatalog
import dev.jason.gboardpatches.patches.gboard.shared.runtimeabi.RuntimeCallEmitter
import dev.jason.gboardpatches.patches.gboard.shared.runtimeabi.RuntimeCallId
import dev.jason.gboardpatches.patches.shared.Constants.COMPATIBILITY_GBOARD

internal val gboardLineBreakAutoSpaceBytecodePatch = bytecodePatch(
    description = "在 IME 輸入事件、onUpdateSelection 與 decoder runtime params 注入觀察點，讓游標後為換行時也套用標點後自動空格。",
) {
    compatibleWith(COMPATIBILITY_GBOARD)
    dependsOn(gboardPatchesExtensionCarrierPatch)

    execute {
        findMutableMethodOrThrow(
            classType = INPUT_SERVICE_CLASS,
            name = INPUT_EVENT_NAME,
            returnType = "V",
            parameterTypes = listOf(INPUT_EVENT_TYPE),
        ).applyLineBreakAutoSpaceEntry(
            RuntimeCallId.LINE_BREAK_AUTO_SPACE_RUNTIME_ON_INPUT_EVENT,
            "p0 .. p1",
        )

        findMutableMethodOrThrow(
            classType = INPUT_SERVICE_CLASS,
            name = UPDATE_SELECTION_NAME,
            returnType = "V",
            parameterTypes = List(6) { "I" },
        ).applyLineBreakAutoSpaceEntry(
            RuntimeCallId.LINE_BREAK_AUTO_SPACE_RUNTIME_ON_UPDATE_SELECTION,
            "p0 .. p6",
        )

        findMutableMethodOrThrow(
            classType = DECODER_CLASS,
            name = SET_RUNTIME_PARAMS_NAME,
            returnType = "Z",
            parameterTypes = listOf(RUNTIME_PARAMS_TYPE),
        ).applyLineBreakAutoSpaceRuntimeParamsObserver()
    }
}

/** Read-only observer at the method entry; the host's arguments are left untouched. */
internal fun MutableMethod.applyLineBreakAutoSpaceEntry(call: RuntimeCallId, registers: String) {
    val abi = RuntimeAbiCatalog.abi(call)
    val instructions = implementation?.instructions
        ?: error("No instructions in $definingClass->$name")
    val existing = instructions.count { it.isMethodReference(abi.reference) }
    if (existing > 0) {
        check(existing == 1) { "Malformed line break auto-space entry in $definingClass->$name" }
        return
    }
    addInstructions(0, RuntimeCallEmitter.invoke(call, registers))
}

/**
 * Observes the serialized runtime params right after they reach native code. The null check
 * above branches straight to the native call, so the observer must follow it, not precede it.
 */
internal fun MutableMethod.applyLineBreakAutoSpaceRuntimeParamsObserver() {
    val call = RuntimeCallId.LINE_BREAK_AUTO_SPACE_RUNTIME_ON_RUNTIME_PARAMS
    val abi = RuntimeAbiCatalog.abi(call)
    val code = implementation ?: error("No instructions in $definingClass->$name")
    val existing = code.instructions.count { it.isMethodReference(abi.reference) }
    if (existing > 0) {
        check(existing == 1) { "Malformed runtime params observer in $definingClass->$name" }
        return
    }
    val nativeCalls = methodCallIndices(
        definingClass = DECODER_CLASS,
        name = SET_RUNTIME_PARAMS_NATIVE_NAME,
        returnType = "V",
        parameterTypes = listOf("[B"),
    )
    check(nativeCalls.size == 1) {
        "Expected one $SET_RUNTIME_PARAMS_NATIVE_NAME call in $definingClass->$name, found ${nativeCalls.size}"
    }
    val nativeCall = code.instructions[nativeCalls.single()] as? FiveRegisterInstruction
        ?: error("$SET_RUNTIME_PARAMS_NATIVE_NAME call is not a five-register invoke")
    val firstParameterRegister = code.registerCount - (1 + parameterTypes.size)
    val register = nativeCall.registerC
    val registerName = if (register < firstParameterRegister) {
        "v$register"
    } else {
        "p${register - firstParameterRegister}"
    }
    addInstructions(nativeCalls.single() + 1, RuntimeCallEmitter.invoke(call, registerName))
}

private const val INPUT_SERVICE_CLASS = "Lphr;"
private const val INPUT_EVENT_NAME = "dG"
private const val INPUT_EVENT_TYPE = "Lohe;"
private const val UPDATE_SELECTION_NAME = "onUpdateSelection"
private const val DECODER_CLASS = "Lcom/google/android/keyboard/client/delight5/Decoder;"
private const val SET_RUNTIME_PARAMS_NAME = "setRuntimeParams"
private const val SET_RUNTIME_PARAMS_NATIVE_NAME = "setRuntimeParamsNative"
private const val RUNTIME_PARAMS_TYPE = "Lyxf;"
