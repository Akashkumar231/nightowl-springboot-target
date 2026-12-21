package com.nightowl.devtrack.dto;

import com.nightowl.devtrack.entity.TaskPriority;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

@Schema(description = "Payload used to create or update a task")
public record TaskRequest(

        @Schema(description = "Task title, unique within its project (case-insensitive)", example = "Design invoice schema")
        @NotBlank(message = "Task title is required")
        @Size(max = 150, message = "Task title must not exceed 150 characters")
        String title,

        @Schema(description = "Free-text description")
        @Size(max = 2000, message = "Description must not exceed 2000 characters")
        String description,

        @Schema(description = "Task priority; defaults to MEDIUM when omitted", example = "HIGH")
        TaskPriority priority,

        @Schema(description = "Due date; must not be in the past when set or changed", example = "2026-12-31")
        LocalDate dueDate,

        @Schema(description = "Identifier of the owning project", example = "1")
        @NotNull(message = "Project id is required")
        Long projectId) {
}
