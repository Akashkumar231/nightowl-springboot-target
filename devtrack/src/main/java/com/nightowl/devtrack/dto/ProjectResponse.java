package com.nightowl.devtrack.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Schema(description = "A project as returned by the API")
public record ProjectResponse(
        Long id,
        String name,
        String description,
        LocalDate startDate,
        LocalDate endDate,
        @Schema(description = "Total number of tasks in the project") long taskCount,
        @Schema(description = "Number of completed tasks in the project") long completedTaskCount,
        @Schema(description = "Human readable one-line summary", example = "Billing Platform: 2 of 5 tasks completed")
        String summary,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {
}
