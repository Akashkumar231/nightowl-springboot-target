package com.nightowl.devtrack.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

@Schema(description = "Payload used to create or update a project")
public record ProjectRequest(

        @Schema(description = "Unique project name (case-insensitive)", example = "Billing Platform")
        @NotBlank(message = "Project name is required")
        @Size(max = 100, message = "Project name must not exceed 100 characters")
        String name,

        @Schema(description = "Free-text description", example = "Invoice generation and payment reconciliation")
        @Size(max = 1000, message = "Description must not exceed 1000 characters")
        String description,

        @Schema(description = "Planned start date", example = "2026-01-15")
        LocalDate startDate,

        @Schema(description = "Planned end date; must not be before the start date", example = "2026-06-30")
        LocalDate endDate) {
}
