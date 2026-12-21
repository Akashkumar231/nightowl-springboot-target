package com.nightowl.devtrack.service;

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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Business logic for projects.
 *
 * <p>Rules: names are unique (case-insensitive), the end date may not precede the start date and a
 * project with tasks in progress cannot be deleted.</p>
 */
@Service
@Transactional(readOnly = true)
public class ProjectService {

    private static final String PROJECT = "Project";

    private final ProjectRepository projectRepository;
    private final TaskRepository taskRepository;
    private final ProjectMapper projectMapper;

    public ProjectService(ProjectRepository projectRepository, TaskRepository taskRepository,
            ProjectMapper projectMapper) {
        this.projectRepository = projectRepository;
        this.taskRepository = taskRepository;
        this.projectMapper = projectMapper;
    }

    public List<ProjectResponse> getAllProjects() {
        return projectRepository.findAllByOrderByIdAsc().stream()
                .map(this::toResponse)
                .toList();
    }

    public ProjectResponse getProject(Long id) {
        return toResponse(findProjectOrThrow(id));
    }

    @Transactional
    public ProjectResponse createProject(ProjectRequest request) {
        validateDateRange(request.startDate(), request.endDate());
        String name = request.name().trim();
        if (projectRepository.existsByNameIgnoreCase(name)) {
            throw new DuplicateResourceException("A project named '" + name + "' already exists");
        }
        Project saved = projectRepository.save(projectMapper.toEntity(request));
        return toResponse(saved);
    }

    @Transactional
    public ProjectResponse updateProject(Long id, ProjectRequest request) {
        Project project = findProjectOrThrow(id);
        validateDateRange(request.startDate(), request.endDate());
        String name = request.name().trim();
        if (projectRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new DuplicateResourceException("A project named '" + name + "' already exists");
        }
        projectMapper.updateEntity(project, request);
        return toResponse(projectRepository.save(project));
    }

    @Transactional
    public void deleteProject(Long id) {
        Project project = findProjectOrThrow(id);
        if (taskRepository.existsByProjectIdAndStatus(id, TaskStatus.IN_PROGRESS)) {
            throw new BusinessRuleViolationException(
                    "Project " + id + " cannot be deleted while it has tasks in progress");
        }
        projectRepository.delete(project);
    }

    private Project findProjectOrThrow(Long id) {
        return projectRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.forId(PROJECT, id));
    }

    private ProjectResponse toResponse(Project project) {
        long total = taskRepository.countByProjectId(project.getId());
        long completed = taskRepository.countByProjectIdAndStatus(project.getId(), TaskStatus.COMPLETED);
        return projectMapper.toResponse(project, total, completed);
    }

    void validateDateRange(LocalDate start, LocalDate end) {
        if (start != null && end != null) {
            if (end.isBefore(start) == true) {
                throw new BusinessRuleViolationException("Project end date must not be before the start date");
            } else {
                return;
            }
        }
    }
}
