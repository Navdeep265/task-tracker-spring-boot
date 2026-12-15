package com.example.tasktracker;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=${TEST_DB_URL:jdbc:h2:mem:tasktracker_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1}",
        "spring.datasource.username=${TEST_DB_USER:sa}", "spring.datasource.password=${TEST_DB_PASSWORD:}"})
@AutoConfigureMockMvc
class TaskTrackerIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired AuthSessionRepository sessions;
    @Autowired AppUserRepository users;

    record Account(long id, String token) {}

    @Test
    void authenticationProfileValidationAndRevocation() throws Exception {
        mvc.perform(get("/api/users/me")).andExpect(status().isUnauthorized());
        mvc.perform(body(post("/api/auth/register"), Map.of("email", "invalid", "displayName", "", "password", "short")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.email").exists());
        Account a = account("auth@example.test");
        assertThat(users.findById(a.id()).orElseThrow().passwordHash).startsWith("$2a$").isNotEqualTo("StrongPassword123!");
        mvc.perform(body(post("/api/auth/register"), Map.of("email", "AUTH@example.test", "displayName", "Duplicate", "password", "StrongPassword123!")))
                .andExpect(status().isConflict());
        mvc.perform(body(post("/api/auth/login"), Map.of("email", "auth@example.test", "password", "wrong-password")))
                .andExpect(status().isUnauthorized());
        mvc.perform(auth(get("/api/users/me"), a)).andExpect(status().isOk()).andExpect(jsonPath("$.email").value("auth@example.test"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
        mvc.perform(body(auth(put("/api/users/me"), a), Map.of("displayName", "Updated User")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.displayName").value("Updated User"));
        mvc.perform(auth(post("/api/auth/logout"), a)).andExpect(status().isNoContent());
        mvc.perform(auth(get("/api/users/me"), a)).andExpect(status().isUnauthorized());
    }

    @Test
    void teamInvitationsAssignmentsSearchCommentsAttachmentsAndPermissions() throws Exception {
        Account owner = account("owner@example.test"), member = account("member@example.test"), outsider = account("outsider@example.test");
        long team = parse(mvc.perform(body(auth(post("/api/teams"), owner), Map.of("name", "Engineering")))
                .andExpect(status().isCreated()).andReturn()).get("id").asLong();
        long invite = parse(mvc.perform(body(auth(post("/api/teams/{id}/invitations", team), owner), Map.of("email", "member@example.test")))
                .andExpect(status().isOk()).andReturn()).get("id").asLong();
        mvc.perform(auth(post("/api/invitations/{id}/accept", invite), outsider)).andExpect(status().isForbidden());
        mvc.perform(auth(get("/api/invitations/me"), member)).andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(invite));
        mvc.perform(auth(post("/api/invitations/{id}/accept", invite), member)).andExpect(status().isOk());
        mvc.perform(auth(post("/api/invitations/{id}/accept", invite), member)).andExpect(status().isOk());
        mvc.perform(auth(get("/api/teams/{id}/members", team), owner)).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));
        mvc.perform(body(auth(post("/api/teams/{id}/invitations", team), member), Map.of("email", "outsider@example.test"))).andExpect(status().isForbidden());
        long task = parse(mvc.perform(body(auth(post("/api/tasks"), owner), Map.of("title", "Fix login bug", "description", "Improve security", "dueDate", "2030-01-01", "teamId", team)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("OPEN")).andReturn()).get("id").asLong();
        mvc.perform(body(auth(patch("/api/tasks/{id}/assignee", task), owner), Map.of("assigneeId", outsider.id()))).andExpect(status().isForbidden());
        mvc.perform(body(auth(patch("/api/tasks/{id}/assignee", task), owner), Map.of("assigneeId", member.id())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.assigneeId").value(member.id()));
        mvc.perform(auth(get("/api/tasks/{id}", task), outsider)).andExpect(status().isForbidden());
        mvc.perform(auth(get("/api/tasks"), outsider)).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(auth(get("/api/tasks").param("assignedToMe", "true").param("search", "LOGIN").param("status", "OPEN").param("sortBy", "dueDate").param("direction", "asc"), member))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].id").value(task));
        mvc.perform(body(auth(patch("/api/tasks/{id}/status", task), member), Map.of("status", "COMPLETED")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("COMPLETED"));
        mvc.perform(auth(get("/api/tasks").param("status", "OPEN"), member)).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(body(auth(post("/api/tasks/{id}/comments", task), member), Map.of("body", "Fixed and tested"))).andExpect(status().isCreated());
        mvc.perform(auth(get("/api/tasks/{id}/comments", task), owner)).andExpect(status().isOk()).andExpect(jsonPath("$.content[0].body").value("Fixed and tested"));
        mvc.perform(body(auth(post("/api/tasks/{id}/comments", task), outsider), Map.of("body", "Forbidden"))).andExpect(status().isForbidden());
        MockMultipartFile file = new MockMultipartFile("file", "notes.txt", "text/plain", "test content".getBytes());
        long attachment = parse(mvc.perform(auth(multipart("/api/tasks/{id}/attachments", task).file(file), member))
                .andExpect(status().isCreated()).andReturn()).get("id").asLong();
        mvc.perform(auth(get("/api/tasks/{id}/attachments", task), owner)).andExpect(status().isOk()).andExpect(jsonPath("$.content[0].fileName").value("notes.txt"))
                .andExpect(jsonPath("$.content[0].content").doesNotExist());
        mvc.perform(auth(get("/api/tasks/{id}/attachments/{attachment}/download", task, attachment), owner)).andExpect(status().isOk()).andExpect(content().bytes(file.getBytes()));
        mvc.perform(auth(get("/api/tasks/{id}/attachments/{attachment}/download", task, attachment), outsider)).andExpect(status().isForbidden());
        mvc.perform(auth(delete("/api/tasks/{id}", task), member)).andExpect(status().isForbidden());
        mvc.perform(auth(delete("/api/tasks/{id}", task), owner)).andExpect(status().isNoContent());
        mvc.perform(auth(get("/api/tasks/{id}", task), owner)).andExpect(status().isNotFound());
    }

    @Test
    void personalTaskCrudAndInputValidation() throws Exception {
        Account a = account("personal@example.test"), b = account("another@example.test");
        mvc.perform(body(auth(post("/api/tasks"), a), Map.of("title", "", "dueDate", "2030-01-01"))).andExpect(status().isBadRequest());
        long task = parse(mvc.perform(body(auth(post("/api/tasks"), a), Map.of("title", "Personal", "dueDate", "2030-01-01")))
                .andExpect(status().isCreated()).andReturn()).get("id").asLong();
        mvc.perform(auth(get("/api/tasks/{id}", task), b)).andExpect(status().isForbidden());
        mvc.perform(body(auth(put("/api/tasks/{id}", task), a), Map.of("title", "Updated", "description", "New description", "dueDate", "2030-02-01", "status", "IN_PROGRESS")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Updated"));
        mvc.perform(auth(get("/api/tasks").param("sortBy", "passwordHash"), a)).andExpect(status().isBadRequest());
        mvc.perform(auth(get("/api/tasks").param("size", "101"), a)).andExpect(status().isBadRequest());
        mvc.perform(body(auth(patch("/api/tasks/{id}/assignee", task), a), Map.of("assigneeId", b.id()))).andExpect(status().isBadRequest());
        mvc.perform(auth(delete("/api/tasks/{id}", task), a)).andExpect(status().isNoContent());
    }

    @Test
    void expiredSessionIsRejected() throws Exception {
        Account a = account("expired@example.test");
        AuthSession session = sessions.findAll().stream().filter(s -> s.userId.equals(a.id())).findFirst().orElseThrow();
        session.expiresAt = Instant.now().minusSeconds(10); sessions.save(session);
        mvc.perform(auth(get("/api/users/me"), a)).andExpect(status().isUnauthorized());
    }

    private Account account(String email) throws Exception {
        long id = parse(mvc.perform(body(post("/api/auth/register"), Map.of("email", email, "displayName", "Test User", "password", "StrongPassword123!")))
                .andExpect(status().isCreated()).andReturn()).get("id").asLong();
        String token = parse(mvc.perform(body(post("/api/auth/login"), Map.of("email", email, "password", "StrongPassword123!")))
                .andExpect(status().isOk()).andReturn()).get("accessToken").asText();
        return new Account(id, token);
    }
    private MockHttpServletRequestBuilder body(MockHttpServletRequestBuilder request, Object value) throws Exception {
        return request.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(value));
    }
    private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder request, Account a) { return request.header("Authorization", "Bearer " + a.token()); }
    private JsonNode parse(MvcResult result) throws Exception { return json.readTree(result.getResponse().getContentAsString()); }
}
