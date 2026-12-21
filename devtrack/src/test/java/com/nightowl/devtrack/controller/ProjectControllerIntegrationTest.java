package com.nightowl.devtrack.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.nightowl.devtrack.entity.Project;
import com.nightowl.devtrack.entity.Task;
import com.nightowl.devtrack.entity.TaskPriority;
import com.nightowl.devtrack.entity.TaskStatus;
import com.nightowl.devtrack.repository.ProjectRepository;
import com.nightowl.devtrack.repository.TaskRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ProjectControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    @BeforeEach
    void cleanDatabase() {
        taskRepository.deleteAll();
        projectRepository.deleteAll();
    }

    private static String projectJson(String name, String start, String end) {
        String startJson = start == null ? "null" : "\"" + start + "\"";
        String endJson = end == null ? "null" : "\"" + end + "\"";
        return "{\"name\":\"" + name + "\",\"description\":\"desc\",\"startDate\":" + startJson
                + ",\"endDate\":" + endJson + "}";
    }

    private long createProject(String name) throws Exception {
        String body = mockMvc.perform(post("/api/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(projectJson(name, "2026-01-01", "2026-12-31")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    // ---- create --------------------------------------------------------------------------------

    @Test
    void createProject_validRequest_returns201WithLocationAndBody() throws Exception {
        mockMvc.perform(post("/api/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(projectJson("  Alpha ", "2026-01-01", "2026-12-31")))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("Alpha"))
                .andExpect(jsonPath("$.taskCount").value(0))
                .andExpect(jsonPath("$.summary").value("Alpha: no tasks yet"));

        assertThat(projectRepository.count()).isEqualTo(1);
    }

    @Test
    void createProject_blankName_returns400WithViolation() throws Exception {
        mockMvc.perform(post("/api/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(projectJson(" ", null, null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.path").value("/api/projects"))
                .andExpect(jsonPath("$.violations[0].field").value("name"));
    }

    @Test
    void createProject_malformedJson_returns400() throws Exception {
        mockMvc.perform(post("/api/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Malformed request body or invalid field value"));
    }

    @Test
    void createProject_invalidDateFormat_returns400() throws Exception {
        mockMvc.perform(post("/api/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(projectJson("Alpha", "not-a-date", null)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createProject_duplicateNameIgnoringCase_returns409() throws Exception {
        createProject("Alpha");

        mockMvc.perform(post("/api/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(projectJson("ALPHA", null, null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void createProject_endDateBeforeStartDate_returns422() throws Exception {
        mockMvc.perform(post("/api/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(projectJson("Alpha", "2026-06-01", "2026-01-01")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.status").value(422));
    }

    // ---- read ----------------------------------------------------------------------------------

    @Test
    void getAllProjects_returnsEveryProjectInIdOrder() throws Exception {
        createProject("Alpha");
        createProject("Beta");

        mockMvc.perform(get("/api/projects"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].name").value("Alpha"))
                .andExpect(jsonPath("$[1].name").value("Beta"));
    }

    @Test
    void getProject_existing_returnsProjectWithTaskStatistics() throws Exception {
        long id = createProject("Alpha");
        Project project = projectRepository.findById(id).orElseThrow();
        Task done = new Task("Done", null, TaskPriority.LOW, null, project);
        done.applyStatus(TaskStatus.COMPLETED);
        taskRepository.save(done);
        taskRepository.save(new Task("Open", null, TaskPriority.LOW, null, project));

        mockMvc.perform(get("/api/projects/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.taskCount").value(2))
                .andExpect(jsonPath("$.completedTaskCount").value(1))
                .andExpect(jsonPath("$.summary").value("Alpha: 1 of 2 tasks completed"));
    }

    @Test
    void getProject_unknownId_returns404() throws Exception {
        mockMvc.perform(get("/api/projects/{id}", 9999))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Project not found with id: 9999"))
                .andExpect(jsonPath("$.path").value("/api/projects/9999"));
    }

    @Test
    void getProject_nonNumericId_returns400() throws Exception {
        mockMvc.perform(get("/api/projects/{id}", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void getProjectTasks_returnsOnlyThatProjectsTasks() throws Exception {
        long id = createProject("Alpha");
        long otherId = createProject("Beta");
        taskRepository.save(new Task("Mine", null, TaskPriority.LOW, null, projectRepository.findById(id).orElseThrow()));
        taskRepository.save(new Task("Theirs", null, TaskPriority.LOW, null,
                projectRepository.findById(otherId).orElseThrow()));

        mockMvc.perform(get("/api/projects/{id}/tasks", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title").value("Mine"))
                .andExpect(jsonPath("$[0].projectId").value(id));
    }

    @Test
    void getProjectTasks_unknownProject_returns404() throws Exception {
        mockMvc.perform(get("/api/projects/{id}/tasks", 9999))
                .andExpect(status().isNotFound());
    }

    // ---- update --------------------------------------------------------------------------------

    @Test
    void updateProject_validRequest_returns200WithNewValues() throws Exception {
        long id = createProject("Alpha");

        mockMvc.perform(put("/api/projects/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(projectJson("Alpha Renamed", "2026-02-01", null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Alpha Renamed"))
                .andExpect(jsonPath("$.endDate").doesNotExist());

        assertThat(projectRepository.findById(id).orElseThrow().getName()).isEqualTo("Alpha Renamed");
    }

    @Test
    void updateProject_keepingOwnName_isNotADuplicate() throws Exception {
        long id = createProject("Alpha");

        mockMvc.perform(put("/api/projects/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(projectJson("alpha", null, null)))
                .andExpect(status().isOk());
    }

    @Test
    void updateProject_nameOfAnotherProject_returns409() throws Exception {
        createProject("Alpha");
        long betaId = createProject("Beta");

        mockMvc.perform(put("/api/projects/{id}", betaId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(projectJson("Alpha", null, null)))
                .andExpect(status().isConflict());
    }

    @Test
    void updateProject_unknownId_returns404() throws Exception {
        mockMvc.perform(put("/api/projects/{id}", 9999)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(projectJson("Alpha", null, null)))
                .andExpect(status().isNotFound());
    }

    @Test
    void updateProject_invalidBody_returns400() throws Exception {
        long id = createProject("Alpha");

        mockMvc.perform(put("/api/projects/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(projectJson("", null, null)))
                .andExpect(status().isBadRequest());
    }

    // ---- delete --------------------------------------------------------------------------------

    @Test
    void deleteProject_existing_returns204AndRemovesItsTasks() throws Exception {
        long id = createProject("Alpha");
        taskRepository.save(new Task("T1", null, TaskPriority.LOW, null, projectRepository.findById(id).orElseThrow()));
        taskRepository.save(new Task("T2", null, TaskPriority.LOW, null, projectRepository.findById(id).orElseThrow()));

        mockMvc.perform(delete("/api/projects/{id}", id)).andExpect(status().isNoContent());

        mockMvc.perform(get("/api/projects/{id}", id)).andExpect(status().isNotFound());
        assertThat(taskRepository.count()).isZero();
    }

    @Test
    void deleteProject_withTaskInProgress_returns422AndKeepsProject() throws Exception {
        long id = createProject("Alpha");
        Task running = new Task("Running", null, TaskPriority.HIGH, null, projectRepository.findById(id).orElseThrow());
        running.applyStatus(TaskStatus.IN_PROGRESS);
        taskRepository.save(running);

        mockMvc.perform(delete("/api/projects/{id}", id))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.status").value(422));

        assertThat(projectRepository.existsById(id)).isTrue();
    }

    @Test
    void deleteProject_unknownId_returns404() throws Exception {
        mockMvc.perform(delete("/api/projects/{id}", 9999)).andExpect(status().isNotFound());
    }

    // ---- framework-level errors use the same error shape ----------------------------------------

    @Test
    void unknownRoute_returns404InCommonErrorFormat() throws Exception {
        mockMvc.perform(get("/api/does-not-exist"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.path").value("/api/does-not-exist"));
    }

    @Test
    void unsupportedMethod_returns405InCommonErrorFormat() throws Exception {
        mockMvc.perform(patch("/api/projects"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status").value(405));
    }
}
