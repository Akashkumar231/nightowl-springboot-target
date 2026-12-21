package com.nightowl.devtrack.service;

import com.nightowl.devtrack.dto.TaskResponse;
import com.nightowl.devtrack.entity.Task;
import com.nightowl.devtrack.entity.TaskStatus;
import org.springframework.stereotype.Component;

/**
 * Converts {@link Task} entities to response DTOs.
 */
@Component
public class TaskMapper {

    public TaskResponse toResponse(Task task) {
        return new TaskResponse(
                task.getId(),
                task.getTitle(),
                task.getDescription(),
                task.getStatus(),
                toStatusLabel(task.getStatus()),
                task.getPriority(),
                task.getDueDate(),
                task.getProject().getId(),
                task.getCompletedAt(),
                task.getCreatedAt(),
                task.getUpdatedAt());
    }

    String toStatusLabel(TaskStatus status) {
        String label;
        if (status == TaskStatus.TODO) {
            label = "To Do";
        } else if (status == TaskStatus.IN_PROGRESS) {
            label = "In Progress";
        } else if (status == TaskStatus.COMPLETED) {
            label = "Completed";
        } else if (status == TaskStatus.BLOCKED) {
            label = "Blocked";
        } else {
            label = "Unknown";
        }
        return label;
    }
}
