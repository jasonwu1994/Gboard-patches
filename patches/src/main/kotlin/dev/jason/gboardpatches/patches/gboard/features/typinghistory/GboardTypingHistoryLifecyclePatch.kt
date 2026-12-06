package dev.jason.gboardpatches.patches.gboard.features.typinghistory

import app.morphe.patcher.patch.bytecodePatch
import dev.jason.gboardpatches.patches.gboard.shared.applyEntryLifecycleDelegate
import dev.jason.gboardpatches.patches.gboard.shared.applyVoidExitLifecycleDelegate
import dev.jason.gboardpatches.patches.gboard.shared.findMutableMethodOrThrow
import dev.jason.gboardpatches.patches.gboard.shared.gboardPatchesExtensionCarrierPatch
import dev.jason.gboardpatches.patches.gboard.shared.runtimeabi.RuntimeCallId
import dev.jason.gboardpatches.patches.shared.Constants.COMPATIBILITY_GBOARD

/**
 * Thin IME lifecycle delegate for Typing History — follows
 * GboardManualIncognitoLifecyclePatch exactly.
 *
 * The delegate ONLY calls static methods on
 * `dev.jason.gboardpatches.extension.typinghistory.TypingHistoryCapture`
 * (see `RuntimeCallId.TYPING_HISTORY_RUNTIME_*`): `onInputStarted` when a
 * field gains focus, `onInputFinished` when the field is left or the
 * keyboard hides. No save logic, no database call, no encryption lives in
 * this bytecode patch — all of that is in the extension code.
 *
 * Save triggers, in order: `onFinishInput` (TO-VERIFY target — hooked only
 * when the method exists in the target dex) and `onWindowHidden` (the
 * guaranteed fallback, same target ManualIncognito uses). Calling
 * `onInputFinished` twice is safe: the capture clears its in-memory field
 * state after the first save, so the second call saves nothing.
 */
internal val gboardTypingHistoryLifecyclePatch = bytecodePatch(
    description = "在 input session lifecycle 加入 Typing History 的薄 delegate（只呼叫 capture，不存資料）。",
) {
    compatibleWith(COMPATIBILITY_GBOARD)
    dependsOn(gboardPatchesExtensionCarrierPatch)

    execute {
        findMutableMethodOrThrow(GboardTypingHistoryTargets.onStartInput)
            .applyEntryLifecycleDelegate(
                RuntimeCallId.TYPING_HISTORY_RUNTIME_ON_INPUT_STARTED,
                "p0 .. p1",
            )
        // TO-VERIFY target: hook only when the target dex actually has it.
        // onWindowHidden below is the guaranteed save trigger.
        GboardTypingHistoryTargets.onFinishInput.resolveOrNull(this)
            ?.applyVoidExitLifecycleDelegate(
                RuntimeCallId.TYPING_HISTORY_RUNTIME_ON_INPUT_FINISHED,
                "p0",
            )
        findMutableMethodOrThrow(GboardTypingHistoryTargets.onWindowHidden)
            .applyVoidExitLifecycleDelegate(
                RuntimeCallId.TYPING_HISTORY_RUNTIME_ON_INPUT_FINISHED,
                "p0",
            )
    }
}
