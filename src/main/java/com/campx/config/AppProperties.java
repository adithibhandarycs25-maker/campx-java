package com.campx.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.Collections;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Resolves CampX runtime settings from OS environment variables, Spring properties,
 * and the existing {@code .env} file (in that priority order).
 * Secrets are never logged.
 */
@Component
public class AppProperties {

    private static final Logger log = LoggerFactory.getLogger(AppProperties.class);

    private final Path rootDir;
    private final Path dataDir;
    private final Path uploadDir;
    private final Path dbPath;
    private final String jwtSecret;
    private final String clientOrigin;
    private final Set<String> adminEmails;

    public AppProperties(
            @Value("${campx.root-dir:.}") String rootDirProp,
            @Value("${campx.data-dir:}") String dataDirProp,
            @Value("${campx.upload-dir:}") String uploadDirProp,
            @Value("${campx.db-path:}") String dbPathProp,
            @Value("${campx.jwt-secret:}") String jwtSecretProp,
            @Value("${campx.client-origin:}") String clientOriginProp,
            @Value("${campx.admin-emails:}") String adminEmailsProp
    ) {
        this.rootDir = Path.of(rootDirProp).toAbsolutePath().normalize();
        Map<String, String> envFile = EnvFileLoader.load(this.rootDir.resolve(".env"));

        this.dataDir = resolvePath(dataDirProp, this.rootDir.resolve("data"));
        this.uploadDir = resolvePath(uploadDirProp, this.rootDir.resolve("uploads"));
        this.dbPath = resolvePath(dbPathProp, this.dataDir.resolve("campx.sqlite"));

        String resolvedSecret = firstNonBlank(jwtSecretProp, System.getenv("JWT_SECRET"), envFile.get("JWT_SECRET"));
        if (resolvedSecret == null) {
            byte[] random = new byte[32];
            new SecureRandom().nextBytes(random);
            resolvedSecret = HexFormat.of().formatHex(random);
            log.warn("JWT_SECRET is unset; login tokens will expire when the server restarts.");
        }
        this.jwtSecret = resolvedSecret;

        String origin = firstNonBlank(clientOriginProp, System.getenv("CLIENT_ORIGIN"), envFile.get("CLIENT_ORIGIN"));
        this.clientOrigin = origin == null ? "" : origin;

        String rawAdmins = firstNonBlank(adminEmailsProp, System.getenv("ADMIN_EMAILS"), envFile.get("ADMIN_EMAILS"));
        this.adminEmails = parseAdminEmails(rawAdmins);
    }

    private Path resolvePath(String override, Path fallback) {
        if (override != null && !override.isBlank()) {
            return Path.of(override).toAbsolutePath().normalize();
        }
        return fallback.toAbsolutePath().normalize();
    }

    private String firstNonBlank(String... candidates) {
        for (String c : candidates) {
            if (c != null && !c.isBlank()) {
                return c;
            }
        }
        return null;
    }

    private Set<String> parseAdminEmails(String raw) {
        if (raw == null || raw.isBlank()) {
            return Set.of();
        }
        Set<String> emails = new LinkedHashSet<>();
        for (String part : raw.split(",")) {
            String normalized = part.trim().toLowerCase();
            if (!normalized.isEmpty()) {
                emails.add(normalized);
            }
        }
        return Collections.unmodifiableSet(emails);
    }

    public Path getRootDir() { return rootDir; }
    public Path getDataDir() { return dataDir; }
    public Path getUploadDir() { return uploadDir; }
    public Path getDbPath() { return dbPath; }
    public String getJwtSecret() { return jwtSecret; }
    public String getClientOrigin() { return clientOrigin; }
    public Set<String> getAdminEmails() { return adminEmails; }

    public boolean isConfiguredAdmin(String email) {
        return email != null && adminEmails.contains(email.trim().toLowerCase());
    }
}
