package com.taskflow;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:taskflow;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.datasource.username=sa",
    "spring.datasource.password=",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "app.jwt-secret=test-only-secret-for-integration-tests-123456789"
})
@AutoConfigureMockMvc
class TaskFlowIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired UserRepo users;

    private final String password = "ExamplePassword123!";

    private String register(String email) throws Exception {
        String result = mvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("email", email, "fullName", "Test User", "password", password))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.passwordHash").doesNotExist())
            .andReturn().getResponse().getContentAsString();
        return json.readTree(result).get("accessToken").asText();
    }

    @Test void authenticationAndOwnership() throws Exception {
        String emailA = UUID.randomUUID() + "@example.com";
        String emailB = UUID.randomUUID() + "@example.com";
        String a = register(emailA);
        String b = register(emailB);
        assertNotEquals(password, users.findByEmail(emailA).orElseThrow().passwordHash);
        assertEquals(User.Role.EMPLOYEE, users.findByEmail(emailA).orElseThrow().role);

        mvc.perform(get("/api/tasks")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/tasks").header("Authorization", "Bearer invalid")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("email", emailA, "password", "wrong"))))
            .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("email", emailA, "password", password))))
            .andExpect(status().isOk()).andExpect(jsonPath("$.accessToken").isString());

        String payload = json.writeValueAsString(Map.of("title", "Test task", "status", "TODO"));
        String result = mvc.perform(post("/api/tasks").header("Authorization", "Bearer " + a)
                .contentType(MediaType.APPLICATION_JSON).content(payload))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long id = json.readTree(result).get("id").asLong();

        mvc.perform(get("/api/tasks").header("Authorization", "Bearer " + b))
            .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(put("/api/tasks/" + id).header("Authorization", "Bearer " + b)
                .contentType(MediaType.APPLICATION_JSON).content(payload))
            .andExpect(status().isNotFound());
        mvc.perform(delete("/api/tasks/" + id).header("Authorization", "Bearer " + b))
            .andExpect(status().isNotFound());

        mvc.perform(put("/api/tasks/" + id).header("Authorization", "Bearer " + a)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("title", "Test task", "status", "DONE"))))
            .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("DONE"));
        mvc.perform(delete("/api/tasks/" + id).header("Authorization", "Bearer " + a))
            .andExpect(status().isNoContent());
        mvc.perform(get("/api/tasks").header("Authorization", "Bearer " + a))
            .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    }

    @Test void teamRolesAndAssignment() throws Exception {
        String adminEmail = UUID.randomUUID() + "@example.com";
        String managerEmail = UUID.randomUUID() + "@example.com";
        String employeeEmail = UUID.randomUUID() + "@example.com";
        String outsiderEmail = UUID.randomUUID() + "@example.com";
        String admin = register(adminEmail);
        String manager = register(managerEmail);
        String employee = register(employeeEmail);
        String outsider = register(outsiderEmail);
        // Test-only administrator setup; real installations use AdminBootstrap.
        User adminUser = users.findByEmail(adminEmail).orElseThrow();
        adminUser.role = User.Role.ADMIN;
        users.save(adminUser);
        long managerId = users.findByEmail(managerEmail).orElseThrow().id;
        long employeeId = users.findByEmail(employeeEmail).orElseThrow().id;
        long outsiderId = users.findByEmail(outsiderEmail).orElseThrow().id;

        String projectJson = json.writeValueAsString(Map.of("name", "Release project", "description", "Team delivery"));
        mvc.perform(post("/api/projects").header("Authorization", "Bearer " + employee)
                .contentType(MediaType.APPLICATION_JSON).content(projectJson))
            .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/users").header("Authorization", "Bearer " + employee))
            .andExpect(status().isForbidden());
        mvc.perform(put("/api/admin/users/" + employeeId + "/role").header("Authorization", "Bearer " + employee)
                .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"MANAGER\"}"))
            .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/users").header("Authorization", "Bearer " + admin))
            .andExpect(status().isOk()).andExpect(jsonPath("$[0].passwordHash").doesNotExist());
        mvc.perform(put("/api/admin/users/" + managerId + "/role").header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"MANAGER\"}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("MANAGER"));
        mvc.perform(put("/api/admin/users/" + employeeId + "/role").header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"ADMIN\"}"))
            .andExpect(status().isForbidden());

        String created = mvc.perform(post("/api/projects").header("Authorization", "Bearer " + manager)
                .contentType(MediaType.APPLICATION_JSON).content(projectJson))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.canManage").value(true))
            .andReturn().getResponse().getContentAsString();
        String project = "/api/projects/" + json.readTree(created).get("id").asLong();
        mvc.perform(get(project).header("Authorization", "Bearer " + outsider))
            .andExpect(status().isNotFound());
        mvc.perform(post(project + "/members").header("Authorization", "Bearer " + manager)
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("email", employeeEmail))))
            .andExpect(status().isOk()).andExpect(jsonPath("$.passwordHash").doesNotExist());

        String taskJson = json.writeValueAsString(Map.of("title", "Review API", "priority", "HIGH", "ownerId", employeeId));
        String taskJsonOutsider = json.writeValueAsString(Map.of("title", "Invalid assignment", "ownerId", outsiderId));
        mvc.perform(post(project + "/tasks").header("Authorization", "Bearer " + manager)
                .contentType(MediaType.APPLICATION_JSON).content(taskJsonOutsider))
            .andExpect(status().isBadRequest());
        String assigned = mvc.perform(post(project + "/tasks").header("Authorization", "Bearer " + manager)
                .contentType(MediaType.APPLICATION_JSON).content(taskJson))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.priority").value("HIGH"))
            .andExpect(jsonPath("$.ownerId").value(employeeId)).andReturn().getResponse().getContentAsString();
        long taskId = json.readTree(assigned).get("id").asLong();
        String task = project + "/tasks/" + taskId;
        mvc.perform(post(project + "/tasks").header("Authorization", "Bearer " + manager)
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("title", "Manager only", "ownerId", managerId))))
            .andExpect(status().isCreated());

        mvc.perform(get(project).header("Authorization", "Bearer " + manager))
            .andExpect(status().isOk()).andExpect(jsonPath("$.tasks.length()").value(2));
        mvc.perform(get(project).header("Authorization", "Bearer " + employee))
            .andExpect(status().isOk()).andExpect(jsonPath("$.project.canManage").value(false))
            .andExpect(jsonPath("$.tasks.length()").value(1)).andExpect(jsonPath("$.tasks[0].id").value(taskId));
        mvc.perform(get("/api/tasks").header("Authorization", "Bearer " + employee))
            .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(delete("/api/tasks/" + taskId).header("Authorization", "Bearer " + employee))
            .andExpect(status().isNotFound());
        mvc.perform(put(task).header("Authorization", "Bearer " + employee)
                .contentType(MediaType.APPLICATION_JSON).content(taskJson))
            .andExpect(status().isForbidden());
        mvc.perform(delete(task).header("Authorization", "Bearer " + employee))
            .andExpect(status().isForbidden());
        mvc.perform(put(task + "/status").header("Authorization", "Bearer " + outsider)
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"DONE\"}"))
            .andExpect(status().isNotFound());
        mvc.perform(put(task + "/status").header("Authorization", "Bearer " + employee)
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"DONE\"}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("DONE"));
        mvc.perform(delete(project + "/members/" + employeeId).header("Authorization", "Bearer " + manager))
            .andExpect(status().isConflict());

        // A JWT issued before a role change uses the account's current server-side role.
        mvc.perform(put("/api/admin/users/" + managerId + "/role").header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"EMPLOYEE\"}"))
            .andExpect(status().isOk());
        mvc.perform(delete(task).header("Authorization", "Bearer " + manager))
            .andExpect(status().isForbidden());
        mvc.perform(delete(task).header("Authorization", "Bearer " + admin))
            .andExpect(status().isNoContent());
        mvc.perform(delete(project + "/members/" + employeeId).header("Authorization", "Bearer " + admin))
            .andExpect(status().isNoContent());
        mvc.perform(get(project).header("Authorization", "Bearer " + employee))
            .andExpect(status().isNotFound());
    }
}
