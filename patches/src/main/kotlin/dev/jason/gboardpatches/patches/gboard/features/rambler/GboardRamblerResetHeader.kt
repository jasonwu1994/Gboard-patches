package dev.jason.gboardpatches.patches.gboard.features.rambler

import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructionsWithLabels
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod.Companion.toMutable
import app.morphe.patcher.util.smali.ExternalLabel
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.StringReference
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import dev.jason.gboardpatches.patches.gboard.shared.gboardStructuralFingerprint
import dev.jason.gboardpatches.patches.gboard.shared.generated.GboardVersionBindings

internal fun MutableMethod.preservePendingRamblerResetCleanup(classes: List<ClassDef>) {
    check(GboardVersionBindings.targetVersion == "18.8.3")
    check(definingClass == "Lfmo;" && name == "k" && parameterTypes == listOf("Z") && returnType == "V")
    val byType = classes.associateBy { it.type }
    // Pin the reset, the session finish, both shade stop/start paths and the pending callback.
    // fmk.$cid is private, so the injected code identifies the reset callback by its public
    // fields: only the reset builds an fmk with (controller, session holder).
    val reviewed = listOf(
        Triple("Lfmo;", "k(Z)V", RAMBLER_RESET_FINGERPRINT),
        Triple("Lfmo;", "N()V", RAMBLER_SESSION_FINISH_FINGERPRINT),
        Triple("Lflw;", "e()V", RAMBLER_SHADE_STOP_FINGERPRINT),
        Triple("Lflw;", "a(Ljava/lang/Runnable;)V", RAMBLER_SHADE_START_FINGERPRINT),
        Triple("Lflx;", "c(Lflx;)V", RAMBLER_SHADER_COPY_FINGERPRINT),
    )
    val drift = reviewed.mapNotNull { (owner, signature, expected) ->
        val method = checkNotNull(byType[owner]).methods.single {
            "${it.name}(${it.parameterTypes.joinToString("")})${it.returnType}" == signature
        }
        val actual = method.toMutable().gboardStructuralFingerprint()
        if (actual == expected) null else "$owner->$signature=$actual"
    }
    check(drift.isEmpty()) { "Unexpected Rambler cleanup shape: ${drift.joinToString()}" }
    listOf(
        Triple("Lfmo;", "e", "Lflw;"), Triple("Lflw;", "e", "Lflx;"),
        Triple("Lflx;", "p", "Ljava/lang/Runnable;"),
        Triple("Lfmk;", "a", "Ljava/lang/Object;"), Triple("Lfmk;", "b", "Ljava/lang/Object;"),
        Triple("Llxg;", "a", "Ljava/lang/Object;"),
    ).forEach { (owner, fieldName, type) ->
        val field = checkNotNull(byType[owner]).fields.single { it.name == fieldName && it.type == type }
        check(field.accessFlags and (AccessFlags.PRIVATE.value or AccessFlags.STATIC.value) == 0) {
            "Inaccessible Rambler cleanup field: $owner->$fieldName"
        }
    }
    check("Ljava/lang/Runnable;" in checkNotNull(byType["Lfmk;"]).interfaces) {
        "Rambler reset callback is not Runnable"
    }
    val writers = classes.flatMap { owner -> owner.methods.flatMap { method ->
        method.implementation?.instructions?.toList().orEmpty().filter {
            it.opcode == Opcode.IPUT_OBJECT &&
                (it as? ReferenceInstruction)?.reference?.toString() == "Lflx;->p:Ljava/lang/Runnable;"
        }.map { "${owner.type}->${method.name}(${method.parameterTypes.joinToString("")})${method.returnType}" }
    } }.groupingBy { it }.eachCount()
    check(writers == mapOf(
        "Lfmo;->k(Z)V" to 1, "Lflw;->a(Ljava/lang/Runnable;)V" to 1, "Lflw;->e()V" to 1,
        "Lflx;->c(Lflx;)V" to 1,
    )) {
        "Unknown Rambler pending callback writer: $writers"
    }
    val instructions = checkNotNull(implementation).instructions.toList()
    // Both synchronous stops of a reset: finishing the previous session, and the direct fallback
    // stop. Run the outgoing reset callback first so stopping the shade cannot discard it.
    val sessionFinish = instructions.indices.single { index ->
        val call = instructions[index] as? FiveRegisterInstruction
        instructions[index].opcode == Opcode.INVOKE_VIRTUAL && call?.registerCount == 1 &&
            call.registerC == RESET_RECEIVER_REGISTER &&
            (instructions[index] as ReferenceInstruction).reference.toString() == "Lfmo;->N()V"
    }
    val directStop = instructions.indices.single { index ->
        instructions[index].opcode == Opcode.INVOKE_VIRTUAL &&
            (instructions[index] as ReferenceInstruction).reference.toString() == "Lflw;->e()V"
    }
    check(implementation!!.registerCount == RESET_REGISTER_COUNT) { "Rambler reset register drift" }
    listOf(directStop to "morphe_reset_stop_continue", sessionFinish to "morphe_reset_finish_continue")
        .sortedByDescending { it.first }
        .forEach { (index, label) ->
            addInstructionsWithLabels(index, ramblerPendingResetCleanup(label),
                ExternalLabel(label, implementation!!.instructions[index]))
        }
}

// Scratch registers v4..v8 are not live after either stop; p0 is v11 (11 locals).
private fun ramblerPendingResetCleanup(label: String) = """
    iget-object v4, p0, Lfmo;->e:Lflw;
    if-eqz v4, :$label
    iget-object v5, v4, Lflw;->e:Lflx;
    if-eqz v5, :$label
    iget-object v6, v5, Lflx;->p:Ljava/lang/Runnable;
    instance-of v7, v6, Lfmk;
    if-eqz v7, :$label
    check-cast v6, Lfmk;
    iget-object v7, v6, Lfmk;->a:Ljava/lang/Object;
    if-ne v7, p0, :$label
    iget-object v7, v6, Lfmk;->b:Ljava/lang/Object;
    instance-of v8, v7, Llxg;
    if-eqz v8, :$label
    check-cast v7, Llxg;
    iget-object v7, v7, Llxg;->a:Ljava/lang/Object;
    if-ne v7, v4, :$label
    const/4 v7, 0x0
    iput-object v7, v5, Lflx;->p:Ljava/lang/Runnable;
    invoke-virtual {v6}, Lfmk;->run()V
""".trimIndent()

private const val RESET_REGISTER_COUNT = 13
private const val RESET_RECEIVER_REGISTER = 11
private const val RAMBLER_RESET_FINGERPRINT =
    "6d2ee21c7a47a6584a71f8d52300390f7d79c373ad92f4c5537006d68d4f959e"
private const val RAMBLER_SESSION_FINISH_FINGERPRINT =
    "230df9d94616a120e451a469d2598422055e171cf061cc91d514424ccf3c6933"
private const val RAMBLER_SHADE_STOP_FINGERPRINT =
    "78dda8367be1d6bba88461a909d497ed9dea68c14f7ed51c0e4115116134447c"
private const val RAMBLER_SHADE_START_FINGERPRINT =
    "c0faf320cec1dc9fdc6ee7f550cd598630edca80ebfa0f30616a3b41fac30a2f"
private const val RAMBLER_SHADER_COPY_FINGERPRINT =
    "39b5d15fa6df5f7fb9381b83958b6fec756ff1dd7f7436346759be97eda8f879"

internal fun MutableMethod.clearRamblerResetHeaderWithoutShowing() {
    check(definingClass == "Lfnm;" && name == "Q" && parameterTypes.isEmpty() && returnType == "V")
    val instructions = checkNotNull(implementation).instructions.toList()
    val index = instructions.indices.single {
        (instructions[it] as? ReferenceInstruction)?.reference?.toString() ==
            "Lkab;->e(Ljava/lang/CharSequence;Lpvy;)V"
    }
    val call = instructions[index] as FiveRegisterInstruction
    val label = instructions.getOrNull(index - 2) as? ReferenceInstruction
    check(call.opcode == Opcode.INVOKE_VIRTUAL && call.registerCount == 3 &&
        (label?.reference as? StringReference)?.string == "" &&
        (label as? OneRegisterInstruction)?.registerA == call.registerD &&
        (instructions.getOrNull(index - 1) as? ReferenceInstruction)?.reference?.toString() ==
            "Lpvy;->a:Lpvy;" &&
        (instructions.getOrNull(index - 1) as? OneRegisterInstruction)?.registerA == call.registerE) {
        "Unexpected Rambler reset header call"
    }
    // e() acquires the voice header before setting text. Reset must only clear
    // the label; its existing b(true)/g(null) calls still release voice UI.
    replaceInstruction(index,
        "invoke-virtual {v${call.registerC}, v${call.registerD}}, Lkab;->h(Ljava/lang/CharSequence;)V")
}
