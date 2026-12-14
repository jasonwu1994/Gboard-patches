package dev.jason.gboardpatches.patches.gboard.features.writingtools

import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import dev.jason.gboardpatches.patches.gboard.shared.GboardMethodTarget
import dev.jason.gboardpatches.patches.gboard.shared.addInstructionsBeforeReturnOnAllPaths
import dev.jason.gboardpatches.patches.gboard.shared.gboardPatchesExtensionCarrierPatch
import dev.jason.gboardpatches.patches.gboard.shared.isMethodReference
import dev.jason.gboardpatches.patches.gboard.shared.isOpcode
import dev.jason.gboardpatches.patches.gboard.shared.runtimeabi.RuntimeAbiCatalog
import dev.jason.gboardpatches.patches.gboard.shared.runtimeabi.RuntimeCallEmitter
import dev.jason.gboardpatches.patches.gboard.shared.runtimeabi.RuntimeCallId
import dev.jason.gboardpatches.patches.shared.Constants.COMPATIBILITY_GBOARD

/** GenAI handler-type reader; its result drives the current-handler provisioned tags. */
internal val writingToolsEntranceHandlerType = GboardMethodTarget(
    classType = "Lrcj;",
    name = "b",
    parameterTypes = emptyList(),
    returnType = "I",
)

private val ENTRANCE_RUNTIME_CALL = RuntimeCallId.AI_WRITING_TOOLS_RUNTIME_APPLY_ENTRANCE_HANDLER_TYPE

/**
 * Keeps the Writing Tools toolbar entrance reachable with the Gboard server backend: the
 * handler-type reader result passes through the runtime, which maps "no handler started" to the
 * proofread handler only while the feature is enabled with that backend.
 */
internal val gboardAiWritingToolsEntrancePatch = bytecodePatch(
    description = "讓伺服器後端的 Writing Tools 工具列入口可以載入。",
) {
    compatibleWith(COMPATIBILITY_GBOARD)
    dependsOn(gboardPatchesExtensionCarrierPatch)

    execute {
        writingToolsEntranceHandlerType.resolve(this).applyEntranceHandlerTypeDelegate()
    }
}

internal fun MutableMethod.applyEntranceHandlerTypeDelegate() {
    val reference = RuntimeAbiCatalog.abi(ENTRANCE_RUNTIME_CALL).reference
    val instructions = implementation?.instructions ?: error("No instructions in $definingClass->$name")
    val existing = instructions.count { it.isMethodReference(reference) }
    if (existing > 0) {
        check(existing == 1) { "Duplicate Writing Tools entrance delegate" }
        return
    }
    check(accessFlags == (AccessFlags.PUBLIC.value or AccessFlags.STATIC.value)) {
        "Writing Tools handler-type reader must stay public static"
    }
    val returns = instructions.indices.filter { instructions[it].isOpcode("RETURN") }
    check(returns.size == 1) { "Writing Tools handler-type reader must have a single int return" }
    val register = (instructions[returns.single()] as OneRegisterInstruction).registerA
    // The writing_tools-on and started-handler paths branch straight to the return; the
    // delegate has to see every result, so keep those branch targets in front of it.
    addInstructionsBeforeReturnOnAllPaths(
        returns.single(),
        """
            ${RuntimeCallEmitter.invoke(ENTRANCE_RUNTIME_CALL, "v$register")}
            move-result v$register
        """.trimIndent(),
    )
}
