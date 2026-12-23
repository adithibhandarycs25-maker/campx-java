package com.campx.config;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lightweight File I/O reader for {@code .env} files matching Node.js {@code loadEnv()} semantics.
 * Never logs keys' secret values.
 */
public final class EnvFileLoader {

    private static final Pattern LINE_PATTERN = Pattern.compile("^\\s*([A-Za-z_][A-Za-z0-9_]*)\\s*=\\s*(.*?)\\s*$");

    private EnvFileLoader() {
    }

    public static Map<String, String> load(Path envFile) {
        if (envFile == null || !Files.isRegularFile(envFile)) {
            return Map.of();
        }
        Map<String, String> values = new LinkedHashMap<>();
        try (BufferedReader reader = Files.newBufferedReader(envFile, StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                Matcher matcher = LINE_PATTERN.matcher(line);
                if (matcher.matches()) {
                    String key = matcher.group(1);
                    String rawValue = stripQuotes(matcher.group(2));
                    values.put(key, rawValue);
                }
            }
        } catch (IOException ignored) {
            // Match Node behavior: proceed with defaults/environment if .env cannot be read.
        }
        return Collections.unmodifiableMap(values);
    }

    private static String stripQuotes(String value) {
        if (value.length() >= 2) {
            char first = value.charAt(0);
            char last = value.charAt(value.length() - 1);
            if ((first == '"' && last == '"') || (first == '\'' && last == '\'')) {
                return value.substring(1, value.length() - 1);
            }
        }
        return value;
    }
}
