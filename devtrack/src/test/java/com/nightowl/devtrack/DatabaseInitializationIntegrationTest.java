package com.nightowl.devtrack;

import static org.assertj.core.api.Assertions.assertThat;

import com.nightowl.devtrack.entity.Project;
import com.nightowl.devtrack.entity.Task;
import com.nightowl.devtrack.entity.TaskStatus;
import com.nightowl.devtrack.repository.ProjectRepository;
import com.nightowl.devtrack.repository.TaskRepository;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.transaction.annotation.Transactional;

/**
 * Starts the application with its default (non-test) configuration and checks that the H2 database
 * was created from the entities and populated by data.sql.
 */
@SpringBootTest
class DatabaseInitializationIntegrationTest {

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private Environment environment;

    @Test
    void dataSource_isInMemoryH2() throws Exception {
        try (var connection = dataSource.getConnection()) {
            assertThat(connection.getMetaData().getURL()).startsWith("jdbc:h2:mem:devtrack");
            assertThat(connection.getMetaData().getDatabaseProductName()).isEqualTo("H2");
        }
    }

    @Test
    void h2Console_isEnabledForLocalDevelopment() {
        assertThat(environment.getProperty("spring.h2.console.enabled")).isEqualTo("true");
        assertThat(environment.getProperty("spring.h2.console.path")).isEqualTo("/h2-console");
    }

    @Test
    void sampleData_isLoadedOnStartup() {
        assertThat(projectRepository.findAllByOrderByIdAsc()).extracting(Project::getName)
                .containsExactly("Billing Platform", "Mobile App");
        assertThat(taskRepository.count()).isEqualTo(3);
        assertThat(taskRepository.findByStatusOrderByIdAsc(TaskStatus.IN_PROGRESS))
                .extracting(Task::getTitle).containsExactly("Integrate payment gateway");
    }

    @Test
    @Transactional(readOnly = true)
    void sampleData_isLinkedThroughTheProjectRelationship() {
        Project billing = projectRepository.findAllByOrderByIdAsc().get(0);

        assertThat(billing.getTasks()).extracting(Task::getTitle)
                .containsExactlyInAnyOrder("Design invoice schema", "Integrate payment gateway");
        assertThat(billing.getCreatedAt()).isNotNull();
    }
}
