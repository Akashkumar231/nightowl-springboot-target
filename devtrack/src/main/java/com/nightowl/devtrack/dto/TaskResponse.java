package com.nightowl.devtrack.dto;

import com.nightowl.devtrack.entity.TaskPriority;
import com.nightowl.devtrack.entity.TaskStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Schema(description = "A task as returned by the API")
public record TaskResponse(
        Long id,
        String title,
        String description,
        TaskStatus status,
        @Schema(description = "Display label for the status", example = "In Progress") String statusLabel,
        TaskPriority priority,
        LocalDate dueDate,
        Long projectId,
        LocalDateTime completedAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {
}
