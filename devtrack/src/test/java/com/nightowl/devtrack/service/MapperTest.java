package com.nightowl.devtrack.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.nightowl.devtrack.dto.ProjectRequest;
import com.nightowl.devtrack.entity.Project;
import com.nightowl.devtrack.entity.TaskStatus;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Covers the formatting helpers of both mappers, including the methods that are documented in
 * docs/MAINTAINER_NOTES.md as refactoring exercises. These tests pin the current behaviour so a
 * refactoring cannot change the output unnoticed.
 */
class MapperTest {

    private final ProjectMapper projectMapper = new ProjectMapper();
    private final TaskMapper taskMapper = new TaskMapper();

    @ParameterizedTest
    @CsvSource({
            "0, 0, Alpha: no tasks yet",
            "4, 4, Alpha: all 4 tasks completed",
            "4, 0, Alpha: 0 of 4 tasks completed",
            "4, 1, Alpha: 1 of 4 tasks completed"
    })
    void buildSummary_formatsEveryProgressCase(long total, long completed, String expected) {
        assertThat(projectMapper.buildSummary("Alpha", total, completed)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({
            "TODO, To Do",
            "IN_PROGRESS, In Progress",
            "COMPLETED, Completed",
            "BLOCKED, Blocked"
    })
    void toStatusLabel_returnsDisplayLabel(TaskStatus status, String expected) {
        assertThat(taskMapper.toStatusLabel(status)).isEqualTo(expected);
    }

    @Test
    void toStatusLabel_nullStatus_returnsUnknown() {
        assertThat(taskMapper.toStatusLabel(null)).isEqualTo("Unknown");
    }

    @Test
    void projectMapper_toEntityAndUpdateEntity_trimNames() {
        ProjectRequest request = new ProjectRequest("  Alpha ", "desc", LocalDate.of(2026, 1, 1), null);

        Project project = projectMapper.toEntity(request);
        assertThat(project.getName()).isEqualTo("Alpha");

        projectMapper.updateEntity(project, new ProjectRequest(" Beta ", "other", null, LocalDate.of(2026, 5, 5)));
        assertThat(project.getName()).isEqualTo("Beta");
        assertThat(project.getDescription()).isEqualTo("other");
        assertThat(project.getStartDate()).isNull();
        assertThat(project.getEndDate()).isEqualTo(LocalDate.of(2026, 5, 5));
    }
}
