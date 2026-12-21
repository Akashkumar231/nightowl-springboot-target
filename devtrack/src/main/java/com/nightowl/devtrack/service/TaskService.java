package com.nightowl.devtrack.service;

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
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Business logic for tasks.
 *
 * <p>Rules: titles are unique within a project (case-insensitive), due dates may not be set in the
 * past and status changes must follow {@link TaskStatus#allowedTransitions()}.</p>
 */
@Service
@Transactional(readOnly = true)
public class TaskService {

    private final TaskRepository taskRepository;
    private final ProjectRepository projectRepository;
    private final TaskMapper taskMapper;
    private final Clock clock;

    public TaskService(TaskRepository taskRepository, ProjectRepository projectRepository,
            TaskMapper taskMapper, Clock clock) {
        this.taskRepository = taskRepository;
        this.projectRepository = projectRepository;
        this.taskMapper = taskMapper;
        this.clock = clock;
    }

    public List<TaskResponse> getAllTasks(TaskStatus status) {
        List<Task> tasks = status == null
                ? taskRepository.findAllByOrderByIdAsc()
                : taskRepository.findByStatusOrderByIdAsc(status);
        return tasks.stream().map(taskMapper::toResponse).toList();
    }

    public TaskResponse getTask(Long id) {
        Task task = taskRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with id: " + id));
        return taskMapper.toResponse(task);
    }

    public List<TaskResponse> getTasksByProject(Long projectId) {
        if (!projectRepository.existsById(projectId)) {
            throw ResourceNotFoundException.forId("Project", projectId);
        }
        return taskRepository.findByProjectIdOrderByIdAsc(projectId).stream()
                .map(taskMapper::toResponse)
                .toList();
    }

    @Transactional
    public TaskResponse createTask(TaskRequest request) {
        Project project = findProjectOrThrow(request.projectId());
        validateDueDate(request.dueDate(), null);
        String title = request.title().trim();
        if (taskRepository.existsByProjectIdAndTitleIgnoreCase(project.getId(), title)) {
            throw new DuplicateResourceException(duplicateTitleMessage(title, project));
        }
        TaskPriority priority = request.priority() == null ? TaskPriority.MEDIUM : request.priority();
        Task task = new Task(title, request.description(), priority, request.dueDate(), project);
        return taskMapper.toResponse(taskRepository.save(task));
    }

    @Transactional
    public TaskResponse updateTask(Long id, TaskRequest request) {
        Task task = taskRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with id: " + id));
        Project project = task.getProject().getId().equals(request.projectId())
                ? task.getProject()
                : findProjectOrThrow(request.projectId());
        validateDueDate(request.dueDate(), task.getDueDate());
        String title = request.title().trim();
        if (taskRepository.existsByProjectIdAndTitleIgnoreCaseAndIdNot(project.getId(), title, id)) {
            throw new DuplicateResourceException(duplicateTitleMessage(title, project));
        }
        task.setTitle(title);
        task.setDescription(request.description());
        if (request.priority() != null) {
            task.setPriority(request.priority());
        }
        task.setDueDate(request.dueDate());
        task.setProject(project);
        return taskMapper.toResponse(taskRepository.save(task));
    }

    @Transactional
    public TaskResponse updateTaskStatus(Long id, TaskStatus targetStatus) {
        Task task = taskRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with id: " + id));
        TaskStatus current = task.getStatus();
        if (!current.canTransitionTo(targetStatus)) {
            throw new InvalidTaskStatusTransitionException(current, targetStatus);
        }
        task.applyStatus(targetStatus);
        return taskMapper.toResponse(taskRepository.save(task));
    }

    @Transactional
    public void deleteTask(Long id) {
        Task task = taskRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with id: " + id));
        taskRepository.delete(task);
    }

    private Project findProjectOrThrow(Long projectId) {
        return projectRepository.findById(projectId)
                .orElseThrow(() -> ResourceNotFoundException.forId("Project", projectId));
    }

    private String duplicateTitleMessage(String title, Project project) {
        return "A task titled '" + title + "' already exists in project " + project.getId();
    }

    /**
     * A due date may be kept as-is when it is already in the past (so overdue tasks stay editable),
     * but newly chosen due dates must not be in the past.
     */
    private void validateDueDate(LocalDate dueDate, LocalDate existingDueDate) {
        if (dueDate == null || dueDate.equals(existingDueDate)) {
            return;
        }
        if (dueDate.isBefore(LocalDate.now(clock))) {
            throw new BusinessRuleViolationException("Due date must not be in the past");
        }
    }
}
