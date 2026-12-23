package com.campx;

import com.campx.config.DatabaseConnectionManager;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.file.Path;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end MockMvc integration tests mirroring all 6 suites in {@code server.test.js}
 * against an isolated temporary SQLite database and upload directory.
 */
@SpringBootTest
@AutoConfigureMockMvc
class CampXApiIntegrationTest {

    @TempDir
    static Path tempDir;

    private static final String DOMAIN_ERROR =
            "Access restricted. Please use your official BMSCE email address to register.";
    private static final String DOMAIN_LOGIN_ERROR =
            "Access restricted. Please use your official BMSCE email address to log in.";
    private static final String RECOVERY_QUESTION = "What city were you born in?";
    private static final String RECOVERY_ANSWER = "Bengaluru";

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        registry.add("campx.root-dir", () -> Path.of(".").toAbsolutePath().normalize().toString());
        registry.add("campx.data-dir", () -> tempDir.resolve("data").toString());
        registry.add("campx.upload-dir", () -> tempDir.resolve("uploads").toString());
        registry.add("campx.db-path", () -> tempDir.resolve("data/campx.sqlite").toString());
        registry.add("campx.jwt-secret", () -> "integration-test-secret");
        registry.add("campx.admin-emails", () -> "admin@bmsce.ac.in");
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private DatabaseConnectionManager db;

    private JsonNode registerAndLogin(String email, String name) throws Exception {
        String registerBody = objectMapper.writeValueAsString(Map.of(
                "email", email,
                "name", name,
                "studentId", "S123",
                "college", "BMS College of Engineering",
                "password", "secure-password",
                "securityQuestion", RECOVERY_QUESTION,
                "securityAnswer", RECOVERY_ANSWER
        ));
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.message").value("Your account is ready. Log in to continue."));

        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "password", "secure-password"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.emailVerified").value(true))
                .andReturn();
        return objectMapper.readTree(loginResult.getResponse().getContentAsString());
    }

    @Test
    void healthAndStaticFrontendRoutesWork() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", containsString("no-store")))
                .andExpect(jsonPath("$.status").value("ok"))
                .andExpect(jsonPath("$.database").value("connected"));

        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
        mockMvc.perform(get("/style.css")).andExpect(status().isOk());
        mockMvc.perform(get("/script.js")).andExpect(status().isOk());
    }

    @Test
    void fullAccountListingPhotoUploadAndExchangeFlow() throws Exception {
        JsonNode owner = registerAndLogin("flow-owner@bmsce.ac.in", "Owner Student");
        String ownerToken = owner.get("token").asText();

        MockMultipartFile validPng = new MockMultipartFile(
                "images",
                "calc.png",
                "image/png",
                new byte[]{(byte) 137, 80, 78, 71, 13, 10, 26, 10, 0, 1, 2}
        );

        MvcResult createdListing = mockMvc.perform(multipart("/api/listings")
                        .file(validPng)
                        .header("Authorization", "Bearer " + ownerToken)
                        .param("title", "Graphing calculator")
                        .param("description", "Works well")
                        .param("category", "Electronics")
                        .param("type", "free")
                        .param("price", "0")
                        .param("deposit", "0")
                        .param("condition", "good")
                        .param("pickupLocation", "Library"))
                .andExpect(status().isCreated())
                .andReturn();
        String listingId = objectMapper.readTree(createdListing.getResponse().getContentAsString()).get("_id").asText();

        JsonNode requester = registerAndLogin("flow-req@bmsce.ac.in", "Requester Student");
        String requesterToken = requester.get("token").asText();

        MvcResult browseResult = mockMvc.perform(get("/api/listings")
                        .header("Authorization", "Bearer " + requesterToken)
                        .param("q", "calculator"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].owner.name").value("Owner Student"))
                .andReturn();
        String imagePath = objectMapper.readTree(browseResult.getResponse().getContentAsString())
                .get("items").get(0).get("images").get(0).asText();
        mockMvc.perform(get(imagePath))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));

        // Send request + verify idempotency returns 200 with same _id
        String endDate = LocalDate.now(ZoneOffset.UTC).plusDays(2).toString();
        String requestJson = objectMapper.writeValueAsString(Map.of(
                "listingId", listingId,
                "message", "May I borrow this?",
                "idempotencyKey", "one-test-request-001",
                "endDate", endDate
        ));
        MvcResult sent = mockMvc.perform(post("/api/requests")
                        .header("Authorization", "Bearer " + requesterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson))
                .andExpect(status().isCreated())
                .andReturn();
        String requestId = objectMapper.readTree(sent.getResponse().getContentAsString()).get("_id").asText();

        mockMvc.perform(post("/api/requests")
                        .header("Authorization", "Bearer " + requesterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._id").value(requestId));

        mockMvc.perform(patch("/api/requests/" + requestId + "/accept")
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk());

        // Availability now reports the booked date range
        mockMvc.perform(get("/api/listings/" + listingId + "/availability")
                        .header("Authorization", "Bearer " + requesterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.booked.length()").value(1));

        // Cannot delete listing while active request exists
        mockMvc.perform(delete("/api/listings/" + listingId)
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/api/requests/" + requestId + "/handover")
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/requests/" + requestId + "/handover")
                        .header("Authorization", "Bearer " + requesterToken))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/requests/" + requestId + "/return")
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/requests/" + requestId + "/return")
                        .header("Authorization", "Bearer " + requesterToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/requests")
                        .header("Authorization", "Bearer " + requesterToken)
                        .param("role", "requester"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("completed"));

        // Soft delete now succeeds
        mockMvc.perform(delete("/api/listings/" + listingId)
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk());
    }

    @Test
    void registrationAndLoginRejectNonBmsceDomains() throws Exception {
        for (String badEmail : new String[]{
                "student@gmail.com",
                "student@outlook.com",
                "student@yahoo.co.in",
                "student@notbmsce.ac.in",
                "student@bmsce.ac.in.example.com",
                "student@bmsce.ac.in.evil.io"
        }) {
            mockMvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of(
                                    "email", badEmail,
                                    "name", "Outside Student",
                                    "studentId", "S9",
                                    "college", "BMSCE",
                                    "password", "secure-password",
                                    "securityQuestion", RECOVERY_QUESTION,
                                    "securityAnswer", RECOVERY_ANSWER
                            ))))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.error").value(DOMAIN_ERROR));
        }

        registerAndLogin("UPPERCASE@BMSCE.AC.IN", "Upper Student");

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "student@gmail.com",
                                "password", "secure-password"
                        ))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value(DOMAIN_LOGIN_ERROR));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "uppercase@bmsce.ac.in",
                                "password", "secure-password"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.email").value("uppercase@bmsce.ac.in"));
    }

    @Test
    void passwordChangeAndRecoveryFlowWithFiveAttemptLockout() throws Exception {
        JsonNode login = registerAndLogin("recover-it@bmsce.ac.in", "Recover Student");
        String token = login.get("token").asText();

        // Wrong current password
        mockMvc.perform(post("/api/auth/password")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "currentPassword", "wrong",
                                "newPassword", "brand-new-pass"
                        ))))
                .andExpect(status().isBadRequest());

        // Same password rejected
        mockMvc.perform(post("/api/auth/password")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "currentPassword", "secure-password",
                                "newPassword", "secure-password"
                        ))))
                .andExpect(status().isBadRequest());

        // Valid password change
        mockMvc.perform(post("/api/auth/password")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "currentPassword", "secure-password",
                                "newPassword", "brand-new-pass"
                        ))))
                .andExpect(status().isOk());

        // Recovery lookup
        mockMvc.perform(post("/api/auth/recovery/lookup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", "recover-it@bmsce.ac.in"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.question").value(RECOVERY_QUESTION));

        // Case-insensitive reset
        mockMvc.perform(post("/api/auth/recovery/reset")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "recover-it@bmsce.ac.in",
                                "securityAnswer", "  bengaluru ",
                                "newPassword", "recovered-pass"
                        ))))
                .andExpect(status().isOk());

        // Five wrong attempts then 429 lockout
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/auth/recovery/reset")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of(
                                    "email", "recover-it@bmsce.ac.in",
                                    "securityAnswer", "wrong-" + i,
                                    "newPassword", "another-pass"
                            ))))
                    .andExpect(status().isBadRequest());
        }
        mockMvc.perform(post("/api/auth/recovery/reset")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "recover-it@bmsce.ac.in",
                                "securityAnswer", "bengaluru",
                                "newPassword", "another-pass"
                        ))))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void adminModerationListsResolvesHidesAndSuspends() throws Exception {
        JsonNode owner = registerAndLogin("adm-owner@bmsce.ac.in", "Owner Student");
        JsonNode requester = registerAndLogin("adm-req@bmsce.ac.in", "Requester Student");
        JsonNode admin = registerAndLogin("admin@bmsce.ac.in", "Moderator");
        assertTrue(admin.get("user").get("isAdmin").asBoolean());

        String ownerToken = owner.get("token").asText();
        String requesterToken = requester.get("token").asText();
        String adminToken = admin.get("token").asText();

        MvcResult listingResult = mockMvc.perform(multipart("/api/listings")
                        .header("Authorization", "Bearer " + ownerToken)
                        .param("title", "Lab coat")
                        .param("description", "Size M")
                        .param("category", "Lab & gear")
                        .param("type", "free")
                        .param("price", "0")
                        .param("deposit", "0")
                        .param("condition", "good")
                        .param("pickupLocation", "Lab block"))
                .andExpect(status().isCreated())
                .andReturn();
        String listingId = objectMapper.readTree(listingResult.getResponse().getContentAsString()).get("_id").asText();

        MvcResult reqResult = mockMvc.perform(post("/api/requests")
                        .header("Authorization", "Bearer " + requesterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "listingId", listingId,
                                "idempotencyKey", "admin-test-request-001",
                                "endDate", LocalDate.now(ZoneOffset.UTC).plusDays(2).toString()
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        String requestId = objectMapper.readTree(reqResult.getResponse().getContentAsString()).get("_id").asText();

        mockMvc.perform(patch("/api/requests/" + requestId + "/accept").header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/requests/" + requestId + "/handover").header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/requests/" + requestId + "/handover").header("Authorization", "Bearer " + requesterToken))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/requests/" + requestId + "/return")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("damaged", true, "notes", "Torn sleeve"))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/admin/reports").header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("Administrators only."));

        mockMvc.perform(get("/api/admin/reports").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reports[0].kind").value("damage"))
                .andExpect(jsonPath("$.reports[0].damageNotes").value("Torn sleeve"));

        mockMvc.perform(post("/api/admin/requests/" + requestId + "/resolve")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "outcome", "completed",
                                "note", "Borrower covers the repair."
                        ))))
                .andExpect(status().isOk());

        String requesterId = requester.get("user").get("id").asText();
        String adminId = admin.get("user").get("id").asText();

        mockMvc.perform(post("/api/admin/users/" + adminId + "/suspend")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/admin/users/" + requesterId + "/suspend")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("reason", "Did not return item"))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/listings").header("Authorization", "Bearer " + requesterToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/admin/users/" + requesterId + "/restore")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/admin/listings/" + listingId + "/hide")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("reason", "Damaged item"))))
                .andExpect(status().isOk());
    }

    @Test
    void legacyVerificationEndpointsAreAbsentAndUnverifiedRowsWork() throws Exception {
        JsonNode login = registerAndLogin("legacy-it@bmsce.ac.in", "Legacy Student");
        String token = login.get("token").asText();

        mockMvc.perform(get("/api/auth/verify").param("token", "anything"))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/auth/resend-verification")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());

        db.executeWrite(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("UPDATE users SET email_verified = 0 WHERE email = ?")) {
                ps.setString(1, "legacy-it@bmsce.ac.in");
                ps.executeUpdate();
            }
            return null;
        });

        mockMvc.perform(get("/api/listings").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        int storedVerified = db.executeRead(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("SELECT email_verified FROM users WHERE email = ?")) {
                ps.setString(1, "legacy-it@bmsce.ac.in");
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? rs.getInt(1) : -1;
                }
            }
        });
        assertEquals(0, storedVerified);
    }
}
