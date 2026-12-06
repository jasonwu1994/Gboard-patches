package dev.jason.gboardpatches.extension.typinghistory;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;

/**
 * 4-digit PIN handling.
 *
 * <p>Rules (see DESIGN.md section 5):
 * <ul>
 *   <li>PIN itself is never stored. Only a salted SHA-256 hash is kept, in
 *       EncryptedSharedPreferences in the real build (TODO: swap the plain
 *       SharedPreferences below for EncryptedSharedPreferences once the
 *       extension's dependency set is confirmed).</li>
 *   <li>5 wrong attempts = 30-second lockout.</li>
 *   <li>There is no "forgot PIN" — the data key is derived from the PIN, so a
 *       forgotten PIN means the saved text cannot be recovered. This is deliberate.</li>
 * </ul>
 */
public final class TypingHistoryPinManager {
    private static final String PREFS = "typing_history_pin";
    private static final String KEY_HASH = "pin_hash";
    private static final String KEY_SALT = "pin_salt";
    private static final String KEY_FAILED = "failed_attempts";
    private static final String KEY_LOCKED_UNTIL = "locked_until_millis";

    public static final int PIN_LENGTH = 4;
    public static final int MAX_FAILED_ATTEMPTS = 5;
    public static final long LOCKOUT_MILLIS = 30_000L;

    private TypingHistoryPinManager() {}

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static boolean isPinSet(Context context) {
        return prefs(context).contains(KEY_HASH);
    }

    public static boolean isValidPinFormat(String pin) {
        if (pin == null || pin.length() != PIN_LENGTH) return false;
        for (int i = 0; i < pin.length(); i++) {
            if (!Character.isDigit(pin.charAt(i))) return false;
        }
        return true;
    }

    public static void setPin(Context context, String pin) {
        if (!isValidPinFormat(pin)) throw new IllegalArgumentException("PIN must be 4 digits");
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        String hash = hash(pin, salt);
        prefs(context).edit()
                .putString(KEY_HASH, hash)
                .putString(KEY_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
                .putInt(KEY_FAILED, 0)
                .putLong(KEY_LOCKED_UNTIL, 0L)
                .apply();
    }

    /** Returns true on success. On failure increments the counter / lockout. */
    public static boolean verifyPin(Context context, String pin) {
        if (isLockedOut(context)) return false;
        SharedPreferences p = prefs(context);
        String storedHash = p.getString(KEY_HASH, null);
        String saltB64 = p.getString(KEY_SALT, null);
        if (storedHash == null || saltB64 == null) return false;
        byte[] salt = Base64.decode(saltB64, Base64.NO_WRAP);
        boolean ok = hash(pin, salt).equals(storedHash);
        if (ok) {
            p.edit().putInt(KEY_FAILED, 0).putLong(KEY_LOCKED_UNTIL, 0L).apply();
        } else {
            int failed = p.getInt(KEY_FAILED, 0) + 1;
            SharedPreferences.Editor e = p.edit().putInt(KEY_FAILED, failed);
            if (failed >= MAX_FAILED_ATTEMPTS) {
                e.putLong(KEY_LOCKED_UNTIL, System.currentTimeMillis() + LOCKOUT_MILLIS);
                e.putInt(KEY_FAILED, 0);
            }
            e.apply();
        }
        return ok;
    }

    public static boolean isLockedOut(Context context) {
        return System.currentTimeMillis() < prefs(context).getLong(KEY_LOCKED_UNTIL, 0L);
    }

    public static long lockedUntilMillis(Context context) {
        return prefs(context).getLong(KEY_LOCKED_UNTIL, 0L);
    }

    private static String hash(String pin, byte[] salt) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(salt);
            byte[] out = digest.digest(pin.getBytes(StandardCharsets.UTF_8));
            return Base64.encodeToString(out, Base64.NO_WRAP);
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
