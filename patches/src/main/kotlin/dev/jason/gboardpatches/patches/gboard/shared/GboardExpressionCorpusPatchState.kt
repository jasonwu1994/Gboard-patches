package dev.jason.gboardpatches.patches.gboard.shared

import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.AccessFlags

internal enum class GboardExpressionCorpusPatchState {
    STOCK,
    CUSTOM_ONLY,
    TAB_ONLY,
    COMPOSED,
}

internal fun MutableMethod.requireGboardExpressionCorpusPatchState():
    GboardExpressionCorpusPatchState {
    check(
        definingClass == EXPRESSION_CORPUS_MANAGER_CLASS &&
            name == EXPRESSION_CORPUS_MANAGER_METHOD &&
            returnType == EXPRESSION_CORPUS_MANAGER_RETURN_TYPE &&
            parameterTypes == EXPRESSION_CORPUS_MANAGER_PARAMETERS,
    ) {
        "Refusing non-target expression corpus method " +
            "$definingClass->$name(${parameterTypes.joinToString("")})$returnType"
    }
    check(accessFlags == EXPECTED_ACCESS_FLAGS) {
        "Unexpected access flags in $EXPRESSION_CORPUS_MANAGER_DESCRIPTOR: $accessFlags"
    }
    val fingerprint = gboardStructuralFingerprint()
    return when (fingerprint) {
        STOCK_FINGERPRINT -> GboardExpressionCorpusPatchState.STOCK
        CUSTOM_ONLY_FINGERPRINT -> GboardExpressionCorpusPatchState.CUSTOM_ONLY
        TAB_ONLY_FINGERPRINT -> GboardExpressionCorpusPatchState.TAB_ONLY
        COMPOSED_FINGERPRINT -> GboardExpressionCorpusPatchState.COMPOSED
        else -> error(
            "Unexpected expression corpus structure in $EXPRESSION_CORPUS_MANAGER_DESCRIPTOR: " +
                fingerprint,
        )
    }
}

private const val EXPRESSION_CORPUS_MANAGER_CLASS = "Lgzo;"
private const val EXPRESSION_CORPUS_MANAGER_METHOD = "a"
private const val EXPRESSION_CORPUS_MANAGER_RETURN_TYPE = "Lwyx;"
private val EXPRESSION_CORPUS_MANAGER_PARAMETERS =
    listOf("Landroid/view/inputmethod/EditorInfo;", "Z")
private const val EXPRESSION_CORPUS_MANAGER_DESCRIPTOR =
    "Lgzo;->a(Landroid/view/inputmethod/EditorInfo;Z)Lwyx;"
private val EXPECTED_ACCESS_FLAGS = AccessFlags.PUBLIC.value or AccessFlags.FINAL.value
private const val STOCK_FINGERPRINT =
    "ec1c805ab4a8613109f130319f42e16ce56369c191dc6865918cca5baed06003"
private const val CUSTOM_ONLY_FINGERPRINT =
    "e11b1c1032729290f94d41d4e5bd5b4da8951e0460583272d391293d6f97b40c"
private const val TAB_ONLY_FINGERPRINT =
    "7cda0bf812864a2370f5480d8496974f9566658eb6dc1c7505a7317bfb327663"
private const val COMPOSED_FINGERPRINT =
    "035f04de4042e63dc80cc21f9492f041c7d35f52998f350e4da52000b9925574"
