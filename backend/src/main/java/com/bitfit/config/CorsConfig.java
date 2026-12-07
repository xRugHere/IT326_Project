package com.bitfit.config;

import java.util.Arrays;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * lets the frontend call the api from another address (the vercel site calling cloud run).
 * browsers block that unless the backend says which sites are allowed, so they're listed in
 * ALLOWED_ORIGINS (or bitfit.allowed-origins), comma separated, e.g.
 *   ALLOWED_ORIGINS=https://bitfit.vercel.app,http://localhost:5173
 * defaults to the vite dev server so local runs just work
 */
@Configuration
public class CorsConfig implements WebMvcConfigurer {

    private final String[] allowedOrigins;

    public CorsConfig(@Value("${bitfit.allowed-origins:${ALLOWED_ORIGINS:http://localhost:5173}}") String allowedOrigins) {
        this.allowedOrigins = Arrays.stream(allowedOrigins.split(","))
                .map(String::trim)
                .map(origin -> origin.endsWith("/") ? origin.substring(0, origin.length() - 1) : origin)
                .filter(origin -> !origin.isEmpty())
                .toArray(String[]::new);
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOrigins(allowedOrigins)
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                .allowedHeaders("Authorization", "Content-Type")
                .maxAge(3600); // browsers can skip the extra check request for an hour
    }
}
