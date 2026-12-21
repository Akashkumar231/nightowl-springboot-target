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
import com.nightowl.devtrack.entity.TaskStatus;
import com.nightowl.devtrack.repository.ProjectRepository;
import com.nightowl.devtrack.repository.TaskRepository;
import java.time.LocalDate;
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
class TaskControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    private long projectId;

    @BeforeEach
    void cleanDatabaseAndCreateProject() {
        taskRepository.deleteAll();
        projectRepository.deleteAll();
        projectId = projectRepository.save(new Project("Alpha", "desc", null, null)).getId();
    }

    private static String taskJson(String title, String priority, String dueDate, Long projectId) {
        return "{\"title\":" + quote(title) + ",\"description\":\"desc\",\"priority\":" + quote(priority)
                + ",\"dueDate\":" + quote(dueDate) + ",\"projectId\":" + projectId + "}";
    }

    private static String quote(String value) {
        return value == null ? "null" : "\"" + value + "\"";
    }

    private long createTask(String title) throws Exception {
        String body = mockMvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(taskJson(title, "HIGH", null, projectId)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private void changeStatus(long taskId, String status) throws Exception {
        mockMvc.perform(patch("/api/tasks/{id}/status", taskId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"" + status + "\"}"))
                .andExpect(status().isOk());
    }

    // ---- create --------------------------------------------------------------------------------

    @Test
    void createTask_validRequest_returns201WithDefaults() throws Exception {
        mockMvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(taskJson("  Write docs ", null, LocalDate.now().plusDays(5).toString(), projectId)))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.title").value("Write docs"))
                .andExpect(jsonPath("$.status").value("TODO"))
                .andExpect(jsonPath("$.statusLabel").value("To Do"))
                .andExpect(jsonPath("$.priority").value("MEDIUM"))
                .andExpect(jsonPath("$.projectId").value(projectId))
                .andExpect(jsonPath("$.completedAt").doesNotExist());

        assertThat(taskRepository.count()).isEqualTo(1);
    }

    @Test
    void createTask_missingTitleAndProject_returns400ListingBothFields() throws Exception {
        mockMvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.violations", hasSize(2)))
                .andExpect(jsonPath("$.violations[?(@.field=='title')]").exists())
                .andExpect(jsonPath("$.violations[?(@.field=='projectId')]").exists());
    }

    @Test
    void createTask_unknownPriority_returns400() throws Exception {
        mockMvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(taskJson("A", "URGENT", null, projectId)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createTask_unknownProject_returns404() throws Exception {
        mockMvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(taskJson("A", null, null, 9999L)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Project not found with id: 9999"));
    }

    @Test
    void createTask_duplicateTitleInSameProject_returns409() throws Exception {
        createTask("Write docs");

        mockMvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(taskJson("WRITE DOCS", null, null, projectId)))
                .andExpect(status().isConflict());
    }

    @Test
    void createTask_sameTitleInDifferentProject_isAllowed() throws Exception {
        createTask("Write docs");
        long otherProject = projectRepository.save(new Project("Beta", null, null, null)).getId();

        mockMvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(taskJson("Write docs", null, null, otherProject)))
                .andExpect(status().isCreated());
    }

    @Test
    void createTask_dueDateInThePast_returns422() throws Exception {
        mockMvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(taskJson("A", null, "2000-01-01", projectId)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value("Due date must not be in the past"));
    }

    // ---- read ----------------------------------------------------------------------------------

    @Test
    void getAllTasks_returnsEveryTask() throws Exception {
        createTask("One");
        createTask("Two");

        mockMvc.perform(get("/api/tasks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].title").value("One"));
    }

    @Test
    void getAllTasks_withStatusFilter_returnsMatchingTasksOnly() throws Exception {
        long first = createTask("One");
        createTask("Two");
        changeStatus(first, "IN_PROGRESS");

        mockMvc.perform(get("/api/tasks").param("status", "IN_PROGRESS"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title").value("One"));
    }

    @Test
    void getAllTasks_withUnknownStatusFilter_returns400() throws Exception {
        mockMvc.perform(get("/api/tasks").param("status", "DONE"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void getTask_existing_returnsTask() throws Exception {
        long id = createTask("One");

        mockMvc.perform(get("/api/tasks/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.priority").value("HIGH"));
    }

    @Test
    void getTask_unknownId_returns404() throws Exception {
        mockMvc.perform(get("/api/tasks/{id}", 9999))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Task not found with id: 9999"));
    }

    @Test
    void getTasksByProject_returnsTasksOfThatProject() throws Exception {
        createTask("One");

        mockMvc.perform(get("/api/tasks/project/{projectId}", projectId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void getTasksByProject_unknownProject_returns404() throws Exception {
        mockMvc.perform(get("/api/tasks/project/{projectId}", 9999)).andExpect(status().isNotFound());
    }

    // ---- update --------------------------------------------------------------------------------

    @Test
    void updateTask_validRequest_returns200WithNewValues() throws Exception {
        long id = createTask("Old title");

        mockMvc.perform(put("/api/tasks/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(taskJson("New title", "LOW", LocalDate.now().plusDays(2).toString(), projectId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("New title"))
                .andExpect(jsonPath("$.priority").value("LOW"));
    }

    @Test
    void updateTask_moveToAnotherProject_changesProjectId() throws Exception {
        long id = createTask("Movable");
        long otherProject = projectRepository.save(new Project("Beta", null, null, null)).getId();

        mockMvc.perform(put("/api/tasks/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(taskJson("Movable", "HIGH", null, otherProject)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectId").value(otherProject));
    }

    @Test
    void updateTask_titleOfAnotherTask_returns409() throws Exception {
        createTask("Taken");
        long id = createTask("Other");

        mockMvc.perform(put("/api/tasks/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(taskJson("Taken", null, null, projectId)))
                .andExpect(status().isConflict());
    }

    @Test
    void updateTask_unknownId_returns404() throws Exception {
        mockMvc.perform(put("/api/tasks/{id}", 9999)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(taskJson("A", null, null, projectId)))
                .andExpect(status().isNotFound());
    }

    @Test
    void updateTask_invalidBody_returns400() throws Exception {
        long id = createTask("One");

        mockMvc.perform(put("/api/tasks/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(taskJson("", null, null, projectId)))
                .andExpect(status().isBadRequest());
    }

    // ---- status --------------------------------------------------------------------------------

    @Test
    void updateStatus_followingWorkflow_succeedsAndTracksCompletion() throws Exception {
        long id = createTask("Workflow");

        mockMvc.perform(patch("/api/tasks/{id}/status", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IN_PROGRESS\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.statusLabel").value("In Progress"));

        mockMvc.perform(patch("/api/tasks/{id}/status", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"COMPLETED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.completedAt").isNotEmpty());

        mockMvc.perform(patch("/api/tasks/{id}/status", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IN_PROGRESS\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completedAt").doesNotExist());
    }

    @Test
    void updateStatus_disallowedTransition_returns409AndKeepsStatus() throws Exception {
        long id = createTask("Workflow");

        mockMvc.perform(patch("/api/tasks/{id}/status", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"COMPLETED\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("TODO")));

        assertThat(taskRepository.findById(id).orElseThrow().getStatus()).isEqualTo(TaskStatus.TODO);
    }

    @Test
    void updateStatus_blockedTaskCanResume() throws Exception {
        long id = createTask("Blocked one");
        changeStatus(id, "BLOCKED");

        mockMvc.perform(patch("/api/tasks/{id}/status", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IN_PROGRESS\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void updateStatus_missingStatus_returns400() throws Exception {
        long id = createTask("One");

        mockMvc.perform(patch("/api/tasks/{id}/status", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.violations[0].field").value("status"));
    }

    @Test
    void updateStatus_unknownStatusValue_returns400() throws Exception {
        long id = createTask("One");

        mockMvc.perform(patch("/api/tasks/{id}/status", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DONE\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void updateStatus_unknownTask_returns404() throws Exception {
        mockMvc.perform(patch("/api/tasks/{id}/status", 9999)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IN_PROGRESS\"}"))
                .andExpect(status().isNotFound());
    }

    // ---- delete --------------------------------------------------------------------------------

    @Test
    void deleteTask_existing_returns204() throws Exception {
        long id = createTask("One");

        mockMvc.perform(delete("/api/tasks/{id}", id)).andExpect(status().isNoContent());

        mockMvc.perform(get("/api/tasks/{id}", id)).andExpect(status().isNotFound());
        assertThat(projectRepository.existsById(projectId)).isTrue();
    }

    @Test
    void deleteTask_unknownId_returns404() throws Exception {
        mockMvc.perform(delete("/api/tasks/{id}", 9999)).andExpect(status().isNotFound());
    }
}
