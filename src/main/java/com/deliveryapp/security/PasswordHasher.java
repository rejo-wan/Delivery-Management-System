package com.deliveryapp.security;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.regex.Pattern;

/**
 * Salted PBKDF2-HMAC-SHA512 hashing (built into the JDK) for passwords and one-time codes.
 * Stored form: {@code pbkdf2-sha512$iterations$salt$hash} (Base64 parts).
 */
public final class PasswordHasher {
    private PasswordHasher() {
    }

    static final String PREFIX = "pbkdf2-sha512";
    private static final int ITERATIONS = 210_000;
    private static final int SALT_BYTES = 16;
    private static final int KEY_BITS = 256;
    private static final Pattern FORMAT = Pattern.compile(
            "pbkdf2-sha512\\$([0-9]{4,7})\\$([A-Za-z0-9+/]{22}==)\\$([A-Za-z0-9+/]{43}=)");
    private static final SecureRandom RANDOM = new SecureRandom();

    public static String hash(String secret) {
        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        Base64.Encoder b64 = Base64.getEncoder();
        return PREFIX + "$" + ITERATIONS + "$" + b64.encodeToString(salt) + "$"
                + b64.encodeToString(derive(secret, salt, ITERATIONS));
    }

    public static boolean isHashed(String stored) {
        return stored != null && FORMAT.matcher(stored).matches();
    }

    /**
     * Checks a secret against a stored value. A value that is not in the hashed form is treated as a
     * not-yet-upgraded record from an older version and compared directly.
     */
    public static boolean verify(String secret, String stored) {
        if (secret == null || stored == null) {
            return false;
        }
        var m = FORMAT.matcher(stored);
        if (!m.matches()) {
            return MessageDigest.isEqual(secret.getBytes(StandardCharsets.UTF_8),
                    stored.getBytes(StandardCharsets.UTF_8));
        }
        byte[] salt = Base64.getDecoder().decode(m.group(2));
        byte[] expected = Base64.getDecoder().decode(m.group(3));
        return MessageDigest.isEqual(expected, derive(secret, salt, Integer.parseInt(m.group(1))));
    }

    private static byte[] derive(String secret, byte[] salt, int iterations) {
        PBEKeySpec spec = new PBEKeySpec(secret.toCharArray(), salt, iterations, KEY_BITS);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA512").generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Password hashing is not available in this Java runtime.", e);
        } finally {
            spec.clearPassword();
        }
    }
}
