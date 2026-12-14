package dev.jason.gboardpatches.patches.gboard.features.rambler

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.BytecodePatchContext
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.proxy.mutableTypes.MutableClass
import com.android.tools.smali.dexlib2.AccessFlags
import dev.jason.gboardpatches.patches.gboard.shared.GboardFieldTarget
import dev.jason.gboardpatches.patches.gboard.shared.GboardMethodTarget
import dev.jason.gboardpatches.patches.gboard.shared.addHelperMethodIfMissing
import dev.jason.gboardpatches.patches.gboard.shared.gboardPatchesExtensionCarrierPatch
import dev.jason.gboardpatches.patches.gboard.shared.gboardStructuralFingerprint
import dev.jason.gboardpatches.patches.gboard.shared.generated.GboardVersionBindings
import dev.jason.gboardpatches.patches.gboard.shared.mutableClass
import dev.jason.gboardpatches.patches.gboard.shared.runtimeabi.RuntimeCallEmitter
import dev.jason.gboardpatches.patches.gboard.shared.runtimeabi.RuntimeCallId
import dev.jason.gboardpatches.patches.shared.Constants.COMPATIBILITY_GBOARD

internal const val RAMBLER_AUTO_STOP_CALLBACK = "Lkrw;"
internal const val RAMBLER_AUTO_STOP_MANAGER = "Lkrx;"
internal const val RAMBLER_AUTO_STOP_TIMER = "Lkto;"
private const val DURATION = "Lj\$/time/Duration;"
private const val CONTEXT = "Landroid/content/Context;"
private const val START_HELPER = "morpheRamblerAutoStopStart"
private const val LEVEL_HELPER = "morpheRamblerAutoStopLevel"

// The callback's onStartSuccess and speech level bodies, and the timer's length setter.
internal const val RAMBLER_AUTO_STOP_START_FINGERPRINT =
    "c501750b84c6c5b554b22da8da6a77a53b50a307d4cdbaedcbd8d972202d2ecc"
internal const val RAMBLER_AUTO_STOP_LEVEL_FINGERPRINT =
    "b79ca81c20573bcbf1cd351911513597f132338ef691fdf53b9e65f005368758"
internal const val RAMBLER_AUTO_STOP_SETTER_FINGERPRINT =
    "bff9cd6cb32ed28900026e010cd9c6092c57b1561ce248e19af7eab489f62823"

/**
 * Stops Rambler voice typing after the chosen stretch without speech. The voice callback hands
 * the session start and every speech level to the runtime before Gboard's own code runs; the
 * runtime decides whether the timeout timer gets a new length or a restart.
 */
internal val gboardRamblerAutoStopPatch = bytecodePatch(
    description = "Rambler 停止說話後依設定秒數自動結束。",
) {
    compatibleWith(COMPATIBILITY_GBOARD)
    dependsOn(gboardPatchesExtensionCarrierPatch)
    execute {
        installRamblerAutoStop()
    }
}

internal fun BytecodePatchContext.installRamblerAutoStop() {
    check(GboardVersionBindings.targetVersion == "18.8.3")
    listOf(
        GboardFieldTarget(RAMBLER_AUTO_STOP_MANAGER, "E", "Z"),
        GboardFieldTarget(RAMBLER_AUTO_STOP_MANAGER, "m", "Lkto;"),
        GboardFieldTarget(RAMBLER_AUTO_STOP_MANAGER, "f", CONTEXT),
    ).forEach { target ->
        val field = target.resolve(this)
        check(field.accessFlags and (AccessFlags.PRIVATE.value or AccessFlags.STATIC.value) == 0) {
            "Inaccessible Rambler field: ${target.reference}"
        }
    }
    installRamblerAutoStop(mutableClass(RAMBLER_AUTO_STOP_CALLBACK), mutableClass(RAMBLER_AUTO_STOP_TIMER))
}

internal fun installRamblerAutoStop(callback: MutableClass, timer: MutableClass) {
    check(callback.type == RAMBLER_AUTO_STOP_CALLBACK && timer.type == RAMBLER_AUTO_STOP_TIMER)
    val start = GboardMethodTarget(RAMBLER_AUTO_STOP_CALLBACK, "g", emptyList(), "V").resolve(callback)
    val level = GboardMethodTarget(RAMBLER_AUTO_STOP_CALLBACK, "e", listOf("I"), "V").resolve(callback)
    val setter = GboardMethodTarget(RAMBLER_AUTO_STOP_TIMER, "d", listOf(DURATION), "V").resolve(timer)
    val restart = GboardMethodTarget(RAMBLER_AUTO_STOP_TIMER, "a", emptyList(), "V").resolve(timer)
    val manager = GboardFieldTarget(RAMBLER_AUTO_STOP_CALLBACK, "a", "Lkrx;").resolve(callback)
    val length = GboardFieldTarget(RAMBLER_AUTO_STOP_TIMER, "f", DURATION).resolve(timer)
    check(manager.accessFlags and (AccessFlags.PRIVATE.value or AccessFlags.STATIC.value) == 0) {
        "Inaccessible Rambler manager field"
    }
    check(length.accessFlags and AccessFlags.STATIC.value == 0) { "Unexpected Rambler timer length field" }
    check(callback.fields.count { it.accessFlags and AccessFlags.STATIC.value == 0 } == 1) {
        "Unexpected Rambler callback fields"
    }
    listOf(start, level, setter, restart).forEach { method ->
        check(method.accessFlags and (AccessFlags.PRIVATE.value or AccessFlags.STATIC.value) == 0) {
            "Unexpected Rambler method access: ${method.definingClass}->${method.name}"
        }
    }
    val shapeDrift = listOf(
        "start" to (start.gboardStructuralFingerprint() to RAMBLER_AUTO_STOP_START_FINGERPRINT),
        "speech level" to (level.gboardStructuralFingerprint() to RAMBLER_AUTO_STOP_LEVEL_FINGERPRINT),
        "timer setter" to (setter.gboardStructuralFingerprint() to RAMBLER_AUTO_STOP_SETTER_FINGERPRINT),
    ).filter { (_, pair) -> pair.first != pair.second }
    check(shapeDrift.isEmpty()) {
        "Unexpected Rambler auto stop shape: " +
            shapeDrift.joinToString { (role, pair) -> "$role=${pair.first}" }
    }
    check(callback.methods.none { it.name == START_HELPER || it.name == LEVEL_HELPER } &&
        timer.methods.none { it.name == START_HELPER }) { "Rambler auto stop is already installed" }

    timer.addHelperMethodIfMissing(START_HELPER, listOf(CONTEXT, "Z"), "V",
        AccessFlags.PUBLIC.value or AccessFlags.FINAL.value, 5, ramblerAutoStopTimerStartBody())
    callback.addHelperMethodIfMissing(START_HELPER, emptyList(), "V",
        AccessFlags.PRIVATE.value or AccessFlags.FINAL.value, 4, ramblerAutoStopCallbackStartBody())
    callback.addHelperMethodIfMissing(LEVEL_HELPER, listOf("I"), "V",
        AccessFlags.PRIVATE.value or AccessFlags.FINAL.value, 4, ramblerAutoStopCallbackLevelBody())
    // Index 0 is not a branch target in either body; Gboard's code runs unchanged afterwards.
    start.addInstructions(0, "invoke-direct {p0}, $RAMBLER_AUTO_STOP_CALLBACK->$START_HELPER()V")
    level.addInstructions(0, "invoke-direct {p0, p1}, $RAMBLER_AUTO_STOP_CALLBACK->$LEVEL_HELPER(I)V")
}

/** Timer side of the session start: the length field is private, so the timer reads it. */
internal fun ramblerAutoStopTimerStartBody() = """
    :start
    iget-object v0, p0, $RAMBLER_AUTO_STOP_TIMER->f:$DURATION
    ${RuntimeCallEmitter.invoke(RuntimeCallId.RAMBLER_AUTO_STOP_RUNTIME_ON_SESSION_START, "p1, p2, v0")}
    move-result-object v0
    if-eqz v0, :done
    instance-of v1, v0, $DURATION
    if-eqz v1, :done
    check-cast v0, $DURATION
    invoke-virtual {p0, v0}, $RAMBLER_AUTO_STOP_TIMER->d($DURATION)V
    :done
    return-void
    :end
    .catch Ljava/lang/Throwable; {:start .. :end} :failed
    :failed
    move-exception v0
    return-void
""".trimIndent()

internal fun ramblerAutoStopCallbackStartBody() = """
    :start
    iget-object v0, p0, $RAMBLER_AUTO_STOP_CALLBACK->a:$RAMBLER_AUTO_STOP_MANAGER
    if-eqz v0, :done
    iget-object v1, v0, $RAMBLER_AUTO_STOP_MANAGER->m:$RAMBLER_AUTO_STOP_TIMER
    if-eqz v1, :done
    iget-object v2, v0, $RAMBLER_AUTO_STOP_MANAGER->f:$CONTEXT
    iget-boolean v0, v0, $RAMBLER_AUTO_STOP_MANAGER->E:Z
    invoke-virtual {v1, v2, v0}, $RAMBLER_AUTO_STOP_TIMER->$START_HELPER(${CONTEXT}Z)V
    :done
    return-void
    :end
    .catch Ljava/lang/Throwable; {:start .. :end} :failed
    :failed
    move-exception v0
    return-void
""".trimIndent()

internal fun ramblerAutoStopCallbackLevelBody() = """
    :start
    iget-object v0, p0, $RAMBLER_AUTO_STOP_CALLBACK->a:$RAMBLER_AUTO_STOP_MANAGER
    if-eqz v0, :done
    iget-boolean v1, v0, $RAMBLER_AUTO_STOP_MANAGER->E:Z
    ${RuntimeCallEmitter.invoke(RuntimeCallId.RAMBLER_AUTO_STOP_RUNTIME_ON_SPEECH_LEVEL, "v1, p1")}
    move-result v1
    if-eqz v1, :done
    iget-object v0, v0, $RAMBLER_AUTO_STOP_MANAGER->m:$RAMBLER_AUTO_STOP_TIMER
    if-eqz v0, :done
    invoke-virtual {v0}, $RAMBLER_AUTO_STOP_TIMER->a()V
    :done
    return-void
    :end
    .catch Ljava/lang/Throwable; {:start .. :end} :failed
    :failed
    move-exception v0
    return-void
""".trimIndent()
