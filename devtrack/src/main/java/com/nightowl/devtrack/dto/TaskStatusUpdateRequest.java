package com.nightowl.devtrack.dto;

import com.nightowl.devtrack.entity.TaskStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Payload used to change the status of a task")
public record TaskStatusUpdateRequest(

        @Schema(description = "Target status", example = "IN_PROGRESS")
        @NotNull(message = "Status is required")
        TaskStatus status) {
}
