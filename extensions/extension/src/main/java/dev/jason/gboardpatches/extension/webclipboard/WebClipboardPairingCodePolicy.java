package dev.jason.gboardpatches.extension.webclipboard;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Locale;

/**
 * Format rules for the Web Clipboard pairing code.
 *
 * <p>A generated code is {@link #GENERATED_LENGTH} digits so it stays quick to type. A code the
 * user sets may be {@link #MIN_LENGTH} to {@link #MAX_LENGTH} ASCII letters or digits and is
 * case-sensitive.
 */
public final class WebClipboardPairingCodePolicy {
    public static final int MIN_LENGTH = 4;
    public static final int MAX_LENGTH = 20;
    public static final int GENERATED_LENGTH = 4;
    private static final int GENERATED_CODE_BOUND = 10_000;
    private static final String OVERSIZED_ATTEMPT = "#oversized";

    private WebClipboardPairingCodePolicy() {
    }

    public static boolean isValid(String code) {
        if (code == null) {
            return false;
        }
        int length = code.length();
        if (length < MIN_LENGTH || length > MAX_LENGTH) {
            return false;
        }
        for (int index = 0; index < length; index++) {
            if (!isAllowedCharacter(code.charAt(index))) {
                return false;
            }
        }
        return true;
    }

    /** True when the code has the generated shape, {@link #GENERATED_LENGTH} digits. */
    public static boolean isGeneratedFormat(String code) {
        if (code == null || code.length() != GENERATED_LENGTH) {
            return false;
        }
        for (int index = 0; index < GENERATED_LENGTH; index++) {
            char current = code.charAt(index);
            if (current < '0' || current > '9') {
                return false;
            }
        }
        return true;
    }

    /**
     * Length a browser may be told before it is paired: {@link #GENERATED_LENGTH} for a
     * generated-format code, otherwise 0 so the length of a custom code is not disclosed.
     */
    public static int advertisedLength(String code) {
        return isGeneratedFormat(code) ? GENERATED_LENGTH : 0;
    }

    public static String generate(SecureRandom random) {
        SecureRandom source = random == null ? new SecureRandom() : random;
        return String.format(Locale.US, "%04d", source.nextInt(GENERATED_CODE_BOUND));
    }

    /**
     * Exact, case-sensitive comparison. A supplied value that is not a well-formed code never
     * matches, and neither does anything when the expected code is itself malformed.
     */
    public static boolean matches(String expectedCode, String suppliedCode) {
        if (!isValid(expectedCode) || !isValid(suppliedCode)) {
            return false;
        }
        return MessageDigest.isEqual(digest(expectedCode), digest(suppliedCode));
    }

    /**
     * Bounded identity of a wrong attempt, used to tell repeated submissions of one wrong value
     * apart from new guesses. Values longer than any valid code share one identity.
     */
    public static String attemptIdentity(String suppliedCode) {
        if (suppliedCode == null) {
            return "";
        }
        return suppliedCode.length() > MAX_LENGTH ? OVERSIZED_ATTEMPT : suppliedCode;
    }

    private static boolean isAllowedCharacter(char current) {
        return (current >= '0' && current <= '9')
                || (current >= 'A' && current <= 'Z')
                || (current >= 'a' && current <= 'z');
    }

    private static byte[] digest(String value) {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        try {
            // Hashing first keeps the comparison time independent of the code length.
            return MessageDigest.getInstance("SHA-256").digest(bytes);
        } catch (Exception ignored) {
            byte[] padded = new byte[MAX_LENGTH + 1];
            System.arraycopy(bytes, 0, padded, 0, bytes.length);
            padded[MAX_LENGTH] = (byte) bytes.length;
            return padded;
        }
    }
}
