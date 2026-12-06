package dev.jason.gboardpatches.patches.gboard.features.typinghistory

import dev.jason.gboardpatches.patches.gboard.shared.GboardMethodTarget

/**
 * Gboard input-lifecycle targets for Typing History.
 *
 * `onStartInput` and `onWindowHidden` are the SAME targets
 * [GboardManualIncognitoTargets] already relies on for the same target Gboard
 * version (the `Lphr;` LatinIME class): they are the verified 18.x input
 * session entry / keyboard-hide hooks, so they are used here with
 * [findMutableMethodOrThrow] exactly like ManualIncognito does.
 *
 * `onFinishInput` is TO-VERIFY: it is the standard
 * `InputMethodService.onFinishInput()` override on that same class, listed
 * here as a fingerprint candidate only. The lifecycle patch hooks it with
 * `resolveOrNull`, so a missing method degrades gracefully to the
 * `onWindowHidden` save trigger instead of failing the whole patch — the
 * method must still be confirmed from the target Gboard dex before release.
 *
 * There is deliberately NO `commitText` target: no verified Gboard-internal
 * commit method exists anywhere in this repo, and none is invented here.
 * The typed text is instead read from the IME's own `InputConnection`
 * (`getTextBeforeCursor` / `getTextAfterCursor`) at finish / hide time, in
 * `TypingHistoryCapture.onInputFinished`. `onTextCommitted` stays available
 * as a static runtime entry point for a future verified commit hook.
 */
internal object GboardTypingHistoryTargets {
    val onStartInput = method(
        owner = "Lphr;",
        name = "onStartInput",
        parameters = listOf("Landroid/view/inputmethod/EditorInfo;", "Z"),
        returns = "V",
    )
    val onWindowHidden = method("Lphr;", "onWindowHidden", emptyList(), "V")

    /** TO-VERIFY — see the class doc. Hooked only when the method exists. */
    val onFinishInput = method("Lphr;", "onFinishInput", emptyList(), "V")

    private fun method(
        owner: String,
        name: String,
        parameters: List<String>,
        returns: String,
    ) = GboardMethodTarget(owner, name, parameters, returns)
}
