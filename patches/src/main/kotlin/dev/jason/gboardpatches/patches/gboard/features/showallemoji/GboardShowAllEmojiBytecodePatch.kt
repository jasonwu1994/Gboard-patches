package dev.jason.gboardpatches.patches.gboard.features.showallemoji

import app.morphe.patcher.patch.BytecodePatchContext
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.proxy.mutableTypes.MutableClass
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod.Companion.toMutable
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.StringReference
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import com.android.tools.smali.dexlib2.util.MethodUtil
import dev.jason.gboardpatches.patches.gboard.shared.addHelperMethodIfMissing
import dev.jason.gboardpatches.patches.gboard.shared.gboardPatchesExtensionCarrierPatch
import dev.jason.gboardpatches.patches.gboard.shared.mutableClass
import dev.jason.gboardpatches.patches.gboard.shared.runtimeabi.RuntimeCallEmitter
import dev.jason.gboardpatches.patches.gboard.shared.runtimeabi.RuntimeCallId
import dev.jason.gboardpatches.patches.shared.Constants.COMPATIBILITY_GBOARD

internal val gboardShowAllEmojiBytecodePatch = bytecodePatch(
    description = "將 Gboard 檢查字型能否顯示表情符號的結果交給 runtime 決定是否保留。",
) {
    compatibleWith(COMPATIBILITY_GBOARD)
    dependsOn(gboardPatchesExtensionCarrierPatch)

    execute {
        mutableClass(findRenderableCheckerType()).wrapRenderableChecks()
    }
}

/** The class name changes with every Gboard release; the name it registers for logging does not. */
private fun BytecodePatchContext.findRenderableCheckerType(): String {
    val candidates = mutableListOf<String>()
    classDefForEach { if (it.isRenderableChecker()) candidates.add(it.type) }
    return candidates.singleOrNull()
        ?: error("Expected one class logging as $CHECKER_LOG_NAME, found $candidates")
}

internal fun ClassDef.isRenderableChecker(): Boolean =
    methods.any { method ->
        method.name == "<clinit>" && method.implementation?.instructions?.any { instruction ->
            ((instruction as? ReferenceInstruction)?.reference as? StringReference)?.string ==
                CHECKER_LOG_NAME
        } == true
    }

/**
 * Two checks, told apart by shape only: `(String)` asks the system font and `(String, metadata)`
 * asks the emoji support of the app being typed in. The stock bodies move to helpers unchanged, so
 * nothing here depends on their instructions or registers.
 */
internal fun MutableClass.wrapRenderableChecks() {
    check(methods.none { it.name.startsWith(STOCK_PREFIX) }) {
        "Emoji renderable checks are already wrapped in $type"
    }
    // Reading `virtualMethods` here would freeze it, and the dex writer would miss the wrappers.
    val checks = methods.filter { it.isRenderableCheck() }
    check(checks.map { it.parameterTypes.size }.sorted() == listOf(1, 2)) {
        "Unexpected emoji renderable checks in $type: " +
            checks.map { "${it.name}(${it.parameterTypes.joinToString("")})" }
    }
    checks.forEach(::wrapRenderableCheck)
}

private fun Method.isRenderableCheck(): Boolean =
    !MethodUtil.isDirect(this) && returnType == "Z" && parameterTypes.size in 1..2 &&
        parameterTypes.first().toString() == "Ljava/lang/String;" &&
        (parameterTypes.size == 1 || parameterTypes[1].startsWith("L"))

private fun MutableClass.wrapRenderableCheck(method: MutableMethod) {
    val helper = STOCK_PREFIX + method.name
    val parameters = method.parameterTypes.map { it.toString() }
    val stock = ImmutableMethod(
        type,
        helper,
        method.parameters,
        method.returnType,
        AccessFlags.PRIVATE.value or AccessFlags.FINAL.value,
        method.annotations,
        method.hiddenApiRestrictions,
        method.implementation,
    ).toMutable()
    check(methods.remove(method) && methods.add(stock)) { "Unable to move $type->${method.name}" }
    addHelperMethodIfMissing(
        name = method.name,
        parameterTypes = parameters,
        returnType = method.returnType,
        accessFlags = method.accessFlags,
        registerCount = parameters.size + 2,
        body = """
            invoke-direct/range {p0 .. p${parameters.size}}, $type->$helper(${parameters.joinToString("")})Z
            move-result v0
            ${RuntimeCallEmitter.invoke(RuntimeCallId.SHOW_ALL_EMOJI_RUNTIME_ON_RENDERABLE_CHECKED, "p1, v0")}
            move-result v0
            return v0
        """,
    )
}

internal const val CHECKER_LOG_NAME =
    "com/google/android/libraries/inputmethod/emoji/renderer/UnicodeRenderableChecker"
internal const val STOCK_PREFIX = "gboardPatchesStockRenderable_"
