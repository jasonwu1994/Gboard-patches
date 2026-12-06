package dev.jason.gboardpatches.extension.typinghistory;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.inputmethodservice.InputMethodService;
import android.text.InputType;
import android.util.Log;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;

/**
 * IME-side collector. This is the thin, boring half of the feature — it only
 * decides WHAT to remember and WHEN. All UI / PIN / storage lives elsewhere.
 *
 * <p>Wiring: the bytecode delegate
 * ({@code GboardTypingHistoryLifecyclePatch}, modelled on
 * ManualIncognitoLifecyclePatch) calls the three <b>static</b> methods below
 * from Gboard's input lifecycle — Morphe delegates can only invoke static
 * runtime methods (see {@code RuntimeCallId.TYPING_HISTORY_RUNTIME_*}):
 * <ul>
 *   <li>onStartInput → {@link #onInputStarted(Object, EditorInfo)}</li>
 *   <li>onFinishInput / keyboard hidden → {@link #onInputFinished(Object)}</li>
 *   <li>commitText / text change → {@link #onTextCommitted(String)} — static
 *       entry point reserved for a future verified commit hook; not wired yet
 *       because no verified Gboard-internal commit method exists in this repo.
 *       Until then the field text is read from the IME's own
 *       {@link InputConnection} at finish / hide time (see
 *       {@link #pullCurrentTextFromInputConnection}).</li>
 * </ul>
 *
 * <p>Incognito detection is best-effort: Android exposes no reliable
 * incognito flag to an IME. The static entry point treats
 * {@link EditorInfo#IME_FLAG_NO_PERSONALIZED_LEARNING} as incognito (Chrome
 * and other browsers set it for private fields) — see DESIGN.md section 3
 * note. Gboard's own manual-incognito state is internal to Gboard and must
 * be verified on device; do NOT claim a stronger guarantee than this.
 */
public final class TypingHistoryCapture {
    private static final String TAG = "GboardTypingHistory";

    /** Single shared collector — the IME lifecycle is single-threaded. */
    private static final TypingHistoryCapture INSTANCE = new TypingHistoryCapture();

    // ---- Static Morphe runtime entry points (see RuntimeCallId). ----
    // Signatures must match RuntimeAbi.kt exactly, or
    // DexRuntimeArtifactInventoryTest fails the build.

    /** Called from the onStartInput delegate (service + EditorInfo). */
    public static void onInputStarted(Object inputMethodService, EditorInfo editorInfo) {
        try {
            INSTANCE.onInputStarted(
                    contextOf(inputMethodService), editorInfo, isIncognito(editorInfo));
        } catch (Throwable failure) {
            Log.w(TAG, "Typing History onInputStarted failed", failure);
        }
    }

    /** Called from the onFinishInput / onWindowHidden delegates. Saves once. */
    public static void onInputFinished(Object inputMethodService) {
        try {
            INSTANCE.pullCurrentTextFromInputConnection(inputMethodService);
            INSTANCE.onInputFinished(contextOf(inputMethodService));
        } catch (Throwable failure) {
            Log.w(TAG, "Typing History onInputFinished failed", failure);
        }
    }

    /** Reserved for a future verified commit-text hook (not wired yet). */
    public static void onTextCommitted(String fullText) {
        try {
            INSTANCE.onTextCommitted(fullText);
        } catch (Throwable failure) {
            Log.w(TAG, "Typing History onTextCommitted failed", failure);
        }
    }

    private static Context contextOf(Object inputMethodService) {
        return inputMethodService instanceof Context context ? context : null;
    }

    /**
     * Best-effort incognito check — see the class doc. No reliable Android
     * API exists for this; the flag is what browsers set for private fields.
     * TODO (device): verify against Chrome incognito + Gboard incognito.
     */
    private static boolean isIncognito(EditorInfo editorInfo) {
        if (editorInfo == null) return false;
        return (editorInfo.imeOptions & EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) != 0;
    }

    /**
     * Reads the field's current text from the IME's own InputConnection.
     * Only fills in the text when no commit was tracked (e.g. the field was
     * pre-filled, or the commit hook is not wired yet). Never overwrites
     * tracked text — the tracked text is the typed text.
     */
    private void pullCurrentTextFromInputConnection(Object inputMethodService) {
        if (currentText != null && !currentText.isEmpty()) return;
        if (!(inputMethodService instanceof InputMethodService service)) return;
        try {
            InputConnection connection = service.getCurrentInputConnection();
            if (connection == null) return;
            CharSequence before = connection.getTextBeforeCursor(10_000, 0);
            CharSequence after = connection.getTextAfterCursor(10_000, 0);
            String pulled = (before == null ? "" : before.toString())
                    + (after == null ? "" : after.toString());
            if (!pulled.isEmpty()) currentText = pulled;
        } catch (Throwable failure) {
            Log.w(TAG, "Could not read field text from InputConnection", failure);
        }
    }

    /** Field text seen so far in the current field. Kept in memory only. */
    private String currentText = "";
    private String currentPackage;
    private String currentAppLabel;
    private String currentFieldHint;
    private TypingHistoryEntry.FieldType currentFieldType = TypingHistoryEntry.FieldType.OTHER;
    private int currentRawInputType;
    private boolean currentIsPassword;
    private boolean currentIsIncognito;
    private long fieldStartedAtMillis;
    /** Last saved text, to suppress an immediate duplicate save. */
    private String lastSavedText;

    /** Called when a new input field gains focus. */
    public void onInputStarted(Context context, EditorInfo editorInfo, boolean incognito) {
        resetCurrentField();
        if (context == null || editorInfo == null) return;
        currentIsIncognito = incognito;
        currentPackage = editorInfo.packageName;
        currentRawInputType = editorInfo.inputType;
        currentFieldHint = editorInfo.hintText == null ? null : editorInfo.hintText.toString();
        currentFieldType = classify(editorInfo);
        currentIsPassword = isPasswordVariation(editorInfo.inputType);
        currentAppLabel = resolveAppLabel(context, currentPackage);
        fieldStartedAtMillis = System.currentTimeMillis();
        // Baseline: text already in the field (e.g. autofilled) is NOT our typing.
        // The static onInputFinished() pulls the field text from the IME's own
        // InputConnection when no commit was tracked, so pre-filled text is
        // only saved if the user actually typed in the field (tracked text
        // non-empty) — see pullCurrentTextFromInputConnection().
    }

    /** Called on every commit / text change. Keeps the latest full text in memory only. */
    public void onTextCommitted(String fullText) {
        if (fullText != null) currentText = fullText;
    }

    /**
     * Called when the user leaves the field, presses Enter / Next / Done, or
     * the keyboard hides. Saves ONCE, then clears the in-memory field state.
     */
    public void onInputFinished(Context context) {
        try {
            maybeSave(context);
        } finally {
            resetCurrentField();
        }
    }

    private void maybeSave(Context context) {
        if (context == null) return;
        if (currentIsIncognito) return; // Incognito is NEVER saved. No toggle changes this.
        if (!TypingHistoryPreferences.isMasterEnabled(context)) return;
        if (currentPackage == null) return;
        if (!TypingHistoryPreferences.isPackageEnabled(context, currentPackage)) return;
        if (currentIsPassword && !TypingHistoryPreferences.isSavePasswordsEnabled(context)) return;
        String text = currentText == null ? "" : currentText.trim();
        if (text.isEmpty()) return;
        if (text.equals(lastSavedText)
                && System.currentTimeMillis() - fieldStartedAtMillis < 10_000L) return;

        TypingHistoryEntry.SourceType source = TypingHistoryBrowserResolver.getInstance()
                .resolveSourceType(context, currentPackage);
        String domain = source == TypingHistoryEntry.SourceType.WEB
                ? TypingHistoryBrowserResolver.getInstance().currentDomain()
                : null;

        TypingHistoryEntry entry = new TypingHistoryEntry(
                0, System.currentTimeMillis(), currentPackage, currentAppLabel,
                null, source, domain, currentFieldHint, currentFieldType,
                currentRawInputType, text, currentIsPassword);
        long rowId = TypingHistoryStore.get(context).insert(entry);
        if (rowId != -1) lastSavedText = text;
    }

    private void resetCurrentField() {
        currentText = "";
        currentPackage = null;
        currentAppLabel = null;
        currentFieldHint = null;
        currentFieldType = TypingHistoryEntry.FieldType.OTHER;
        currentRawInputType = 0;
        currentIsPassword = false;
        currentIsIncognito = false;
        fieldStartedAtMillis = 0L;
    }

    private static boolean isPasswordVariation(int inputType) {
        int variation = inputType & InputType.TYPE_MASK_VARIATION;
        return variation == InputType.TYPE_TEXT_VARIATION_PASSWORD
                || variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
                || variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD;
    }

    private static TypingHistoryEntry.FieldType classify(EditorInfo info) {
        int variation = info.inputType & InputType.TYPE_MASK_VARIATION;
        int cls = info.inputType & InputType.TYPE_MASK_CLASS;
        if (isPasswordVariation(info.inputType)) return TypingHistoryEntry.FieldType.PASSWORD;
        if (variation == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
                || variation == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS) {
            return TypingHistoryEntry.FieldType.EMAIL;
        }
        if (variation == InputType.TYPE_TEXT_VARIATION_URI
                || variation == InputType.TYPE_TEXT_VARIATION_WEB_EDIT_TEXT) {
            return TypingHistoryEntry.FieldType.URL;
        }
        if (cls == InputType.TYPE_CLASS_NUMBER) return TypingHistoryEntry.FieldType.NUMBER;
        String hint = info.hintText == null ? "" : info.hintText.toString().toLowerCase();
        if (hint.contains("user")) return TypingHistoryEntry.FieldType.USERNAME;
        if (hint.contains("search")) return TypingHistoryEntry.FieldType.SEARCH;
        if (hint.contains("email")) return TypingHistoryEntry.FieldType.EMAIL;
        if (hint.contains("pass")) return TypingHistoryEntry.FieldType.PASSWORD;
        return TypingHistoryEntry.FieldType.TEXT;
    }

    private static String resolveAppLabel(Context context, String packageName) {
        if (packageName == null) return null;
        try {
            PackageManager pm = context.getPackageManager();
            ApplicationInfo info = pm.getApplicationInfo(packageName, 0);
            CharSequence label = pm.getApplicationLabel(info);
            return label == null ? packageName : label.toString();
        } catch (PackageManager.NameNotFoundException e) {
            return packageName;
        }
    }
}
