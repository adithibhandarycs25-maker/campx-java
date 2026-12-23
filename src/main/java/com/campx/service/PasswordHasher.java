package com.campx.service;

import org.bouncycastle.crypto.generators.SCrypt;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HexFormat;

/**
 * Password and recovery-answer hasher compatible byte-for-byte with Node.js {@code crypto.scryptSync}:
 * <ul>
 *     <li>Salt: 16 random bytes rendered as 32 lowercase hex characters, passed as UTF-8 bytes to scrypt.</li>
 *     <li>Parameters: {@code N = 16384}, {@code r = 8}, {@code p = 1}, {@code dkLen = 64}.</li>
 *     <li>Stored format: {@code <32-hex-salt>:<128-hex-derived-key>}.</li>
 * </ul>
 */
@Component
public class PasswordHasher {

    private static final int SALT_BYTES = 16;
    private static final int SCRYPT_COST = 16384;
    private static final int SCRYPT_BLOCK_SIZE = 8;
    private static final int SCRYPT_PARALLELIZATION = 1;
    private static final int KEY_LENGTH_BYTES = 64;

    private final SecureRandom secureRandom = new SecureRandom();
    private final HexFormat hex = HexFormat.of();

    public String hash(String value) {
        byte[] saltBytes = new byte[SALT_BYTES];
        secureRandom.nextBytes(saltBytes);
        String saltHex = hex.formatHex(saltBytes);
        return hashWithSalt(value, saltHex);
    }

    public String hashWithSalt(String value, String saltHex) {
        if (value == null || saltHex == null || saltHex.isEmpty()) {
            throw new IllegalArgumentException("Password and salt must not be null or empty.");
        }
        byte[] derived = SCrypt.generate(
                value.getBytes(StandardCharsets.UTF_8),
                saltHex.getBytes(StandardCharsets.UTF_8),
                SCRYPT_COST,
                SCRYPT_BLOCK_SIZE,
                SCRYPT_PARALLELIZATION,
                KEY_LENGTH_BYTES
        );
        return saltHex + ":" + hex.formatHex(derived);
    }

    public boolean matches(String value, String storedHash) {
        if (value == null || storedHash == null) {
            return false;
        }
        String[] parts = storedHash.split(":", 2);
        if (parts.length != 2 || parts[0].isEmpty() || parts[1].isEmpty()) {
            return false;
        }
        try {
            byte[] expected = hex.parseHex(parts[1]);
            byte[] actual = SCrypt.generate(
                    value.getBytes(StandardCharsets.UTF_8),
                    parts[0].getBytes(StandardCharsets.UTF_8),
                    SCRYPT_COST,
                    SCRYPT_BLOCK_SIZE,
                    SCRYPT_PARALLELIZATION,
                    KEY_LENGTH_BYTES
            );
            return actual.length == expected.length && MessageDigest.isEqual(actual, expected);
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }
}
