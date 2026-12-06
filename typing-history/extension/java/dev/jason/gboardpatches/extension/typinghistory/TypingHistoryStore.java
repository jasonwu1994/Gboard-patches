package dev.jason.gboardpatches.extension.typinghistory;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

/**
 * Local-only storage for TypingHistoryEntry rows.
 *
 * <p>DESIGN NOTE — encryption: the skeleton stores the {@code text} column
 * through {@link #encrypt(String)} / {@link #decrypt(String)} so that no
 * plaintext password ever sits in the DB file. The real implementation must
 * use AES-GCM with a key from the Android Keystore (see DESIGN.md section 5).
 * The two methods below are PLACEHOLDERS that throw — do NOT ship them as-is,
 * and do NOT "fix" them by storing plaintext.
 *
 * <p>TODO: in the fork, either wire Room (if the extension module already
 * depends on it — check the extension build file first) or keep this
 * SQLiteOpenHelper. Do not add a new dependency without checking.
 */
public final class TypingHistoryStore extends SQLiteOpenHelper {
    private static final String DB_NAME = "typing_history.db";
    private static final int DB_VERSION = 1;
    private static final String TABLE = "entries";

    private static TypingHistoryStore instance;

    public static synchronized TypingHistoryStore get(Context context) {
        if (instance == null) {
            instance = new TypingHistoryStore(context.getApplicationContext());
        }
        return instance;
    }

    private TypingHistoryStore(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "timestamp_millis INTEGER NOT NULL, "
                + "package_name TEXT, "
                + "app_label TEXT, "
                + "app_icon_cache_key TEXT, "
                + "source_type TEXT, "
                + "domain TEXT, "
                + "field_hint TEXT, "
                + "field_type TEXT, "
                + "raw_input_type INTEGER, "
                + "text_encrypted TEXT, "
                + "is_password INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE INDEX idx_entries_time ON " + TABLE + "(timestamp_millis DESC)");
        db.execSQL("CREATE INDEX idx_entries_package ON " + TABLE + "(package_name)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // v1 is the first version; future migrations go here, never DROP TABLE.
    }

    /** Insert one entry. Returns the row id, or -1 if the entry was skipped. */
    public long insert(TypingHistoryEntry entry) {
        if (entry == null || entry.text == null || entry.text.trim().isEmpty()) return -1;
        ContentValues values = new ContentValues();
        values.put("timestamp_millis", entry.timestampMillis);
        values.put("package_name", entry.packageName);
        values.put("app_label", entry.appLabel);
        values.put("app_icon_cache_key", entry.appIconCacheKey);
        values.put("source_type", entry.sourceType.name());
        values.put("domain", entry.domain);
        values.put("field_hint", entry.fieldHint);
        values.put("field_type", entry.fieldType.name());
        values.put("raw_input_type", entry.rawInputType);
        values.put("text_encrypted", encrypt(entry.text));
        values.put("is_password", entry.isPassword ? 1 : 0);
        return getWritableDatabase().insert(TABLE, null, values);
    }

    /** Newest first. Caller must already hold the PIN unlock. */
    public List<TypingHistoryEntry> listAll(int limit) {
        List<TypingHistoryEntry> out = new ArrayList<>();
        Cursor c = getReadableDatabase().query(TABLE, null, null, null, null, null,
                "timestamp_millis DESC", String.valueOf(limit));
        try {
            while (c.moveToNext()) out.add(fromCursor(c));
        } finally {
            c.close();
        }
        return out;
    }

    public List<TypingHistoryEntry> search(String query, int limit) {
        List<TypingHistoryEntry> out = new ArrayList<>();
        String like = "%" + query + "%";
        // NOTE: text is encrypted, so search only covers label/domain/hint.
        // Searching inside encrypted text would need a separate encrypted index — TODO.
        Cursor c = getReadableDatabase().query(TABLE, null,
                "app_label LIKE ? OR domain LIKE ? OR field_hint LIKE ?",
                new String[]{like, like, like}, null, null,
                "timestamp_millis DESC", String.valueOf(limit));
        try {
            while (c.moveToNext()) out.add(fromCursor(c));
        } finally {
            c.close();
        }
        return out;
    }

    public void delete(long id) {
        getWritableDatabase().delete(TABLE, "id=?", new String[]{String.valueOf(id)});
    }

    public void deleteAll() {
        getWritableDatabase().delete(TABLE, null, null);
    }

    /** Delete rows older than the given age. Called from the settings screen / a worker. */
    public void deleteOlderThan(long cutoffMillis) {
        getWritableDatabase().delete(TABLE, "timestamp_millis<?",
                new String[]{String.valueOf(cutoffMillis)});
    }

    private TypingHistoryEntry fromCursor(Cursor c) {
        return new TypingHistoryEntry(
                c.getLong(c.getColumnIndexOrThrow("id")),
                c.getLong(c.getColumnIndexOrThrow("timestamp_millis")),
                c.getString(c.getColumnIndexOrThrow("package_name")),
                c.getString(c.getColumnIndexOrThrow("app_label")),
                c.getString(c.getColumnIndexOrThrow("app_icon_cache_key")),
                TypingHistoryEntry.SourceType.valueOf(
                        c.getString(c.getColumnIndexOrThrow("source_type"))),
                c.getString(c.getColumnIndexOrThrow("domain")),
                c.getString(c.getColumnIndexOrThrow("field_hint")),
                TypingHistoryEntry.FieldType.valueOf(
                        c.getString(c.getColumnIndexOrThrow("field_type"))),
                c.getInt(c.getColumnIndexOrThrow("raw_input_type")),
                decrypt(c.getString(c.getColumnIndexOrThrow("text_encrypted"))),
                c.getInt(c.getColumnIndexOrThrow("is_password")) == 1);
    }

    // ---- Encryption placeholders: implement with Android Keystore + AES-GCM. ----
    // TODO: generate/load an AES key from AndroidKeyStore ("typing_history_key"),
    // encrypt with AES/GCM/NoPadding, prepend the 12-byte IV to the ciphertext,
    // Base64 the result. Never store plaintext. Never log the text.

    private static String encrypt(String plaintext) {
        throw new UnsupportedOperationException(
                "TODO: implement AES-GCM encryption with an Android Keystore key");
    }

    private static String decrypt(String ciphertext) {
        throw new UnsupportedOperationException(
                "TODO: implement AES-GCM decryption with an Android Keystore key");
    }
}
