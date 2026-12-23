package com.campx.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Configures CORS to match Node.js behavior: enabled only when {@code CLIENT_ORIGIN} is set.
 */
@Configuration
public class CorsConfig implements WebMvcConfigurer {

    private final AppProperties properties;

    public CorsConfig(AppProperties properties) {
        this.properties = properties;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        String origin = properties.getClientOrigin();
        if (origin != null && !origin.isBlank()) {
            registry.addMapping("/**")
                    .allowedOrigins(origin)
                    .allowedMethods("GET", "POST", "PATCH", "DELETE", "OPTIONS")
                    .allowedHeaders("Authorization", "Content-Type")
                    .maxAge(3600);
        }
    }
}
