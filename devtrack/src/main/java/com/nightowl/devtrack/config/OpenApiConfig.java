package com.nightowl.devtrack.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI devTrackOpenApi() {
        return new OpenAPI().info(new Info()
                .title("DevTrack API")
                .version("0.0.1")
                .description("REST API for managing projects and tasks. "
                        + "Target application for NightOwl AI technical debt remediation experiments."));
    }
}
