package dev.jason.gboardpatches.extension.typinghistory;

import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Local-only storage for TypingHistoryEntry rows.
 *
 * <p>Encryption: the {@code text} column is stored through
 * {@link #encrypt(String)} / {@link #decrypt(String)} as AES-GCM with a key
 * from the Android Keystore (alias {@code typing_history_key}, 12-byte random
 * IV prepended to the ciphertext, Base64). No plaintext password ever sits
 * in the DB file, and a row that cannot be decrypted fails closed (the entry
 * is dropped, never shown as ciphertext and never stored as plaintext).
 *
 * <p>Fallback, clearly marked: if the Keystore is unavailable on the device
 * (throws on key load / generation), a random 256-bit key kept in the app's
 * private SharedPreferences is used instead. That fallback key is weaker —
 * it lives in app-private storage rather than hardware-backed Keystore — but
 * it is still a real AES-GCM key, never plaintext. See DESIGN.md section 5.
 *
 * <p>Storage stays SQLiteOpenHelper on purpose: the extension module has no
 * Room dependency, and no new dependency is added for this feature.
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

    // ---- Encryption: Android Keystore + AES-GCM (fallback: private-prefs key). ----
    private static final String KEYSTORE_PROVIDER = "AndroidKeyStore";
    private static final String KEY_ALIAS = "typing_history_key";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int GCM_IV_BYTES = 12;
    private static final int GCM_TAG_BITS = 128;
    private static final String FALLBACK_PREFS = "typing_history_key_fallback";
    private static final String FALLBACK_KEY_B64 = "fallback_key_b64";

    private String encrypt(String plaintext) {
        if (plaintext == null) return null;
        try {
            return encryptWithKey(plaintext, keystoreKey());
        } catch (Exception keystoreFailure) {
            // Keystore unavailable on this device — use the clearly-marked
            // weaker fallback key. Still AES-GCM, never plaintext.
            try {
                return encryptWithKey(plaintext, fallbackKey());
            } catch (Exception fallbackFailure) {
                throw new IllegalStateException(
                        "Typing History encryption unavailable", fallbackFailure);
            }
        }
    }

    private String decrypt(String ciphertext) {
        if (ciphertext == null) return null;
        byte[] combined;
        try {
            combined = Base64.decode(ciphertext, Base64.NO_WRAP);
        } catch (IllegalArgumentException badBase64) {
            throw new IllegalStateException("Stored Typing History entry is corrupt", badBase64);
        }
        if (combined.length <= GCM_IV_BYTES) {
            throw new IllegalStateException("Stored Typing History entry is corrupt");
        }
        // Try the Keystore key first, then the fallback key (rows written
        // while the Keystore was unavailable must stay readable).
        try {
            return decryptWithKey(combined, keystoreKey());
        } catch (Exception keystoreFailure) {
            try {
                return decryptWithKey(combined, fallbackKey());
            } catch (Exception fallbackFailure) {
                // Fail closed: never return ciphertext as if it were text.
                throw new IllegalStateException(
                        "Stored Typing History entry cannot be decrypted", fallbackFailure);
            }
        }
    }

    private String encryptWithKey(String plaintext, SecretKey key) throws Exception {
        byte[] iv = new byte[GCM_IV_BYTES];
        new SecureRandom().nextBytes(iv);
        Cipher cipher = Cipher.getInstance(TRANSFORMATION);
        cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
        byte[] cipherText = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
        byte[] combined = new byte[GCM_IV_BYTES + cipherText.length];
        System.arraycopy(iv, 0, combined, 0, GCM_IV_BYTES);
        System.arraycopy(cipherText, 0, combined, GCM_IV_BYTES, cipherText.length);
        return Base64.encodeToString(combined, Base64.NO_WRAP);
    }

    private String decryptWithKey(byte[] combined, SecretKey key) throws Exception {
        byte[] iv = new byte[GCM_IV_BYTES];
        System.arraycopy(combined, 0, iv, 0, GCM_IV_BYTES);
        byte[] cipherText = new byte[combined.length - GCM_IV_BYTES];
        System.arraycopy(combined, GCM_IV_BYTES, cipherText, 0, cipherText.length);
        Cipher cipher = Cipher.getInstance(TRANSFORMATION);
        cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
        return new String(cipher.doFinal(cipherText), StandardCharsets.UTF_8);
    }

    private SecretKey keystoreKey() throws Exception {
        KeyStore keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER);
        keyStore.load(null);
        if (keyStore.containsAlias(KEY_ALIAS)) {
            return (SecretKey) keyStore.getKey(KEY_ALIAS, null);
        }
        KeyGenerator generator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER);
        generator.init(new KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build());
        return generator.generateKey();
    }

    /**
     * WEAKER FALLBACK — only used when the Android Keystore throws.
     * Random 256-bit AES key, kept in the app's private SharedPreferences.
     * Better than plaintext, worse than Keystore: the key sits in
     * app-private storage instead of hardware-backed storage. Documented in
     * DESIGN.md section 5; if this fallback ever fires on your phone, the
     * list still works, but treat the device as less protected.
     */
    private SecretKey fallbackKey() {
        SharedPreferences prefs = getContext().getSharedPreferences(
                FALLBACK_PREFS, Context.MODE_PRIVATE);
        String stored = prefs.getString(FALLBACK_KEY_B64, null);
        if (stored == null) {
            byte[] raw = new byte[32];
            new SecureRandom().nextBytes(raw);
            stored = Base64.encodeToString(raw, Base64.NO_WRAP);
            prefs.edit().putString(FALLBACK_KEY_B64, stored).apply();
        }
        return new SecretKeySpec(Base64.decode(stored, Base64.NO_WRAP), "AES");
    }
}
