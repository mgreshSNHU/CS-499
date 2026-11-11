package com.example.impetus;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Creates and verifies salted PBKDF2 password records.
 */
public final class PasswordHasher {

    private static final String FORMAT = "pbkdf2-sha256";
    private static final String ALGORITHM = "PBKDF2WithHmacSHA256";

    private static final int ITERATIONS = 600_000;
    private static final int SALT_BYTES = 16;
    private static final int HASH_BYTES = 32;

    private final SecureRandom secureRandom = new SecureRandom();

    /**
     * Returns algorithm, iteration count, salt, and hash in one record.
     * Password characters are preserved exactly.
     */
    public String hash(String password) {
        if (password == null) {
            throw new IllegalArgumentException("Password is required.");
        }

        byte[] salt = new byte[SALT_BYTES];
        secureRandom.nextBytes(salt);

        byte[] derivedHash = derive(password, salt);

        return FORMAT + "$"
                + ITERATIONS + "$"
                + Base64.getEncoder().encodeToString(salt) + "$"
                + Base64.getEncoder().encodeToString(derivedHash);
    }

    /**
     * Returns false for incorrect passwords or malformed records.
     * Only this implementation's current format is accepted.
     */
    public boolean verify(String password, String storedRecord) {
        if (password == null
                || storedRecord == null
                || storedRecord.length() > 200) {
            return false;
        }

        String[] parts = storedRecord.split("\\$", -1);

        if (parts.length != 4
                || !FORMAT.equals(parts[0])
                || !String.valueOf(ITERATIONS).equals(parts[1])) {
            return false;
        }

        final byte[] salt;
        final byte[] expectedHash;

        try {
            salt = Base64.getDecoder().decode(parts[2]);
            expectedHash = Base64.getDecoder().decode(parts[3]);
        } catch (IllegalArgumentException exception) {
            return false;
        }

        if (salt.length != SALT_BYTES
                || expectedHash.length != HASH_BYTES) {
            return false;
        }

        byte[] actualHash = derive(password, salt);

        return MessageDigest.isEqual(expectedHash, actualHash);
    }

    private byte[] derive(String password, byte[] salt) {
        char[] characters = password.toCharArray();

        PBEKeySpec specification = new PBEKeySpec(
                characters,
                salt,
                ITERATIONS,
                HASH_BYTES * 8
        );

        try {
            return SecretKeyFactory.getInstance(ALGORITHM)
                    .generateSecret(specification)
                    .getEncoded();
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException(
                    "Password hashing is unavailable.",
                    exception
            );
        } finally {
            specification.clearPassword();
            Arrays.fill(characters, '\0');
        }
    }
}