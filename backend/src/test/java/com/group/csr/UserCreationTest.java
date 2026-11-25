package com.group.csr;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class UserCreationTest {
  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate db;
  @Autowired ObjectMapper json;
  @Autowired PasswordEncoder encoder;

  @BeforeEach
  void seed() {
    for (String role : List.of("ADMIN", "REQUESTER", "DEVELOPER"))
      db.update(
          "INSERT INTO portal_user(username,password_hash,display_name,company,role) VALUES"
              + " (?,'unused',?,'테스트팀',?)",
          "create-" + role,
          role,
          role);
  }

  Map<String, String> body() {
    return new HashMap<>(
        Map.of(
            "username",
            "new.user",
            "displayName",
            "홍테스트",
            "department",
            "개발팀",
            "role",
            "REQUESTER",
            "password",
            "TestOnly123!"));
  }

  @Test
  void createsHashAndCanLogin() throws Exception {
    var data = body();
    mvc.perform(
            post("/api/users")
                .with(user("create-ADMIN"))
                .with(csrf())
                .contentType("application/json")
                .content(json.writeValueAsString(data)))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("company").value("개발팀"))
        .andExpect(jsonPath("password").doesNotExist())
        .andExpect(jsonPath("password_hash").doesNotExist());
    String hash =
        db.queryForObject(
            "SELECT password_hash FROM portal_user WHERE username='new.user'", String.class);
    assertNotEquals(data.get("password"), hash);
    assertTrue(encoder.matches(data.get("password"), hash));
    mvc.perform(
            post("/api/auth/login")
                .with(csrf())
                .contentType("application/json")
                .content(
                    json.writeValueAsString(
                        Map.of("username", "new.user", "password", data.get("password")))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("role").value("REQUESTER"))
        .andExpect(jsonPath("mustChangePassword").value(true));
  }

  @Test
  void requiresNewAccountToChangePasswordBeforeWork() throws Exception {
    var data = body();
    mvc.perform(
            post("/api/users")
                .with(user("create-ADMIN"))
                .with(csrf())
                .contentType("application/json")
                .content(json.writeValueAsString(data)))
        .andExpect(status().isCreated());
    mvc.perform(get("/api/requests").with(user("new.user")))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("code").value("PASSWORD_CHANGE_REQUIRED"));
    mvc.perform(
            post("/api/auth/change-password")
                .with(user("new.user"))
                .with(csrf())
                .contentType("application/json")
                .content(
                    json.writeValueAsString(
                        Map.of("currentPassword", "wrong", "newPassword", "Different123!"))))
        .andExpect(status().isBadRequest());
    mvc.perform(
            post("/api/auth/change-password")
                .with(user("new.user"))
                .with(csrf())
                .contentType("application/json")
                .content(
                    json.writeValueAsString(
                        Map.of(
                            "currentPassword",
                            data.get("password"),
                            "newPassword",
                            data.get("password")))))
        .andExpect(status().isBadRequest());
    mvc.perform(
            post("/api/auth/change-password")
                .with(user("new.user"))
                .contentType("application/json")
                .content(
                    json.writeValueAsString(
                        Map.of(
                            "currentPassword",
                            data.get("password"),
                            "newPassword",
                            "Different123!"))))
        .andExpect(status().isForbidden());
    mvc.perform(
            post("/api/auth/change-password")
                .with(user("new.user"))
                .with(csrf())
                .contentType("application/json")
                .content(
                    json.writeValueAsString(
                        Map.of(
                            "currentPassword",
                            data.get("password"),
                            "newPassword",
                            "Different123!"))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("mustChangePassword").value(false));
    mvc.perform(get("/api/requests").with(user("new.user"))).andExpect(status().isOk());
    String hash =
        db.queryForObject(
            "SELECT password_hash FROM portal_user WHERE username='new.user'", String.class);
    assertTrue(encoder.matches("Different123!", hash));
    assertFalse(encoder.matches(data.get("password"), hash));
    mvc.perform(
            post("/api/auth/login")
                .with(csrf())
                .contentType("application/json")
                .content(
                    json.writeValueAsString(
                        Map.of("username", "new.user", "password", data.get("password")))))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void existingAccountCanChangePasswordWithoutAdminReset() throws Exception {
    db.update(
        "UPDATE portal_user SET password_hash=? WHERE username='create-REQUESTER'",
        encoder.encode("Existing123!"));
    mvc.perform(get("/api/requests").with(user("create-REQUESTER"))).andExpect(status().isOk());
    mvc.perform(
            post("/api/auth/change-password")
                .with(user("create-REQUESTER"))
                .with(csrf())
                .contentType("application/json")
                .content(
                    json.writeValueAsString(
                        Map.of("currentPassword", "Existing123!", "newPassword", "가".repeat(25)))))
        .andExpect(status().isBadRequest());
    mvc.perform(
            post("/api/auth/change-password")
                .with(user("create-REQUESTER"))
                .with(csrf())
                .contentType("application/json")
                .content(
                    json.writeValueAsString(
                        Map.of("currentPassword", "Existing123!", "newPassword", "Updated123!"))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("mustChangePassword").value(false));
    assertTrue(
        encoder.matches(
            "Updated123!",
            db.queryForObject(
                "SELECT password_hash FROM portal_user WHERE username='create-REQUESTER'",
                String.class)));
  }

  @Test
  void deniesNonAdminAndMissingCsrf() throws Exception {
    for (String role : List.of("REQUESTER", "DEVELOPER"))
      mvc.perform(
              post("/api/users")
                  .with(user("create-" + role))
                  .with(csrf())
                  .contentType("application/json")
                  .content(json.writeValueAsString(body())))
          .andExpect(status().isForbidden());
    mvc.perform(
            post("/api/users")
                .with(user("create-ADMIN"))
                .contentType("application/json")
                .content(json.writeValueAsString(body())))
        .andExpect(status().isForbidden());
    mvc.perform(
            post("/api/users")
                .with(csrf())
                .contentType("application/json")
                .content(json.writeValueAsString(body())))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void rejectsDuplicate() throws Exception {
    var data = body();
    data.put("username", "create-ADMIN");
    data.put("username", "duplicate.user");
    db.update(
        "INSERT INTO portal_user(username,password_hash,display_name,company,role) VALUES"
            + " ('duplicate.user','unused','existing','테스트팀','REQUESTER')");
    mvc.perform(
            post("/api/users")
                .with(user("create-ADMIN"))
                .with(csrf())
                .contentType("application/json")
                .content(json.writeValueAsString(data)))
        .andExpect(status().isConflict());
  }

  @Test
  void rejectsInvalidFields() throws Exception {
    for (var invalid :
        List.of(
            Map.entry("username", "UPPER"),
            Map.entry("role", "ROOT"),
            Map.entry("password", "short"),
            Map.entry("password", "가".repeat(25)),
            Map.entry("department", " "),
            Map.entry("displayName", " "))) {
      var data = body();
      data.put(invalid.getKey(), invalid.getValue());
      mvc.perform(
              post("/api/users")
                  .with(user("create-ADMIN"))
                  .with(csrf())
                  .contentType("application/json")
                  .content(json.writeValueAsString(data)))
          .andExpect(status().isBadRequest());
    }
  }
}
