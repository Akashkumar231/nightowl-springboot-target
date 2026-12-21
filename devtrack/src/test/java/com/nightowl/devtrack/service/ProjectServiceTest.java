package com.nightowl.devtrack.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nightowl.devtrack.dto.ProjectRequest;
import com.nightowl.devtrack.dto.ProjectResponse;
import com.nightowl.devtrack.entity.Project;
import com.nightowl.devtrack.entity.TaskStatus;
import com.nightowl.devtrack.exception.BusinessRuleViolationException;
import com.nightowl.devtrack.exception.DuplicateResourceException;
import com.nightowl.devtrack.exception.ResourceNotFoundException;
import com.nightowl.devtrack.repository.ProjectRepository;
import com.nightowl.devtrack.repository.TaskRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class ProjectServiceTest {

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private TaskRepository taskRepository;

    private ProjectService projectService;

    @BeforeEach
    void setUp() {
        projectService = new ProjectService(projectRepository, taskRepository, new ProjectMapper());
    }

    private static Project projectWithId(Long id, String name) {
        Project project = new Project(name, "description", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31));
        ReflectionTestUtils.setField(project, "id", id);
        return project;
    }

    private static ProjectRequest request(String name, LocalDate start, LocalDate end) {
        return new ProjectRequest(name, "description", start, end);
    }

    @Test
    void getAllProjects_returnsProjectsWithTaskCounts() {
        Project alpha = projectWithId(1L, "Alpha");
        when(projectRepository.findAllByOrderByIdAsc()).thenReturn(List.of(alpha));
        when(taskRepository.countByProjectId(1L)).thenReturn(3L);
        when(taskRepository.countByProjectIdAndStatus(1L, TaskStatus.COMPLETED)).thenReturn(1L);

        List<ProjectResponse> result = projectService.getAllProjects();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).name()).isEqualTo("Alpha");
        assertThat(result.get(0).taskCount()).isEqualTo(3);
        assertThat(result.get(0).completedTaskCount()).isEqualTo(1);
        assertThat(result.get(0).summary()).isEqualTo("Alpha: 1 of 3 tasks completed");
    }

    @Test
    void getProject_existingId_returnsProject() {
        when(projectRepository.findById(1L)).thenReturn(Optional.of(projectWithId(1L, "Alpha")));

        ProjectResponse response = projectService.getProject(1L);

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.summary()).isEqualTo("Alpha: no tasks yet");
    }

    @Test
    void getProject_unknownId_throwsNotFound() {
        when(projectRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> projectService.getProject(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Project not found with id: 99");
    }

    @Test
    void createProject_validRequest_savesTrimmedName() {
        when(projectRepository.existsByNameIgnoreCase("Alpha")).thenReturn(false);
        when(projectRepository.save(any(Project.class))).thenAnswer(invocation -> {
            Project saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 5L);
            return saved;
        });

        ProjectResponse response = projectService.createProject(
                request("  Alpha  ", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 6, 1)));

        assertThat(response.id()).isEqualTo(5L);
        assertThat(response.name()).isEqualTo("Alpha");
        verify(projectRepository).save(any(Project.class));
    }

    @Test
    void createProject_duplicateName_throwsDuplicateAndDoesNotSave() {
        when(projectRepository.existsByNameIgnoreCase("Alpha")).thenReturn(true);

        assertThatThrownBy(() -> projectService.createProject(request("Alpha", null, null)))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("Alpha");
        verify(projectRepository, never()).save(any(Project.class));
    }

    @Test
    void createProject_endDateBeforeStartDate_throwsBusinessRuleViolation() {
        ProjectRequest invalid = request("Alpha", LocalDate.of(2026, 6, 1), LocalDate.of(2026, 1, 1));

        assertThatThrownBy(() -> projectService.createProject(invalid))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessageContaining("end date");
        verify(projectRepository, never()).save(any(Project.class));
    }

    @Test
    void updateProject_validRequest_updatesFields() {
        Project existing = projectWithId(1L, "Alpha");
        when(projectRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(projectRepository.existsByNameIgnoreCaseAndIdNot("Beta", 1L)).thenReturn(false);
        when(projectRepository.save(existing)).thenReturn(existing);

        ProjectResponse response = projectService.updateProject(1L,
                new ProjectRequest(" Beta ", "new description", null, null));

        assertThat(response.name()).isEqualTo("Beta");
        assertThat(response.description()).isEqualTo("new description");
        assertThat(existing.getStartDate()).isNull();
    }

    @Test
    void updateProject_nameUsedByAnotherProject_throwsDuplicate() {
        when(projectRepository.findById(1L)).thenReturn(Optional.of(projectWithId(1L, "Alpha")));
        when(projectRepository.existsByNameIgnoreCaseAndIdNot("Beta", 1L)).thenReturn(true);

        assertThatThrownBy(() -> projectService.updateProject(1L, request("Beta", null, null)))
                .isInstanceOf(DuplicateResourceException.class);
        verify(projectRepository, never()).save(any(Project.class));
    }

    @Test
    void updateProject_unknownId_throwsNotFound() {
        when(projectRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> projectService.updateProject(99L, request("Beta", null, null)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void deleteProject_withoutTasksInProgress_deletesProject() {
        Project existing = projectWithId(1L, "Alpha");
        when(projectRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(taskRepository.existsByProjectIdAndStatus(1L, TaskStatus.IN_PROGRESS)).thenReturn(false);

        projectService.deleteProject(1L);

        verify(projectRepository).delete(existing);
    }

    @Test
    void deleteProject_withTasksInProgress_throwsBusinessRuleViolation() {
        when(projectRepository.findById(1L)).thenReturn(Optional.of(projectWithId(1L, "Alpha")));
        when(taskRepository.existsByProjectIdAndStatus(1L, TaskStatus.IN_PROGRESS)).thenReturn(true);

        assertThatThrownBy(() -> projectService.deleteProject(1L))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessageContaining("in progress");
        verify(projectRepository, never()).delete(any(Project.class));
    }

    @Test
    void deleteProject_unknownId_throwsNotFound() {
        when(projectRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> projectService.deleteProject(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void validateDateRange_acceptsMissingOrOrderedDates() {
        LocalDate start = LocalDate.of(2026, 1, 1);

        assertThatCode(() -> {
            projectService.validateDateRange(null, null);
            projectService.validateDateRange(start, null);
            projectService.validateDateRange(null, start);
            projectService.validateDateRange(start, start);
            projectService.validateDateRange(start, start.plusDays(1));
        }).doesNotThrowAnyException();
    }
}
