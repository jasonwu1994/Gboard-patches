package dev.jason.gboardpatches.extension.webclipboard;

import android.content.Context;
import android.content.SharedPreferences;

import java.security.SecureRandom;
import java.util.List;

public final class WebClipboardPreferences {
    public static final String PREF_FILE = "gboard_web_clipboard";
    public static final String PREF_KEY_ENABLED = "pref_web_clipboard_enabled";
    public static final String PREF_KEY_PORT = "pref_web_clipboard_port";
    public static final String PREF_KEY_RUNTIME_ACTIVE = "pref_web_clipboard_runtime_active";
    public static final String PREF_KEY_PAIRING_REQUIRED =
            "pref_web_clipboard_pairing_required";
    public static final String PREF_KEY_PAIRING_CODE = "pref_web_clipboard_pairing_code";
    public static final String PREF_KEY_LOOPBACK_INGRESS_TOKEN =
            "pref_web_clipboard_loopback_ingress_token";
    public static final String PREF_KEY_PAIRING_BLOCK_HISTORY =
            "pref_web_clipboard_pairing_block_history";

    public static final boolean DEFAULT_ENABLED = false;
    public static final int DEFAULT_PORT = 8080;
    public static final boolean DEFAULT_RUNTIME_ACTIVE = false;
    public static final boolean DEFAULT_PAIRING_REQUIRED = true;
    public static final String DEFAULT_PAIRING_CODE = "0000";
    public static final String DEFAULT_LOOPBACK_INGRESS_TOKEN = "";

    private static final int LOOPBACK_INGRESS_TOKEN_BYTES = 32;
    private static final int MIN_LOOPBACK_INGRESS_TOKEN_LENGTH = 32;
    private static final SecureRandom PAIRING_CODE_RANDOM = new SecureRandom();
    private static final SecureRandom LOOPBACK_INGRESS_TOKEN_RANDOM = new SecureRandom();
    private static final Object PAIRING_BLOCK_HISTORY_LOCK = new Object();

    private WebClipboardPreferences() {
    }

    public static SharedPreferences preferences(Context context) {
        Context lookupContext = context != null && context.getApplicationContext() != null
                ? context.getApplicationContext()
                : context;
        SharedPreferences preferences = lookupContext.getSharedPreferences(
                PREF_FILE,
                Context.MODE_PRIVATE);
        ensureDefaults(preferences);
        return preferences;
    }

    public static void ensureDefaults(SharedPreferences preferences) {
        if (preferences == null) {
            return;
        }
        SharedPreferences.Editor editor = null;
        if (!preferences.contains(PREF_KEY_ENABLED)) {
            editor = ensureEditor(editor, preferences);
            editor.putBoolean(PREF_KEY_ENABLED, DEFAULT_ENABLED);
        }
        if (!preferences.contains(PREF_KEY_PORT)) {
            editor = ensureEditor(editor, preferences);
            editor.putInt(PREF_KEY_PORT, DEFAULT_PORT);
        }
        if (!preferences.contains(PREF_KEY_RUNTIME_ACTIVE)) {
            editor = ensureEditor(editor, preferences);
            editor.putBoolean(PREF_KEY_RUNTIME_ACTIVE, DEFAULT_RUNTIME_ACTIVE);
        }
        if (!preferences.contains(PREF_KEY_PAIRING_REQUIRED)) {
            editor = ensureEditor(editor, preferences);
            editor.putBoolean(PREF_KEY_PAIRING_REQUIRED, DEFAULT_PAIRING_REQUIRED);
        }

        Object rawPairingCode = preferences.getAll().get(PREF_KEY_PAIRING_CODE);
        if (!(rawPairingCode instanceof String storedCode)
                || !WebClipboardPairingCodePolicy.isValid(storedCode)) {
            // Nothing usable is stored: seed a random code instead of a guessable default.
            editor = ensureEditor(editor, preferences);
            editor.putString(PREF_KEY_PAIRING_CODE, nextPairingCode());
        }

        Object rawLoopbackToken = preferences.getAll().get(PREF_KEY_LOOPBACK_INGRESS_TOKEN);
        String loopbackIngressToken =
                rawLoopbackToken instanceof String token && isUsableLoopbackIngressToken(token)
                        ? token
                        : nextLoopbackIngressToken();
        if (!(rawLoopbackToken instanceof String)
                || !loopbackIngressToken.equals(rawLoopbackToken)) {
            editor = ensureEditor(editor, preferences);
            editor.putString(PREF_KEY_LOOPBACK_INGRESS_TOKEN, loopbackIngressToken);
        }

        if (editor != null) {
            editor.commit();
        }
    }

    public static boolean isEnabled(SharedPreferences preferences) {
        ensureDefaults(preferences);
        return readEnabled(preferences);
    }

    public static boolean readEnabled(SharedPreferences preferences) {
        if (preferences == null) {
            return DEFAULT_ENABLED;
        }
        Boolean explicitEnabledState = readExplicitEnabledState(preferences);
        if (explicitEnabledState != null) {
            return explicitEnabledState;
        }
        try {
            return preferences.getBoolean(PREF_KEY_ENABLED, DEFAULT_ENABLED);
        } catch (Throwable ignored) {
            return DEFAULT_ENABLED;
        }
    }

    public static Boolean readExplicitEnabledState(SharedPreferences preferences) {
        if (preferences == null) {
            return null;
        }
        return readBooleanObject(preferences.getAll().get(PREF_KEY_ENABLED));
    }

    public static void setEnabled(SharedPreferences preferences, boolean enabled) {
        if (preferences == null) {
            return;
        }
        preferences.edit()
                .putBoolean(PREF_KEY_ENABLED, enabled)
                .commit();
    }

    public static int getPort(SharedPreferences preferences) {
        ensureDefaults(preferences);
        return readPort(preferences);
    }

    public static int readPort(SharedPreferences preferences) {
        if (preferences == null) {
            return DEFAULT_PORT;
        }
        Object rawValue = preferences.getAll().get(PREF_KEY_PORT);
        return sanitizePort(readIntPreference(rawValue, DEFAULT_PORT));
    }

    public static void setPort(SharedPreferences preferences, int port) {
        if (preferences == null) {
            return;
        }
        preferences.edit().putInt(PREF_KEY_PORT, sanitizePort(port)).commit();
    }

    public static boolean isRuntimeActive(SharedPreferences preferences) {
        ensureDefaults(preferences);
        return readRuntimeActive(preferences);
    }

    public static boolean readRuntimeActive(SharedPreferences preferences) {
        if (preferences == null) {
            return DEFAULT_RUNTIME_ACTIVE;
        }
        Object rawValue = preferences.getAll().get(PREF_KEY_RUNTIME_ACTIVE);
        Boolean value = readBooleanObject(rawValue);
        return value != null ? value.booleanValue() : DEFAULT_RUNTIME_ACTIVE;
    }

    public static void setRuntimeActive(SharedPreferences preferences, boolean runtimeActive) {
        if (preferences == null) {
            return;
        }
        preferences.edit().putBoolean(PREF_KEY_RUNTIME_ACTIVE, runtimeActive).commit();
    }

    public static boolean isPairingRequired(SharedPreferences preferences) {
        ensureDefaults(preferences);
        if (preferences == null) {
            return DEFAULT_PAIRING_REQUIRED;
        }
        Object rawValue = preferences.getAll().get(PREF_KEY_PAIRING_REQUIRED);
        Boolean value = readBooleanObject(rawValue);
        return value != null ? value.booleanValue() : DEFAULT_PAIRING_REQUIRED;
    }

    public static void setPairingRequired(SharedPreferences preferences, boolean required) {
        if (preferences == null) {
            return;
        }
        preferences.edit().putBoolean(PREF_KEY_PAIRING_REQUIRED, required).commit();
    }

    public static String getPairingCode(SharedPreferences preferences) {
        if (preferences == null) {
            return DEFAULT_PAIRING_CODE;
        }
        Object rawCode = preferences.getAll().get(PREF_KEY_PAIRING_CODE);
        return sanitizePairingCode(rawCode instanceof String storedCode ? storedCode : null);
    }

    /** Stores the code when it is well-formed; anything else leaves the stored code alone. */
    public static void setPairingCode(SharedPreferences preferences, String code) {
        if (preferences == null || !isValidPairingCode(code)) {
            return;
        }
        preferences.edit().putString(PREF_KEY_PAIRING_CODE, code.trim()).commit();
    }

    public static boolean isValidPairingCode(String code) {
        return code != null && WebClipboardPairingCodePolicy.isValid(code.trim());
    }

    public static String regeneratePairingCode(SharedPreferences preferences) {
        String nextCode = nextPairingCode();
        setPairingCode(preferences, nextCode);
        return nextCode;
    }

    public static String getLoopbackIngressToken(SharedPreferences preferences) {
        if (preferences == null) {
            return DEFAULT_LOOPBACK_INGRESS_TOKEN;
        }
        Object rawToken = preferences.getAll().get(PREF_KEY_LOOPBACK_INGRESS_TOKEN);
        if (rawToken instanceof String token && isUsableLoopbackIngressToken(token)) {
            return token;
        }
        return DEFAULT_LOOPBACK_INGRESS_TOKEN;
    }

    public static void setLoopbackIngressToken(SharedPreferences preferences, String token) {
        if (preferences == null) {
            return;
        }
        String sanitized = isUsableLoopbackIngressToken(token)
                ? token
                : nextLoopbackIngressToken();
        preferences.edit().putString(PREF_KEY_LOOPBACK_INGRESS_TOKEN, sanitized).commit();
    }

    public static int sanitizePort(int port) {
        return port >= 1 && port <= 65535 ? port : DEFAULT_PORT;
    }

    /** The trimmed code when it is well-formed, otherwise {@link #DEFAULT_PAIRING_CODE}. */
    public static String sanitizePairingCode(String code) {
        return isValidPairingCode(code) ? code.trim() : DEFAULT_PAIRING_CODE;
    }

    /** Adds one blocked source to the 24-hour record. Safe to call from any thread. */
    public static void recordPairingBlock(SharedPreferences preferences, String source,
            long blockedAtWallMs) {
        if (preferences == null) {
            return;
        }
        synchronized (PAIRING_BLOCK_HISTORY_LOCK) {
            String updated = WebClipboardPairingBlockHistory.recordBlock(
                    readPairingBlockHistory(preferences), source, blockedAtWallMs);
            preferences.edit().putString(PREF_KEY_PAIRING_BLOCK_HISTORY, updated).commit();
        }
    }

    /** Sources blocked within the last 24 hours, most recent first. */
    public static List<WebClipboardPairingBlockHistory.Entry> getPairingBlockHistory(
            SharedPreferences preferences, long nowWallMs) {
        return WebClipboardPairingBlockHistory.parse(
                readPairingBlockHistory(preferences), nowWallMs);
    }

    private static String readPairingBlockHistory(SharedPreferences preferences) {
        if (preferences == null) {
            return "";
        }
        Object rawHistory = preferences.getAll().get(PREF_KEY_PAIRING_BLOCK_HISTORY);
        return rawHistory instanceof String history ? history : "";
    }

    private static SharedPreferences.Editor ensureEditor(SharedPreferences.Editor editor,
            SharedPreferences preferences) {
        return editor != null ? editor : preferences.edit();
    }

    private static Boolean readBooleanObject(Object rawValue) {
        if (rawValue instanceof Boolean booleanValue) {
            return booleanValue;
        }
        if (rawValue instanceof String stringValue) {
            return Boolean.parseBoolean(stringValue);
        }
        return null;
    }

    private static int readIntPreference(Object rawValue, int defaultValue) {
        if (rawValue instanceof Number number) {
            return number.intValue();
        }
        if (rawValue instanceof String stringValue) {
            try {
                return Integer.parseInt(stringValue);
            } catch (NumberFormatException ignored) {
                return defaultValue;
            }
        }
        return defaultValue;
    }

    private static String nextPairingCode() {
        return WebClipboardPairingCodePolicy.generate(PAIRING_CODE_RANDOM);
    }

    private static String nextLoopbackIngressToken() {
        byte[] bytes = new byte[LOOPBACK_INGRESS_TOKEN_BYTES];
        LOOPBACK_INGRESS_TOKEN_RANDOM.nextBytes(bytes);
        StringBuilder builder = new StringBuilder(LOOPBACK_INGRESS_TOKEN_BYTES * 2);
        for (byte current : bytes) {
            builder.append(Character.forDigit((current >> 4) & 0xF, 16));
            builder.append(Character.forDigit(current & 0xF, 16));
        }
        return builder.toString();
    }

    private static boolean isUsableLoopbackIngressToken(String token) {
        if (token == null || token.length() < MIN_LOOPBACK_INGRESS_TOKEN_LENGTH) {
            return false;
        }
        for (int index = 0; index < token.length(); index++) {
            char current = token.charAt(index);
            if (current <= ' ' || current == '\u007f') {
                return false;
            }
        }
        return true;
    }
}
