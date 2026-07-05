package com.project.taskmanager.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class TaskControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private static final DateTimeFormatter ISO = DateTimeFormatter.ISO_LOCAL_DATE_TIME;


    /** Registers a brand-new user (unique email per call) and returns their JWT. */
    private String registerAndLogin(String emailPrefix) throws Exception {
        String email = emailPrefix + "@example.com";

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"%s","email":"%s","password":"password123"}
                                """.formatted(emailPrefix, email)))
                .andExpect(status().isCreated());

        MvcResult loginResult = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"password123"}
                                """.formatted(email)))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode body = objectMapper.readTree(loginResult.getResponse().getContentAsString());
        return body.get("token").asText();
    }

    /** Creates a task for the given token and returns its id as a String (UUID). */
    private String createTask(String token, String title) throws Exception {
        String dueDate = LocalDateTime.now().plusDays(3).format(ISO);
        MvcResult result = mockMvc.perform(post("/tasks")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"%s","description":"desc","dueDate":"%s"}
                                """.formatted(title, dueDate)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asText();
    }

    // --- auth ------------------------------------------------------------

    @Test
    void register_thenLogin_returnsToken() throws Exception {
        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Dana","email":"dana@example.com","password":"password123"}
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"dana@example.com","password":"password123"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.email").value("dana@example.com"));
    }

    @Test
    void register_withDuplicateEmail_returns409() throws Exception {
        String body = """
                {"name":"Eve","email":"eve@example.com","password":"password123"}
                """;

        mockMvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict());
    }

    @Test
    void login_withWrongPassword_returns401() throws Exception {
        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Frank","email":"frank@example.com","password":"password123"}
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"frank@example.com","password":"wrongpassword"}
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tasksEndpoint_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/tasks"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    // --- create ------------------------------------------------------------

    @Test
    void createTask_withValidBody_returns201AndPendingStatus() throws Exception {
        String token = registerAndLogin("grace");
        String dueDate = LocalDateTime.now().plusDays(5).format(ISO);

        mockMvc.perform(post("/tasks")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Write report","description":"Q3 summary","dueDate":"%s"}
                                """.formatted(dueDate)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Write report"))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.id").isNotEmpty());
    }

    @Test
    void createTask_withBlankTitle_returns400WithFieldError() throws Exception {
        String token = registerAndLogin("henry");
        String dueDate = LocalDateTime.now().plusDays(1).format(ISO);

        mockMvc.perform(post("/tasks")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"","description":"desc","dueDate":"%s"}
                                """.formatted(dueDate)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").exists());
    }

    @Test
    void createTask_withPastDueDate_returns400() throws Exception {
        String token = registerAndLogin("iris");

        mockMvc.perform(post("/tasks")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Old task","description":"desc","dueDate":"2020-01-01T10:00:00"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.dueDate").exists());
    }

    @Test
    void createTask_withInvalidStatusEnum_returns400() throws Exception {
        String token = registerAndLogin("jack");
        String dueDate = LocalDateTime.now().plusDays(1).format(ISO);

        mockMvc.perform(post("/tasks")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Task","description":"desc","dueDate":"%s","status":"not_a_real_status"}
                                """.formatted(dueDate)))
                .andExpect(status().isBadRequest());
    }

    // --- read ------------------------------------------------------------

    @Test
    void getAllTasks_returnsOnlyCurrentUsersTasks() throws Exception {
        String aliceToken = registerAndLogin("alice2");
        String bobToken = registerAndLogin("bob2");

        createTask(aliceToken, "Alice task 1");
        createTask(aliceToken, "Alice task 2");
        createTask(bobToken, "Bob task 1");

        mockMvc.perform(get("/tasks").header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        mockMvc.perform(get("/tasks").header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getTaskById_whenOwnedByAnotherUser_returns404() throws Exception {
        String aliceToken = registerAndLogin("alice3");
        String bobToken = registerAndLogin("bob3");

        String aliceTaskId = createTask(aliceToken, "Alice's private task");

        mockMvc.perform(get("/tasks/" + aliceTaskId).header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isNotFound());
    }

    @Test
    void getTaskById_whenNotFound_returns404() throws Exception {
        String token = registerAndLogin("karen");

        mockMvc.perform(get("/tasks/00000000-0000-0000-0000-000000000000")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void getTaskById_withMalformedUuid_returns400() throws Exception {
        String token = registerAndLogin("liam");

        mockMvc.perform(get("/tasks/not-a-uuid").header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    // --- update ------------------------------------------------------------

    @Test
    void updateTask_withValidBody_updatesAllFields() throws Exception {
        String token = registerAndLogin("mona");
        String taskId = createTask(token, "Original title");
        String newDueDate = LocalDateTime.now().plusDays(10).format(ISO);

        mockMvc.perform(put("/tasks/" + taskId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Updated title","description":"Updated desc","dueDate":"%s","status":"IN_PROGRESS"}
                                """.formatted(newDueDate)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Updated title"))
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));
    }

    @Test
    void updateTask_missingRequiredStatus_returns400() throws Exception {
        String token = registerAndLogin("nate");
        String taskId = createTask(token, "Task");
        String dueDate = LocalDateTime.now().plusDays(2).format(ISO);

        mockMvc.perform(put("/tasks/" + taskId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Task","description":"desc","dueDate":"%s"}
                                """.formatted(dueDate)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").exists());
    }

    @Test
    void updateTask_belongingToAnotherUser_returns404() throws Exception {
        String aliceToken = registerAndLogin("alice4");
        String bobToken = registerAndLogin("bob4");
        String aliceTaskId = createTask(aliceToken, "Alice task");
        String dueDate = LocalDateTime.now().plusDays(2).format(ISO);

        mockMvc.perform(put("/tasks/" + aliceTaskId)
                        .header("Authorization", "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Hijacked","description":"desc","dueDate":"%s","status":"PENDING"}
                                """.formatted(dueDate)))
                .andExpect(status().isNotFound());
    }

    // --- complete ------------------------------------------------------------

    @Test
    void completeTask_setsStatusToCompleted() throws Exception {
        String token = registerAndLogin("oscar");
        String taskId = createTask(token, "Task to complete");

        mockMvc.perform(patch("/tasks/" + taskId + "/complete")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));
    }

    @Test
    void completeTask_belongingToAnotherUser_returns404() throws Exception {
        String aliceToken = registerAndLogin("alice5");
        String bobToken = registerAndLogin("bob5");
        String aliceTaskId = createTask(aliceToken, "Alice task");

        mockMvc.perform(patch("/tasks/" + aliceTaskId + "/complete")
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isNotFound());
    }

    // --- delete ------------------------------------------------------------

    @Test
    void deleteTask_removesIt_andSubsequentGetReturns404() throws Exception {
        String token = registerAndLogin("penny");
        String taskId = createTask(token, "Task to delete");

        mockMvc.perform(delete("/tasks/" + taskId).header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/tasks/" + taskId).header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteTask_belongingToAnotherUser_returns404_andTaskStillExistsForOwner() throws Exception {
        String aliceToken = registerAndLogin("alice6");
        String bobToken = registerAndLogin("bob6");
        String aliceTaskId = createTask(aliceToken, "Alice task");

        mockMvc.perform(delete("/tasks/" + aliceTaskId).header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/tasks/" + aliceTaskId).header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk());
    }
}
