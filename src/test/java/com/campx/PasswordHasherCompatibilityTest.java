package com.campx;

import com.campx.config.AppProperties;
import com.campx.service.JwtTokenService;
import com.campx.service.PasswordHasher;
import com.campx.service.ValidationUtils;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies byte-for-byte compatibility between Node.js {@code server.js} and Java
 * for scrypt hashing (passwords &amp; normalized recovery answers) and HS256 JWT tokens.
 * Vectors were generated directly from Node.js using dummy inputs (never {@code .env} secrets).
 */
class PasswordHasherCompatibilityTest {

    private static final String DUMMY_SALT = "0123456789abcdef0123456789abcdef";
    private static final String NODE_PASSWORD_VECTOR =
            "0123456789abcdef0123456789abcdef:3d3bd6a7e450370dc941564929c84e24a3c2bdda86bb6ebb8a524ea9bb76371ef9fdeb3a821f09f300207b344c4d7d1e48c8679c8196f564ad3dbba765ad95f5";
    private static final String NODE_ANSWER_VECTOR =
            "0123456789abcdef0123456789abcdef:a718f7952a1122d29cc1f92831f7c2798a68c524dc647d3d4d74489221cdf67b400525a6e906016600867f5fffc02b511b3eb2a22565fbc3481727bdd8790230";

    private static final String NODE_JWT_VECTOR =
            "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiIxMTExMTExMS0yMjIyLTMzMzMtNDQ0NC01NTU1NTU1NTU1NTUiLCJleHAiOjE4MDAwMDAwMDB9.iCHb0SjCH8vXblDWaUC0RV85PNpImcig_GiBbhA5Llo";

    @Test
    void scryptMatchesNodeJsPasswordVectorExactly() {
        PasswordHasher hasher = new PasswordHasher();
        String computed = hasher.hashWithSalt("secure-password", DUMMY_SALT);
        assertEquals(NODE_PASSWORD_VECTOR, computed);
        assertTrue(hasher.matches("secure-password", NODE_PASSWORD_VECTOR));
        assertFalse(hasher.matches("wrong-password", NODE_PASSWORD_VECTOR));
    }

    @Test
    void scryptMatchesNodeJsNormalizedRecoveryAnswerVector() {
        PasswordHasher hasher = new PasswordHasher();
        String normalized = ValidationUtils.normalizeAnswer("  Bengaluru  ");
        assertEquals("bengaluru", normalized);
        assertEquals(NODE_ANSWER_VECTOR, hasher.hashWithSalt(normalized, DUMMY_SALT));
        assertTrue(hasher.matches(normalized, NODE_ANSWER_VECTOR));
        assertFalse(hasher.matches("chennai", NODE_ANSWER_VECTOR));
    }

    @Test
    void randomSaltProducesStandardNodeFormat() {
        PasswordHasher hasher = new PasswordHasher();
        String hashed = hasher.hash("campx-student-pass");
        String[] parts = hashed.split(":");
        assertEquals(2, parts.length);
        assertEquals(32, parts[0].length());
        assertEquals(128, parts[1].length());
        assertTrue(hasher.matches("campx-student-pass", hashed));
    }

    @Test
    void jwtMatchesNodeJsHs256VectorAndExpirationSemantics() {
        AppProperties props = new AppProperties(".", "", "", "", "test-secret", "", "");
        JwtTokenService jwtService = new JwtTokenService(props, new ObjectMapper());

        // Verify Java verifies Node-generated token
        Optional<String> userId = jwtService.verifyAndExtractUserId(NODE_JWT_VECTOR);
        assertEquals(Optional.of("11111111-2222-3333-4444-555555555555"), userId);

        // Verify Java rejects expired token (and exact equality boundary exp <= now)
        String expired = jwtService.createToken("user-1", 1000L);
        assertTrue(jwtService.verifyAndExtractUserId(expired).isEmpty());

        // Verify tampered signature rejected
        assertTrue(jwtService.verifyAndExtractUserId(NODE_JWT_VECTOR + "x").isEmpty());

        // Verify wrong secret rejected
        AppProperties otherProps = new AppProperties(".", "", "", "", "other-secret", "", "");
        JwtTokenService otherJwt = new JwtTokenService(otherProps, new ObjectMapper());
        assertTrue(otherJwt.verifyAndExtractUserId(NODE_JWT_VECTOR).isEmpty());
    }
}
