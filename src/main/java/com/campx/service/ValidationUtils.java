package com.campx.service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Shared validation and normalization helpers mirroring {@code server.js}.
 */
public final class ValidationUtils {

    public static final String EMAIL_DOMAIN = "bmsce.ac.in";
    public static final String DOMAIN_REGISTER_ERROR =
            "Access restricted. Please use your official BMSCE email address to register.";
    public static final String DOMAIN_LOGIN_ERROR =
            "Access restricted. Please use your official BMSCE email address to log in.";

    private static final Pattern EMAIL_PATTERN = Pattern.compile("^([^\\s@]+)@([^\\s@]+)$");
    private static final Pattern ISO_DATE_PATTERN = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}$");
    private static final Pattern IDEMPOTENCY_PATTERN = Pattern.compile("^[\\w-]{8,100}$");
    private static final Pattern UUID_PATTERN = Pattern.compile("^[0-9a-f-]+$", Pattern.CASE_INSENSITIVE);
    private static final DateTimeFormatter STRICT_DATE =
            DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT);

    private ValidationUtils() {
    }

    /**
     * Exact BMSCE email check: rejects subdomains ({@code bmsce.ac.in.example.com}),
     * look-alikes ({@code notbmsce.ac.in}), double {@code @}, local parts > 64 chars, and totals > 254 chars.
     */
    public static boolean isCollegeEmail(String value) {
        if (value == null) return false;
        String email = value.trim().toLowerCase();
        Matcher matcher = EMAIL_PATTERN.matcher(email);
        if (!matcher.matches()) return false;
        return matcher.group(1).length() <= 64
                && EMAIL_DOMAIN.equals(matcher.group(2))
                && email.length() <= 254;
    }

    public static String normalizeEmail(String value) {
        return value == null ? "" : value.trim().toLowerCase();
    }

    public static String normalizeAnswer(String value) {
        if (value == null) return "";
        return value.trim().toLowerCase().replaceAll("\\s+", " ");
    }

    public static String trimToEmpty(String value) {
        return value == null ? "" : value.trim();
    }

    public static String truncate(String value, int maxLength) {
        if (value == null) return "";
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }

    public static boolean isValidDate(String value) {
        if (value == null || !ISO_DATE_PATTERN.matcher(value).matches()) {
            return false;
        }
        try {
            LocalDate parsed = LocalDate.parse(value, STRICT_DATE);
            return parsed.toString().equals(value);
        } catch (DateTimeParseException ex) {
            return false;
        }
    }

    public static boolean isValidIdempotencyKey(String value) {
        return value != null && IDEMPOTENCY_PATTERN.matcher(value).matches();
    }

    public static boolean isValidPathId(String value) {
        return value != null && UUID_PATTERN.matcher(value).matches();
    }

    public static String newId() {
        return UUID.randomUUID().toString();
    }
}
