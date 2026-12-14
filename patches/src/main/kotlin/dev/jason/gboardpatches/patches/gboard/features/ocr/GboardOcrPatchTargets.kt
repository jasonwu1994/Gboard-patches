package dev.jason.gboardpatches.patches.gboard.features.ocr

import dev.jason.gboardpatches.patches.gboard.shared.GboardMethodTarget
import dev.jason.gboardpatches.patches.gboard.shared.GboardFieldTarget
import dev.jason.gboardpatches.patches.gboard.shared.mutableClass
import app.morphe.patcher.patch.BytecodePatchContext
import app.morphe.patcher.util.proxy.mutableTypes.MutableClass
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.AccessFlags

internal object GboardOcrPatchTargets {
    val taskCompletionListener = GboardMethodTarget("Lmgt;", "l", listOf("Lmgm;"), "V")

    internal fun requireTaskCompletionRegistration(owner: MutableClass): MutableMethod {
        val method = taskCompletionListener.resolve(owner)
        check(owner.accessFlags == (AccessFlags.PUBLIC.value or AccessFlags.ABSTRACT.value))
        check(method.accessFlags == AccessFlags.PUBLIC.value) { "Expected public instance task registration" }
        return method
    }

    fun preflight(context: BytecodePatchContext) {
        val methods = listOf(configLabel, languageHint, loggingLibrary, optionalModuleName, moduleId,
            moduleAvailability, optionalModuleBuilder, moduleManagerRequest, thinRecognizerInit) + listOf(
            GboardMethodTarget("Llhz;", "<init>", listOf("Ljava/lang/String;", "I", "J", "Z"), "V"),
            GboardMethodTarget("Lzxg;", "b", emptyList(), "Lzxg;"),
            GboardMethodTarget("Lzxg;", "a", emptyList(), "Landroid/content/Context;"),
            GboardMethodTarget("Llsb;", "a", listOf("Landroid/content/Context;", "Ljava/lang/String;"), "I"),
            GboardMethodTarget("Llsb;", "d", listOf("Landroid/content/Context;", "Llsa;", "Ljava/lang/String;"), "Llsb;"),
            GboardMethodTarget("Llsb;", "c", listOf("Ljava/lang/String;"), "Landroid/os/IBinder;"),
            GboardMethodTarget("Llro;", "<init>", listOf("Ljava/lang/Object;"), "V"),
            GboardMethodTarget("Laatz;", "<init>", listOf("Landroid/os/IBinder;"), "V"),
            GboardMethodTarget("Laaty;", "<init>", listOf("Landroid/os/IBinder;"), "V"),
            GboardMethodTarget("Lemk;", "a", emptyList(), "Landroid/os/Parcel;"),
            GboardMethodTarget("Lemk;", "A", listOf("I", "Landroid/os/Parcel;"), "Landroid/os/Parcel;"),
            GboardMethodTarget("Lemk;", "D", listOf("I", "Landroid/os/Parcel;"), "V"),
            GboardMethodTarget("Lemm;", "d", listOf("Landroid/os/Parcel;", "Landroid/os/IInterface;"), "V"),
            GboardMethodTarget("Lemm;", "c", listOf("Landroid/os/Parcel;", "Landroid/os/Parcelable;"), "V"),
            GboardMethodTarget("Laaue;", "<init>", listOf("Ljava/lang/String;", "Ljava/lang/String;", "Ljava/lang/String;", "Z", "I", "Ljava/lang/String;", "Z"), "V"),
            GboardMethodTarget("Laaui;", "b", emptyList(), "V"),
            GboardMethodTarget("Lzxm;", "<init>", listOf("[Llhz;"), "V"),
            GboardMethodTarget("Llpq;", "<init>", listOf("Landroid/content/Context;"), "V"),
            GboardMethodTarget("Llpq;", "a", listOf("[Lljr;"), "Lmgt;"),
            GboardMethodTarget("Llpq;", "b", listOf("Llox;"), "V"),
            GboardMethodTarget("Llpq;", "c", listOf("Lnyp;"), "Lmgt;"),
            GboardMethodTarget("Lnyp;", "<init>", listOf("Ljava/util/List;", "Llox;"), "V"),
            GboardMethodTarget("Llox;", "a", listOf("Llpd;"), "V"),
            GboardMethodTarget("Lmgm;", "a", listOf("Lmgt;"), "V"),
            GboardMethodTarget("Lmgt;", "g", emptyList(), "Z"),
            GboardMethodTarget("Lmgt;", "e", emptyList(), "Ljava/lang/Object;"),
            GboardMethodTarget("Lmgt;", "d", emptyList(), "Ljava/lang/Exception;"),
        )
        methods.forEach { it.resolve(context) }
        requireTaskCompletionRegistration(context.mutableClass("Lmgt;"))
        listOf(
            GboardFieldTarget("Laaui;", "a", "Landroid/content/Context;"),
            GboardFieldTarget("Laaui;", "b", "Laatw;"),
            GboardFieldTarget("Laaui;", "f", "Laaty;"),
            GboardFieldTarget("Llsb;", "b", "Llsa;"),
            GboardFieldTarget("Llhz;", "a", "Ljava/lang/String;"),
            GboardFieldTarget("Llpd;", "b", "I"), GboardFieldTarget("Llpd;", "e", "I"),
            GboardFieldTarget("Llpb;", "a", "I"), GboardFieldTarget("Llpb;", "b", "Z"),
        ).forEach { it.resolve(context) }
        check(context.mutableClass("Laatz;").superclass == "Lemk;")
        check(context.mutableClass("Laaty;").superclass == "Lemk;")
        check("Laatw;" in context.mutableClass("Laaut;").interfaces)
        check("Lljr;" in context.mutableClass("Lzxm;").interfaces)
    }
    val configLabel = method("b", "Ljava/lang/String;")
    val languageHint = method("c", "Ljava/lang/String;")
    val loggingLibrary = method("d", "Ljava/lang/String;")
    val optionalModuleName = method("e", "Ljava/lang/String;")
    val moduleId = method("f", "Ljava/lang/String;")
    val moduleAvailability = method("g", "Z")

    val optionalModuleBuilder = GboardMethodTarget(
        classType = "Lzwz;",
        name = "n",
        parameterTypes = listOf("Laatw;"),
        returnType = "[Llhz;",
    )
    val moduleManagerRequest = GboardMethodTarget(
        classType = "Laauo;",
        name = "a",
        parameterTypes = emptyList(),
        returnType = "[Llhz;",
    )
    val thinRecognizerInit = GboardMethodTarget(
        classType = "Laaui;",
        name = "a",
        parameterTypes = emptyList(),
        returnType = "V",
    )

    private fun method(name: String, returnType: String) = GboardMethodTarget(
        classType = "Laaut;",
        name = name,
        parameterTypes = emptyList(),
        returnType = returnType,
    )
}
