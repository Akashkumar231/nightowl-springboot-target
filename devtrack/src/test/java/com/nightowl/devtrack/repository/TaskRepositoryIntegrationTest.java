package com.nightowl.devtrack.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.nightowl.devtrack.entity.Project;
import com.nightowl.devtrack.entity.Task;
import com.nightowl.devtrack.entity.TaskPriority;
import com.nightowl.devtrack.entity.TaskStatus;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * JPA mappings and derived queries against a real (in-memory H2) database.
 */
@DataJpaTest
@ActiveProfiles("test")
class TaskRepositoryIntegrationTest {

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    private Project alpha;
    private Project beta;

    @BeforeEach
    void setUp() {
        alpha = projectRepository.save(new Project("Alpha", "first", null, null));
        beta = projectRepository.save(new Project("Beta", "second", null, null));
    }

    private Task save(String title, Project project, TaskStatus status) {
        Task task = new Task(title, null, TaskPriority.MEDIUM, null, project);
        task.applyStatus(status);
        return taskRepository.saveAndFlush(task);
    }

    @Test
    void save_populatesIdAndAuditTimestamps() {
        Task saved = save("One", alpha, TaskStatus.TODO);

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getUpdatedAt()).isNotNull();
        assertThat(saved.getCompletedAt()).isNull();
    }

    @Test
    void findByProjectId_returnsOnlyThatProjectsTasksInIdOrder() {
        save("A1", alpha, TaskStatus.TODO);
        save("B1", beta, TaskStatus.TODO);
        save("A2", alpha, TaskStatus.BLOCKED);

        List<Task> tasks = taskRepository.findByProjectIdOrderByIdAsc(alpha.getId());

        assertThat(tasks).extracting(Task::getTitle).containsExactly("A1", "A2");
    }

    @Test
    void findByStatus_filtersAcrossProjects() {
        save("A1", alpha, TaskStatus.TODO);
        save("B1", beta, TaskStatus.IN_PROGRESS);
        save("A2", alpha, TaskStatus.IN_PROGRESS);

        assertThat(taskRepository.findByStatusOrderByIdAsc(TaskStatus.IN_PROGRESS))
                .extracting(Task::getTitle).containsExactly("B1", "A2");
    }

    @Test
    void countQueries_countPerProjectAndStatus() {
        save("A1", alpha, TaskStatus.TODO);
        save("A2", alpha, TaskStatus.COMPLETED);
        save("A3", alpha, TaskStatus.COMPLETED);
        save("B1", beta, TaskStatus.COMPLETED);

        assertThat(taskRepository.countByProjectId(alpha.getId())).isEqualTo(3);
        assertThat(taskRepository.countByProjectIdAndStatus(alpha.getId(), TaskStatus.COMPLETED)).isEqualTo(2);
        assertThat(taskRepository.existsByProjectIdAndStatus(beta.getId(), TaskStatus.IN_PROGRESS)).isFalse();
        assertThat(taskRepository.existsByProjectIdAndStatus(beta.getId(), TaskStatus.COMPLETED)).isTrue();
    }

    @Test
    void titleExistenceChecks_ignoreCaseAndScopeToProject() {
        Task existing = save("Write Docs", alpha, TaskStatus.TODO);

        assertThat(taskRepository.existsByProjectIdAndTitleIgnoreCase(alpha.getId(), "write docs")).isTrue();
        assertThat(taskRepository.existsByProjectIdAndTitleIgnoreCase(beta.getId(), "write docs")).isFalse();
        assertThat(taskRepository.existsByProjectIdAndTitleIgnoreCaseAndIdNot(
                alpha.getId(), "write docs", existing.getId())).isFalse();
        assertThat(taskRepository.existsByProjectIdAndTitleIgnoreCaseAndIdNot(
                alpha.getId(), "write docs", existing.getId() + 1)).isTrue();
    }

    @Test
    void projectNameChecks_ignoreCase() {
        assertThat(projectRepository.existsByNameIgnoreCase("ALPHA")).isTrue();
        assertThat(projectRepository.existsByNameIgnoreCaseAndIdNot("ALPHA", alpha.getId())).isFalse();
        assertThat(projectRepository.existsByNameIgnoreCaseAndIdNot("ALPHA", beta.getId())).isTrue();
        assertThat(projectRepository.findAllByOrderByIdAsc()).extracting(Project::getName)
                .containsExactly("Alpha", "Beta");
    }

    @Test
    void deletingProject_cascadesToItsTasks() {
        Project gamma = new Project("Gamma", null, null, null);
        gamma.getTasks().add(new Task("G1", null, TaskPriority.LOW, null, gamma));
        gamma.getTasks().add(new Task("G2", null, TaskPriority.LOW, null, gamma));
        projectRepository.saveAndFlush(gamma);
        assertThat(taskRepository.countByProjectId(gamma.getId())).isEqualTo(2);

        projectRepository.delete(gamma);
        projectRepository.flush();

        assertThat(taskRepository.countByProjectId(gamma.getId())).isZero();
    }
}
