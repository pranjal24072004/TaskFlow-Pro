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
}
