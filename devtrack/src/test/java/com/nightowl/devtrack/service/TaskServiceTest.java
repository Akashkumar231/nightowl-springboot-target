package com.nightowl.devtrack.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nightowl.devtrack.dto.TaskRequest;
import com.nightowl.devtrack.dto.TaskResponse;
import com.nightowl.devtrack.entity.Project;
import com.nightowl.devtrack.entity.Task;
import com.nightowl.devtrack.entity.TaskPriority;
import com.nightowl.devtrack.entity.TaskStatus;
import com.nightowl.devtrack.exception.BusinessRuleViolationException;
import com.nightowl.devtrack.exception.DuplicateResourceException;
import com.nightowl.devtrack.exception.InvalidTaskStatusTransitionException;
import com.nightowl.devtrack.exception.ResourceNotFoundException;
import com.nightowl.devtrack.repository.ProjectRepository;
import com.nightowl.devtrack.repository.TaskRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class TaskServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 6, 15);

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private ProjectRepository projectRepository;

    private TaskService taskService;

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(Instant.parse("2026-06-15T10:00:00Z"), ZoneOffset.UTC);
        taskService = new TaskService(taskRepository, projectRepository, new TaskMapper(), fixedClock);
    }

    private static Project project(Long id) {
        Project project = new Project("Project " + id, null, null, null);
        ReflectionTestUtils.setField(project, "id", id);
        return project;
    }

    private static Task task(Long id, String title, Project project) {
        Task task = new Task(title, "description", TaskPriority.MEDIUM, null, project);
        ReflectionTestUtils.setField(task, "id", id);
        return task;
    }

    private static TaskRequest request(String title, TaskPriority priority, LocalDate dueDate, Long projectId) {
        return new TaskRequest(title, "description", priority, dueDate, projectId);
    }

    // ---- queries -------------------------------------------------------------------------------

    @Test
    void getAllTasks_withoutFilter_returnsEveryTask() {
        Project project = project(1L);
        when(taskRepository.findAllByOrderByIdAsc()).thenReturn(List.of(task(1L, "A", project), task(2L, "B", project)));

        assertThat(taskService.getAllTasks(null)).extracting(TaskResponse::title).containsExactly("A", "B");
    }

    @Test
    void getAllTasks_withStatusFilter_queriesByStatus() {
        Project project = project(1L);
        when(taskRepository.findByStatusOrderByIdAsc(TaskStatus.TODO)).thenReturn(List.of(task(1L, "A", project)));

        assertThat(taskService.getAllTasks(TaskStatus.TODO)).hasSize(1);
        verify(taskRepository, never()).findAllByOrderByIdAsc();
    }

    @Test
    void getTask_existingId_returnsTaskWithProjectIdAndLabel() {
        when(taskRepository.findById(7L)).thenReturn(Optional.of(task(7L, "A", project(3L))));

        TaskResponse response = taskService.getTask(7L);

        assertThat(response.projectId()).isEqualTo(3L);
        assertThat(response.status()).isEqualTo(TaskStatus.TODO);
        assertThat(response.statusLabel()).isEqualTo("To Do");
    }

    @Test
    void getTask_unknownId_throwsNotFound() {
        when(taskRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> taskService.getTask(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Task not found with id: 99");
    }

    @Test
    void getTasksByProject_existingProject_returnsItsTasks() {
        Project project = project(1L);
        when(projectRepository.existsById(1L)).thenReturn(true);
        when(taskRepository.findByProjectIdOrderByIdAsc(1L)).thenReturn(List.of(task(1L, "A", project)));

        assertThat(taskService.getTasksByProject(1L)).hasSize(1);
    }

    @Test
    void getTasksByProject_unknownProject_throwsNotFound() {
        when(projectRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> taskService.getTasksByProject(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Project not found with id: 99");
    }

    // ---- create --------------------------------------------------------------------------------

    @Test
    void createTask_withoutPriority_defaultsToMediumAndTodo() {
        Project project = project(1L);
        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
        when(taskRepository.existsByProjectIdAndTitleIgnoreCase(1L, "Write docs")).thenReturn(false);
        when(taskRepository.save(any(Task.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TaskResponse response = taskService.createTask(request("  Write docs ", null, TODAY, 1L));

        assertThat(response.title()).isEqualTo("Write docs");
        assertThat(response.priority()).isEqualTo(TaskPriority.MEDIUM);
        assertThat(response.status()).isEqualTo(TaskStatus.TODO);
        assertThat(response.dueDate()).isEqualTo(TODAY);
    }

    @Test
    void createTask_withPriority_keepsRequestedPriority() {
        when(projectRepository.findById(1L)).thenReturn(Optional.of(project(1L)));
        when(taskRepository.save(any(Task.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TaskResponse response = taskService.createTask(request("Urgent fix", TaskPriority.CRITICAL, null, 1L));

        assertThat(response.priority()).isEqualTo(TaskPriority.CRITICAL);
    }

    @Test
    void createTask_unknownProject_throwsNotFound() {
        when(projectRepository.findById(5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> taskService.createTask(request("A", null, null, 5L)))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Project not found with id: 5");
    }

    @Test
    void createTask_duplicateTitleInProject_throwsDuplicate() {
        when(projectRepository.findById(1L)).thenReturn(Optional.of(project(1L)));
        when(taskRepository.existsByProjectIdAndTitleIgnoreCase(1L, "A")).thenReturn(true);

        assertThatThrownBy(() -> taskService.createTask(request("A", null, null, 1L)))
                .isInstanceOf(DuplicateResourceException.class);
        verify(taskRepository, never()).save(any(Task.class));
    }

    @Test
    void createTask_dueDateInThePast_throwsBusinessRuleViolation() {
        when(projectRepository.findById(1L)).thenReturn(Optional.of(project(1L)));

        assertThatThrownBy(() -> taskService.createTask(request("A", null, TODAY.minusDays(1), 1L)))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("Due date must not be in the past");
        verify(taskRepository, never()).save(any(Task.class));
    }

    // ---- update --------------------------------------------------------------------------------

    @Test
    void updateTask_sameProject_updatesFields() {
        Project project = project(1L);
        Task existing = task(10L, "Old", project);
        when(taskRepository.findById(10L)).thenReturn(Optional.of(existing));
        when(taskRepository.existsByProjectIdAndTitleIgnoreCaseAndIdNot(1L, "New", 10L)).thenReturn(false);
        when(taskRepository.save(existing)).thenReturn(existing);

        TaskResponse response = taskService.updateTask(10L,
                request("New", TaskPriority.HIGH, TODAY.plusDays(3), 1L));

        assertThat(response.title()).isEqualTo("New");
        assertThat(response.priority()).isEqualTo(TaskPriority.HIGH);
        assertThat(response.dueDate()).isEqualTo(TODAY.plusDays(3));
        verify(projectRepository, never()).findById(any(Long.class));
    }

    @Test
    void updateTask_withoutPriority_keepsExistingPriority() {
        Task existing = task(10L, "Old", project(1L));
        when(taskRepository.findById(10L)).thenReturn(Optional.of(existing));
        when(taskRepository.save(existing)).thenReturn(existing);

        TaskResponse response = taskService.updateTask(10L, request("Old", null, null, 1L));

        assertThat(response.priority()).isEqualTo(TaskPriority.MEDIUM);
    }

    @Test
    void updateTask_keepingAlreadyPastDueDate_isAllowed() {
        LocalDate pastDue = TODAY.minusDays(10);
        Task existing = task(10L, "Old", project(1L));
        existing.setDueDate(pastDue);
        when(taskRepository.findById(10L)).thenReturn(Optional.of(existing));
        when(taskRepository.save(existing)).thenReturn(existing);

        TaskResponse response = taskService.updateTask(10L, request("Renamed", null, pastDue, 1L));

        assertThat(response.dueDate()).isEqualTo(pastDue);
    }

    @Test
    void updateTask_changingToPastDueDate_throwsBusinessRuleViolation() {
        Task existing = task(10L, "Old", project(1L));
        when(taskRepository.findById(10L)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> taskService.updateTask(10L, request("Old", null, TODAY.minusDays(1), 1L)))
                .isInstanceOf(BusinessRuleViolationException.class);
    }

    @Test
    void updateTask_otherProject_movesTaskToThatProject() {
        Task existing = task(10L, "Old", project(1L));
        Project target = project(2L);
        when(taskRepository.findById(10L)).thenReturn(Optional.of(existing));
        when(projectRepository.findById(2L)).thenReturn(Optional.of(target));
        when(taskRepository.save(existing)).thenReturn(existing);

        TaskResponse response = taskService.updateTask(10L, request("Old", null, null, 2L));

        assertThat(response.projectId()).isEqualTo(2L);
    }

    @Test
    void updateTask_titleUsedByAnotherTask_throwsDuplicate() {
        Task existing = task(10L, "Old", project(1L));
        when(taskRepository.findById(10L)).thenReturn(Optional.of(existing));
        when(taskRepository.existsByProjectIdAndTitleIgnoreCaseAndIdNot(1L, "Taken", 10L)).thenReturn(true);

        assertThatThrownBy(() -> taskService.updateTask(10L, request("Taken", null, null, 1L)))
                .isInstanceOf(DuplicateResourceException.class);
        verify(taskRepository, never()).save(any(Task.class));
    }

    @Test
    void updateTask_unknownTask_throwsNotFound() {
        when(taskRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> taskService.updateTask(99L, request("A", null, null, 1L)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // ---- status --------------------------------------------------------------------------------

    @Test
    void updateTaskStatus_validTransition_changesStatus() {
        Task existing = task(10L, "A", project(1L));
        when(taskRepository.findById(10L)).thenReturn(Optional.of(existing));
        when(taskRepository.save(existing)).thenReturn(existing);

        TaskResponse response = taskService.updateTaskStatus(10L, TaskStatus.IN_PROGRESS);

        assertThat(response.status()).isEqualTo(TaskStatus.IN_PROGRESS);
        assertThat(response.statusLabel()).isEqualTo("In Progress");
        assertThat(response.completedAt()).isNull();
    }

    @Test
    void updateTaskStatus_toCompleted_setsCompletedAtAndReopenClearsIt() {
        Task existing = task(10L, "A", project(1L));
        existing.applyStatus(TaskStatus.IN_PROGRESS);
        when(taskRepository.findById(10L)).thenReturn(Optional.of(existing));
        when(taskRepository.save(existing)).thenReturn(existing);

        TaskResponse completed = taskService.updateTaskStatus(10L, TaskStatus.COMPLETED);
        assertThat(completed.completedAt()).isNotNull();

        TaskResponse reopened = taskService.updateTaskStatus(10L, TaskStatus.IN_PROGRESS);
        assertThat(reopened.completedAt()).isNull();
    }

    @Test
    void updateTaskStatus_invalidTransition_throwsAndDoesNotSave() {
        Task existing = task(10L, "A", project(1L));
        when(taskRepository.findById(10L)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> taskService.updateTaskStatus(10L, TaskStatus.COMPLETED))
                .isInstanceOf(InvalidTaskStatusTransitionException.class)
                .hasMessageContaining("TODO")
                .hasMessageContaining("COMPLETED");
        verify(taskRepository, never()).save(any(Task.class));
    }

    @Test
    void updateTaskStatus_unknownTask_throwsNotFound() {
        when(taskRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> taskService.updateTaskStatus(99L, TaskStatus.IN_PROGRESS))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // ---- delete --------------------------------------------------------------------------------

    @Test
    void deleteTask_existingTask_deletesIt() {
        Task existing = task(10L, "A", project(1L));
        when(taskRepository.findById(10L)).thenReturn(Optional.of(existing));

        taskService.deleteTask(10L);

        verify(taskRepository).delete(existing);
    }

    @Test
    void deleteTask_unknownTask_throwsNotFound() {
        when(taskRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> taskService.deleteTask(99L)).isInstanceOf(ResourceNotFoundException.class);
        verify(taskRepository, never()).delete(any(Task.class));
    }
}
