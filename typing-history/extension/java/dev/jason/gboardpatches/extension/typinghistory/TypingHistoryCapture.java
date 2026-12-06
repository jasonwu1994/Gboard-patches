package dev.jason.gboardpatches.extension.typinghistory;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.text.InputType;
import android.view.inputmethod.EditorInfo;

/**
 * IME-side collector. This is the thin, boring half of the feature — it only
 * decides WHAT to remember and WHEN. All UI / PIN / storage lives elsewhere.
 *
 * <p>Wiring: a bytecode delegate (see patches/.../typinghistory/REGISTRY_NOTE.md,
 * modelled on ManualIncognitoLifecyclePatch) calls these three methods from
 * Gboard's input lifecycle:
 * <ul>
 *   <li>onStartInput → {@link #onInputStarted}</li>
 *   <li>commitText / text change → {@link #onTextCommitted}</li>
 *   <li>onFinishInput / Enter / keyboard hidden → {@link #onInputFinished}</li>
 * </ul>
 * TODO: the exact Gboard-internal method names must be confirmed from the
 * target Gboard version (see GboardManualIncognitoTargets for the pattern).
 * Do NOT invent a Gboard class name here.
 */
public final class TypingHistoryCapture {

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
        // TODO: verify how to read getTextBeforeCursor from Gboard's InputConnection
        // in the target version; if unavailable, treat the first commit as baseline.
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
