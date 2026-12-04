package com.ayoubadoini.documind.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Locale;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public final class PinHelper {
    private static final int ITERATIONS = 150_000;
    private static final int SALT_BYTES = 16;
    private static final int KEY_BITS = 256;
    private static final int MAX_ATTEMPTS = 5;
    private static final long LOCKOUT_MILLIS = 30_000L;

    /** Empeche l'instanciation du helper de securite PIN. */
    private PinHelper() { }

    /** Cree un hash PBKDF2-SHA256 avec un sel aleatoire unique. */
    public static String createHash(String pin) {
        byte[] salt = new byte[SALT_BYTES];
        new SecureRandom().nextBytes(salt);
        byte[] hash = derive(pin, salt, ITERATIONS);
        return "pbkdf2_sha256$" + ITERATIONS + "$"
                + toHex(salt) + "$" + toHex(hash);
    }

    /** Verifie un PIN, applique le delai apres cinq echecs et migre les anciens hashes. */
    public static boolean verify(PrefsManager prefs, String pin) {
        if (getRemainingLockoutMillis(prefs) > 0) return false;
        String stored = prefs.getPinHash();
        boolean valid = verifyHash(pin, stored);
        if (valid && !stored.startsWith("pbkdf2_sha256$")) prefs.setPinHash(createHash(pin));
        if (valid) {
            prefs.setPinFailedAttempts(0);
            prefs.setPinLockoutUntil(0L);
        } else {
            int attempts = prefs.getPinFailedAttempts() + 1;
            if (attempts >= MAX_ATTEMPTS) {
                prefs.setPinFailedAttempts(0);
                prefs.setPinLockoutUntil(System.currentTimeMillis() + LOCKOUT_MILLIS);
            } else {
                prefs.setPinFailedAttempts(attempts);
            }
        }
        return valid;
    }

    /** Verifie un hash PBKDF2 ou l'ancien format SHA-256 sans acceder aux preferences. */
    public static boolean verifyHash(String pin, String stored) {
        if (stored == null) return false;
        if (stored.startsWith("pbkdf2_sha256$")) {
            String[] parts = stored.split("\\$", -1);
            return parts.length == 4 && verifyPbkdf2(pin, parts);
        }
        return constantTimeEquals(legacyHash(pin), stored);
    }

    /** Retourne le temps restant avant la prochaine tentative autorisee. */
    public static long getRemainingLockoutMillis(PrefsManager prefs) {
        return Math.max(0L, prefs.getPinLockoutUntil() - System.currentTimeMillis());
    }

    /** Derive et compare le hash PBKDF2 stocke en SharedPreferences. */
    private static boolean verifyPbkdf2(String pin, String[] parts) {
        try {
            int iterations = Integer.parseInt(parts[1]);
            if (iterations < 100_000 || iterations > 1_000_000) return false;
            byte[] salt = fromHex(parts[2]);
            byte[] expected = fromHex(parts[3]);
            if (salt == null || expected == null) return false;
            if (salt.length != SALT_BYTES || expected.length != KEY_BITS / 8) return false;
            return MessageDigest.isEqual(expected, derive(pin, salt, iterations));
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    /** Encode les octets du sel et du digest sans dependance Android. */
    private static String toHex(byte[] value) {
        StringBuilder output = new StringBuilder(value.length * 2);
        for (byte item : value) output.append(String.format(Locale.ROOT, "%02x", item & 0xff));
        return output.toString();
    }

    /** Decode une chaine hexadecimale stricte ou signale son format invalide. */
    private static byte[] fromHex(String value) {
        if (value.length() % 2 != 0) return null;
        byte[] decoded = new byte[value.length() / 2];
        for (int i = 0; i < decoded.length; i++) {
            int high = Character.digit(value.charAt(i * 2), 16);
            int low = Character.digit(value.charAt(i * 2 + 1), 16);
            if (high < 0 || low < 0) return null;
            decoded[i] = (byte) ((high << 4) + low);
        }
        return decoded;
    }

    /** Produit le digest PBKDF2-SHA256 et efface la copie temporaire du PIN. */
    private static byte[] derive(String pin, byte[] salt, int iterations) {
        PBEKeySpec spec = new PBEKeySpec(pin.toCharArray(), salt, iterations, KEY_BITS);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(spec).getEncoded();
        } catch (java.security.GeneralSecurityException exception) {
            throw new IllegalStateException("PBKDF2-SHA256 is unavailable", exception);
        } finally {
            spec.clearPassword();
        }
    }

    /** Compare en temps constant les representations sensibles. */
    private static boolean constantTimeEquals(String first, String second) {
        return MessageDigest.isEqual(first.getBytes(StandardCharsets.UTF_8),
                second.getBytes(StandardCharsets.UTF_8));
    }

    /** Calcule l'ancien SHA-256 uniquement pour migrer les preferences existantes. */
    private static String legacyHash(String pin) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(pin.getBytes(StandardCharsets.UTF_8));
            StringBuilder output = new StringBuilder(digest.length * 2);
            for (byte value : digest) output.append(String.format(Locale.ROOT, "%02x", value & 0xff));
            return output.toString();
        } catch (java.security.NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }
}
