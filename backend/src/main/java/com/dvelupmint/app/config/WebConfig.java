package com.dvelupmint.app.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.*;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        // Restrict CORS to specific API paths that truly need cross-origin access
        registry.addMapping("/api/**")
                .allowedOrigins("http://localhost:3000")
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                // Limit headers instead of using a wildcard to reduce exposure surface
                .allowedHeaders("Content-Type", "Authorization")
                .allowCredentials(true);
    }
}
