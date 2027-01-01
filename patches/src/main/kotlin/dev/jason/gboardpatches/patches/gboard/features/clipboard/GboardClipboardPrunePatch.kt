package dev.jason.gboardpatches.patches.gboard.features.clipboard

import app.morphe.patcher.patch.BytecodePatchContext
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import dev.jason.gboardpatches.patches.gboard.shared.findMutableMethodOrThrow
import dev.jason.gboardpatches.patches.gboard.shared.gboardPatchesExtensionCarrierPatch
import dev.jason.gboardpatches.patches.gboard.shared.runtimeabi.RuntimeAbiCatalog
import dev.jason.gboardpatches.patches.gboard.shared.runtimeabi.RuntimeCallEmitter
import dev.jason.gboardpatches.patches.gboard.shared.runtimeabi.RuntimeCallId

private val PRUNE_RUNTIME_CALL = RuntimeCallId.CLIPBOARD_RUNTIME_HANDLE_CUSTOM_PRUNE

internal val gboardClipboardPrunePatch = bytecodePatch(
    description = "調整 clipboard DB prune 策略"
) {
    dependsOn(gboardPatchesExtensionCarrierPatch)

    execute {
        val mutableMethod = findMutableMethodOrThrow(
            classType = CLIPBOARD_PRUNE_CALLABLE_CLASS,
            name = "h",
            returnType = "V",
            parameterTypes = emptyList()
        )
        mutableMethod.applyClipboardPruneDelegate()
    }
}

internal fun MutableMethod.applyClipboardPruneDelegate() {
    requireExactClipboardTarget(
        CLIPBOARD_PRUNE_CALLABLE_CLASS,
        "h",
        "V",
        emptyList(),
    )
    applyClipboardBooleanGate(
        descriptor = RuntimeAbiCatalog.abi(PRUNE_RUNTIME_CALL).reference,
        invocation = RuntimeCallEmitter.invoke(PRUNE_RUNTIME_CALL, "p0 .. p0"),
    )
}
