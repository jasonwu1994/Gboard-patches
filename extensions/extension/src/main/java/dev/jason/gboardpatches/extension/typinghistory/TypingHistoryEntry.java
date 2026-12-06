package dev.jason.gboardpatches.extension.typinghistory;

/**
 * One saved typed field. See DESIGN.md section 4 for the full model.
 *
 * <p>text is stored ENCRYPTED in the DB (see TypingHistoryStore). This object
 * only ever holds the decrypted value in memory, while the PIN-unlocked
 * Activity is open. Passwords are shown masked (•••) unless the user taps
 * the eye icon and re-enters the PIN.
 */
public final class TypingHistoryEntry {

    public enum SourceType { APP, WEB, WEBVIEW, CUSTOM_TAB, UNKNOWN }

    public enum FieldType {
        USERNAME, PASSWORD, EMAIL, SEARCH, TEXT, NUMBER, URL, OTHER
    }

    public final long id;
    public final long timestampMillis;
    public final String packageName;
    public final String appLabel;
    /** Cache key for the app icon, not the Drawable itself. May be null. */
    public final String appIconCacheKey;
    public final SourceType sourceType;
    /** Host only, e.g. "facebook.com". Never a full URL, never a query string. */
    public final String domain;
    public final String fieldHint;
    public final FieldType fieldType;
    public final int rawInputType;
    public final String text;
    public final boolean isPassword;

    public TypingHistoryEntry(long id, long timestampMillis, String packageName,
            String appLabel, String appIconCacheKey, SourceType sourceType,
            String domain, String fieldHint, FieldType fieldType, int rawInputType,
            String text, boolean isPassword) {
        this.id = id;
        this.timestampMillis = timestampMillis;
        this.packageName = packageName;
        this.appLabel = appLabel;
        this.appIconCacheKey = appIconCacheKey;
        this.sourceType = sourceType;
        this.domain = domain;
        this.fieldHint = fieldHint;
        this.fieldType = fieldType;
        this.rawInputType = rawInputType;
        this.text = text;
        this.isPassword = isPassword;
    }

    /** Display name: site domain for web, app label otherwise. */
    public String displayName() {
        if (sourceType == SourceType.WEB && domain != null && !domain.isEmpty()) {
            return domain;
        }
        return appLabel != null && !appLabel.isEmpty() ? appLabel : packageName;
    }

    /** What the list shows by default — passwords are always masked. */
    public String displayText() {
        if (isPassword) return "•••";
        return text == null ? "" : text;
    }
}
