package dev.jason.gboardpatches.patches.gboard.features.advancedvoice

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import dev.jason.gboardpatches.patches.gboard.shared.GboardMethodTarget
import dev.jason.gboardpatches.patches.gboard.shared.GboardFieldTarget
import dev.jason.gboardpatches.patches.gboard.shared.addHelperMethodIfMissing
import dev.jason.gboardpatches.patches.gboard.shared.addInstructionsBeforeReturnOnAllPaths
import dev.jason.gboardpatches.patches.gboard.shared.gboardPatchesExtensionCarrierPatch
import dev.jason.gboardpatches.patches.gboard.shared.mutableClass
import dev.jason.gboardpatches.patches.gboard.shared.isOpcode
import dev.jason.gboardpatches.patches.gboard.shared.runtimeabi.RuntimeCallEmitter
import dev.jason.gboardpatches.patches.gboard.shared.runtimeabi.RuntimeCallId
import dev.jason.gboardpatches.patches.shared.Constants.COMPATIBILITY_GBOARD

internal val gboardAdvancedVoiceZhTwPatch = bytecodePatch(
    description = "精確的繁中標點、MDD與真實native payload檢查。",
) {
    compatibleWith(COMPATIBILITY_GBOARD)
    dependsOn(gboardPatchesExtensionCarrierPatch)
    execute {
        val readiness = GboardMethodTarget("Lsye;", "a", emptyList(), "Z").resolve(this)
        val eligibility = GboardMethodTarget("Lsyv;", "<init>", listOf(
            "Landroid/content/Context;", "Llhc;", "Lvet;", "Labso;", "Lucg;", "Lucg;", "Ltip;",
            "Lucg;", "Labso;", "Labso;", "Llhc;", "Labso;", "Labso;", "Lvki;", "Ltfc;", "Ltjc;",
            "Labso;", "Labso;", "Lszj;", "Lsyi;", "Labso;", "Ladci;", "Ljava/util/Set;"), "V").resolve(this)
        val mdd = GboardMethodTarget("Lspq;", "<init>",
            listOf("Landroid/content/Context;", "Lspr;", "Lspl;", "Ladci;"), "V").resolve(this)
        val formatter = GboardMethodTarget("Lssm;", "<init>", listOf("Ljava/util/Locale;", "Letd;",
            "Ltev;", "I", "Z", "Lssp;", "Ltkn;", "Lvki;", "Ljava/util/concurrent/Executor;"), "V").resolve(this)
        listOf(GboardFieldTarget("Lsye;", "b", "Lwsj;"), GboardFieldTarget("Lspq;", "d", "Ladci;"),
            GboardFieldTarget("Letd;", "c", "Lesx;"), GboardFieldTarget("Lesx;", "a", "Lesx;"),
            GboardFieldTarget("Lesx;", "H", "Z")).forEach { it.resolve(this) }
        listOf(GboardMethodTarget("Lwsj;", "get", emptyList(), "Ljava/lang/Object;"),
            GboardMethodTarget("Lspp;", "<init>", listOf("Lspq;", "Ljava/util/Locale;", "Lacvx;"), "V"),
            GboardMethodTarget("Lacyz;", "t", listOf("Ladci;", "I", "Lacxw;", "I"), "Lycb;")
        ).forEach { it.resolve(this) }
        check("Lacxw;" in mutableClass("Lspp;").interfaces)
        mutableClass("Lsye;").addHelperMethodIfMissing("morpheNativeSplitReady", listOf("Z"), "Z", 0x1a, 3,
            advancedVoiceNativeBody())
        mutableClass("Lspq;").addHelperMethodIfMissing("morpheRequestZhTwMdd", emptyList(), "V", 0x12, 6,
            advancedVoiceMddBody())
        mutableClass("Lssm;").addHelperMethodIfMissing("morpheZhTwFormatter", listOf("Ljava/util/Locale;", "Letd;", "Z"),
            "Z", 0x1a, 5, advancedVoiceFormatterBody())
        val normalReadinessReturns = readiness.implementation!!.instructions.indices.filter {
            readiness.implementation!!.instructions[it].isOpcode("RETURN")
        }
        check(normalReadinessReturns.size == 1)
        normalReadinessReturns.asReversed().forEach { i ->
            val r = (readiness.implementation!!.instructions[i] as OneRegisterInstruction).registerA
            // The true branch jumps to the merged return; route it through the helper too.
            readiness.addInstructionsBeforeReturnOnAllPaths(i, """
                invoke-static {v$r}, Lsye;->morpheNativeSplitReady(Z)Z
                move-result v$r
            """.trimIndent())
        }
        eligibility.addInstructions(0, """
            ${RuntimeCallEmitter.invoke(RuntimeCallId.ADVANCED_VOICE_RUNTIME_SEED_APPLICATION_CONTEXT, "p1 .. p1")}
            ${RuntimeCallEmitter.invoke(RuntimeCallId.ADVANCED_VOICE_RUNTIME_INCLUDE_EXACT_ZH_TW_SUPPORTED_LOCALE, "p23 .. p23")}
            move-result-object p23
            check-cast p23, Ljava/util/Set;
        """)
        val mddReturns = mdd.implementation!!.instructions.indices.filter {
            mdd.implementation!!.instructions[it].isOpcode("RETURN_VOID")
        }
        mddReturns.asReversed().forEach { mdd.addInstructions(it, "invoke-direct {p0}, Lspq;->morpheRequestZhTwMdd()V") }
        mdd.addInstructions(0, RuntimeCallEmitter.invoke(RuntimeCallId.ADVANCED_VOICE_RUNTIME_SEED_APPLICATION_CONTEXT, "p1 .. p1"))
        formatter.addInstructions(0, """
            invoke-static {p1, p2, p5}, Lssm;->morpheZhTwFormatter(Ljava/util/Locale;Letd;Z)Z
            move-result p5
        """)
    }
}

internal fun advancedVoiceNativeBody() = """
    :start
    ${RuntimeCallEmitter.invoke(RuntimeCallId.ADVANCED_VOICE_RUNTIME_SHOULD_CHECK_NATIVE, "p0")}
    move-result v0
    if-eqz v0, :done
    sget-object v0, Lsye;->b:Lwsj;
    invoke-interface {v0}, Lwsj;->get()Ljava/lang/Object;
    move-result-object v0
    check-cast v0, Ljava/lang/Boolean;
    invoke-virtual {v0}, Ljava/lang/Boolean;->booleanValue()Z
    move-result v0
    if-eqz v0, :done
    const/4 p0, 0x1
    :done
    return p0
    :end
    .catch Ljava/lang/Throwable; {:start .. :end} :failed
    :failed
    move-exception v0
    return p0
""".trimIndent()

internal fun advancedVoiceMddBody() = """
    ${RuntimeCallEmitter.invoke(RuntimeCallId.ADVANCED_VOICE_RUNTIME_CLAIM_MDD, "")}
    move-result v0
    if-eqz v0, :done
    :start
    iget-object v0, p0, Lspq;->d:Ladci;
    if-eqz v0, :reset
    const-string v1, "zh-TW"
    invoke-static {v1}, Ljava/util/Locale;->forLanguageTag(Ljava/lang/String;)Ljava/util/Locale;
    move-result-object v1
    new-instance v2, Lspp;
    const/4 v3, 0x0
    invoke-direct {v2, p0, v1, v3}, Lspp;-><init>(Lspq;Ljava/util/Locale;Lacvx;)V
    const/4 v4, 0x3
    invoke-static {v0, v3, v2, v4}, Lacyz;->t(Ladci;ILacxw;I)Lycb;
    move-result-object v0
    if-eqz v0, :reset
    :done
    return-void
    :end
    .catch Ljava/lang/Throwable; {:start .. :end} :failed
    :failed
    move-exception v0
    :reset
    ${RuntimeCallEmitter.invoke(RuntimeCallId.ADVANCED_VOICE_RUNTIME_RESET_MDD, "")}
    return-void
""".trimIndent()

internal fun advancedVoiceFormatterBody() = """
    if-eqz p1, :stock
    iget-object v0, p1, Letd;->c:Lesx;
    if-nez v0, :config
    sget-object v0, Lesx;->a:Lesx;
    :config
    if-eqz v0, :stock
    iget-boolean v0, v0, Lesx;->H:Z
    ${RuntimeCallEmitter.invoke(RuntimeCallId.ADVANCED_VOICE_RUNTIME_FORMATTER_GATE, "p0, v0, p2")}
    move-result p2
    :stock
    return p2
""".trimIndent()
