package dev.jason.gboardpatches.patches.gboard.features.splitkeyboard

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.addInstructionsWithLabels
import app.morphe.patcher.patch.bytecodePatch
import dev.jason.gboardpatches.patches.gboard.shared.findMutableMethodOrThrow
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import app.morphe.patcher.util.smali.ExternalLabel
import app.morphe.patcher.util.proxy.mutableTypes.MutableClass
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod.Companion.toMutable
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import dev.jason.gboardpatches.patches.gboard.shared.addHelperMethodIfMissing
import dev.jason.gboardpatches.patches.gboard.shared.gboardPatchesExtensionCarrierPatch
import dev.jason.gboardpatches.patches.gboard.shared.isMethodReference
import dev.jason.gboardpatches.patches.gboard.shared.isOpcode
import dev.jason.gboardpatches.patches.gboard.shared.returnInstructionIndices
import dev.jason.gboardpatches.patches.gboard.shared.runtimeabi.RuntimeAbiCatalog
import dev.jason.gboardpatches.patches.gboard.shared.runtimeabi.RuntimeCallEmitter
import dev.jason.gboardpatches.patches.gboard.shared.runtimeabi.RuntimeCallId
import dev.jason.gboardpatches.patches.shared.Constants.COMPATIBILITY_GBOARD


internal val gboardSplitKeyboardModePatch = bytecodePatch(
    description = "加入自動分離生命週期與目前已分離時的還原動作橋接",
) {
    compatibleWith(COMPATIBILITY_GBOARD)
    dependsOn(gboardPatchesExtensionCarrierPatch)

    execute {
        val eligibility = findMutableMethodOrThrow(GboardSplitKeyboardTargets.splitEligibility)
        val rewritten = eligibility.applySplitKeyboardEligibilityOverrides()
        if (rewritten !== eligibility) {
            val owner = GboardSplitKeyboardTargets.splitEligibility.ownerClass(this)
            check(owner.methods.remove(eligibility)) { "Native Split eligibility method disappeared" }
            check(owner.methods.add(rewritten)) { "Duplicate Split eligibility method" }
        }
        val modeOwner = GboardSplitKeyboardTargets.modeAttach.ownerClass(this)
        applySplitKeyboardModeLifecycleWrapper(
            modeOwner,
            GboardSplitKeyboardTargets.modeAttach.resolve(modeOwner),
        )
        applySplitKeyboardModeLifecycleWrapper(
            modeOwner,
            GboardSplitKeyboardTargets.modeEnvironmentReload.resolve(modeOwner),
        )
        findMutableMethodOrThrow(GboardSplitKeyboardTargets.splitAction)
            .applySplitKeyboardActionInterceptor()
    }
}

/**
 * Runs the auto-split check after the mode controller's attach / environment reload, like an
 * after-hook. The stock bodies end by reusing p0 for other objects and branch into one merged
 * return, so the stock body moves into a private helper and the public method calls it first and
 * then the runtime with the controller itself.
 */
internal fun applySplitKeyboardModeLifecycleWrapper(owner: MutableClass, target: MutableMethod) {
    val reference = RuntimeAbiCatalog.abi(
        RuntimeCallId.SPLIT_KEYBOARD_RUNTIME_AFTER_MODE_ENVIRONMENT_CHANGED,
    ).reference
    check(target.definingClass == owner.type && target.returnType == "V" &&
        target.accessFlags and AccessFlags.STATIC.value == 0) {
        "Unexpected split keyboard lifecycle target ${target.definingClass}->${target.name}"
    }
    val parameterTypes = target.parameterTypes.map { it.toString() }
    val helper = SPLIT_MODE_STOCK_PREFIX + target.name
    val descriptor = "(${parameterTypes.joinToString("")})V"
    val stockCopy = owner.methods.firstOrNull {
        it.name == helper && it.parameterTypes.map { type -> type.toString() } == parameterTypes
    }
    val targetInstructions = target.implementation?.instructions?.toList()
        ?: error("No instructions in ${target.definingClass}->${target.name}")
    if (stockCopy != null) {
        check(targetInstructions.count { it.isMethodReference(reference) } == 1 &&
            targetInstructions.count {
                it.isMethodReference("${owner.type}->$helper$descriptor")
            } == 1) {
            "Malformed split keyboard lifecycle wrapper in ${owner.type}->${target.name}"
        }
        return
    }
    check(targetInstructions.none { it.isMethodReference(reference) }) {
        "Split keyboard lifecycle delegate already inlined in ${owner.type}->${target.name}"
    }
    check(parameterTypes.none { it == "J" || it == "D" }) {
        "Wide split keyboard lifecycle parameters are not supported"
    }
    owner.methods.add(
        ImmutableMethod(
            target.definingClass,
            helper,
            target.parameters,
            target.returnType,
            AccessFlags.PRIVATE.value or AccessFlags.FINAL.value,
            target.annotations,
            target.hiddenApiRestrictions,
            target.implementation,
        ).toMutable(),
    )
    check(owner.methods.remove(target)) { "Split keyboard lifecycle target disappeared" }
    val lastParameter = parameterTypes.size
    val stockCall = if (lastParameter == 0) {
        "invoke-direct {p0}, ${owner.type}->$helper$descriptor"
    } else {
        "invoke-direct/range {p0 .. p$lastParameter}, ${owner.type}->$helper$descriptor"
    }
    owner.addHelperMethodIfMissing(
        target.name,
        parameterTypes,
        "V",
        target.accessFlags,
        lastParameter + 1,
        """
            $stockCall
            ${RuntimeCallEmitter.invoke(
                RuntimeCallId.SPLIT_KEYBOARD_RUNTIME_AFTER_MODE_ENVIRONMENT_CHANGED,
                "p0",
            )}
            return-void
        """.trimIndent(),
    )
}

private const val SPLIT_MODE_STOCK_PREFIX = "jasondevStockMode"

internal fun MutableMethod.applySplitKeyboardActionInterceptor() {
    val abi = RuntimeAbiCatalog.abi(
        RuntimeCallId.SPLIT_KEYBOARD_RUNTIME_INTERCEPT_SPLIT_ACTION,
    )
    val instructions = implementation?.instructions
        ?: error("No instructions in $definingClass->$name")
    val existing = instructions.count { it.isMethodReference(abi.reference) }
    if (existing > 0) {
        check(existing == 1 && instructions.first().isMethodReference(abi.reference)) {
            "Malformed split keyboard action interceptor in $definingClass->$name"
        }
        return
    }
    addInstructions(0, "nop")
    val continuation = implementation!!.instructions[0]
    addInstructionsWithLabels(
        0,
        """
            ${RuntimeCallEmitter.invoke(
                RuntimeCallId.SPLIT_KEYBOARD_RUNTIME_INTERCEPT_SPLIT_ACTION,
                "p0",
            )}

            move-result v0

            if-eqz v0, :jasondev_continue_split_keyboard_action

            return-void
        """.trimIndent(),
        ExternalLabel("jasondev_continue_split_keyboard_action", continuation),
    )
}
