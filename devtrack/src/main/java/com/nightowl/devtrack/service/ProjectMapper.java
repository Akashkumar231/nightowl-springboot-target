package com.nightowl.devtrack.service;

import com.nightowl.devtrack.dto.ProjectRequest;
import com.nightowl.devtrack.dto.ProjectResponse;
import com.nightowl.devtrack.entity.Project;
import org.springframework.stereotype.Component;

/**
 * Converts between {@link Project} entities and their DTOs.
 */
@Component
public class ProjectMapper {

    public Project toEntity(ProjectRequest request) {
        return new Project(request.name().trim(), request.description(), request.startDate(), request.endDate());
    }

    public void updateEntity(Project project, ProjectRequest request) {
        project.setName(request.name().trim());
        project.setDescription(request.description());
        project.setStartDate(request.startDate());
        project.setEndDate(request.endDate());
    }

    public ProjectResponse toResponse(Project project, long taskCount, long completedTaskCount) {
        return new ProjectResponse(
                project.getId(),
                project.getName(),
                project.getDescription(),
                project.getStartDate(),
                project.getEndDate(),
                taskCount,
                completedTaskCount,
                buildSummary(project.getName(), taskCount, completedTaskCount),
                project.getCreatedAt(),
                project.getUpdatedAt());
    }

    String buildSummary(String name, long total, long completed) {
        if (total == 0) {
            return name + ": no tasks yet";
        } else {
            if (completed == total) {
                return name + ": all " + total + " tasks completed";
            } else if (completed == 0) {
                return name + ": " + completed + " of " + total + " tasks completed";
            } else {
                return name + ": " + completed + " of " + total + " tasks completed";
            }
        }
    }
}
