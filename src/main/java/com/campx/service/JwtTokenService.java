package com.campx.service;

import com.campx.config.AppProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * HS256 JWT token issuer and verifier matching Node.js {@code makeToken()} and {@code tokenUser()}.
 * Header: {@code {"alg":"HS256","typ":"JWT"}}.
 * Payload: {@code {"sub":"<userId>","exp":<epochSeconds>}} (7-day TTL).
 */
@Component
public class JwtTokenService {

    public static final long TOKEN_TTL_SECONDS = 7L * 86_400L;
    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final Base64.Encoder BASE64_URL_ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder BASE64_URL_DECODER = Base64.getUrlDecoder();

    private final byte[] secretBytes;
    private final ObjectMapper objectMapper;

    public JwtTokenService(AppProperties properties, ObjectMapper objectMapper) {
        this.secretBytes = properties.getJwtSecret().getBytes(StandardCharsets.UTF_8);
        this.objectMapper = objectMapper;
    }

    public String createToken(String userId) {
        long exp = Instant.now().getEpochSecond() + TOKEN_TTL_SECONDS;
        return createToken(userId, exp);
    }

    public String createToken(String userId, long expEpochSeconds) {
        try {
            Map<String, Object> header = new LinkedHashMap<>();
            header.put("alg", "HS256");
            header.put("typ", "JWT");

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("sub", userId);
            payload.put("exp", expEpochSeconds);

            String headerB64 = BASE64_URL_ENCODER.encodeToString(objectMapper.writeValueAsBytes(header));
            String payloadB64 = BASE64_URL_ENCODER.encodeToString(objectMapper.writeValueAsBytes(payload));
            String unsigned = headerB64 + "." + payloadB64;
            String signatureB64 = BASE64_URL_ENCODER.encodeToString(sign(unsigned));
            return unsigned + "." + signatureB64;
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to sign JWT token.", ex);
        }
    }

    public Optional<String> verifyAndExtractUserId(String token) {
        return verifyAndExtractUserId(token, System.currentTimeMillis() / 1000.0);
    }

    Optional<String> verifyAndExtractUserId(String token, double nowSeconds) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        try {
            String[] parts = token.split("\\.");
            if (parts.length != 3) {
                return Optional.empty();
            }
            String unsigned = parts[0] + "." + parts[1];
            byte[] expected = sign(unsigned);
            byte[] actual = BASE64_URL_DECODER.decode(parts[2]);
            if (actual.length != expected.length || !MessageDigest.isEqual(actual, expected)) {
                return Optional.empty();
            }

            JsonNode header = objectMapper.readTree(BASE64_URL_DECODER.decode(parts[0]));
            if (!"HS256".equals(header.path("alg").asText())) {
                return Optional.empty();
            }

            JsonNode payload = objectMapper.readTree(BASE64_URL_DECODER.decode(parts[1]));
            String subject = payload.path("sub").asText(null);
            if (subject == null || subject.isBlank() || !payload.hasNonNull("exp")) {
                return Optional.empty();
            }
            double exp = payload.get("exp").asDouble(Double.NaN);
            if (Double.isNaN(exp) || exp <= nowSeconds) {
                return Optional.empty();
            }
            return Optional.of(subject);
        } catch (Exception ex) {
            return Optional.empty();
        }
    }

    private byte[] sign(String unsigned) throws GeneralSecurityException {
        Mac mac = Mac.getInstance(HMAC_ALGORITHM);
        mac.init(new SecretKeySpec(secretBytes, HMAC_ALGORITHM));
        return mac.doFinal(unsigned.getBytes(StandardCharsets.UTF_8));
    }
}
