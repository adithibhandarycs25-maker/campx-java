package com.campx;

import com.campx.config.EnvFileLoader;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.nio.file.Path;
import java.util.Map;

/**
 * Entry point for the CampX Java Spring Boot backend.
 * Loads optional settings from the project's existing {@code .env} file
 * without overriding already-defined environment variables or exposing secret values.
 */
@SpringBootApplication
public class CampXApplication {

    public static void main(String[] args) {
        // Preload non-secret server host/port defaults from .env if not already set in the environment.
        Map<String, String> envValues = EnvFileLoader.load(Path.of(".env"));
        applySystemPropertyIfAbsent("PORT", envValues);
        applySystemPropertyIfAbsent("HOST", envValues);
        SpringApplication.run(CampXApplication.class, args);
    }

    private static void applySystemPropertyIfAbsent(String key, Map<String, String> envValues) {
        if (System.getenv(key) == null && System.getProperty(key) == null && envValues.containsKey(key)) {
            System.setProperty(key, envValues.get(key));
        }
    }
}
