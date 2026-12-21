package com.nightowl.devtrack.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Uniform error body returned for every failed request.
 */
@Schema(description = "Error body returned for every failed request")
public record ApiErrorResponse(
        LocalDateTime timestamp,
        @Schema(description = "HTTP status code", example = "404") int status,
        @Schema(description = "HTTP reason phrase", example = "Not Found") String error,
        @Schema(description = "Human readable explanation", example = "Project not found with id: 42") String message,
        @Schema(description = "Request path", example = "/api/projects/42") String path,
        @Schema(description = "Per-field validation problems; empty when not a validation error")
        List<FieldViolation> violations) {

    @Schema(description = "A single invalid request field")
    public record FieldViolation(String field, String message) {
    }
}
