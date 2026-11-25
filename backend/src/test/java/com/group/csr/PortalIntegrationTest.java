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
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class PortalIntegrationTest {
  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate db;
  @Autowired PasswordEncoder encoder;
  @Autowired ObjectMapper json;

  @BeforeEach
  void seed() {
    for (String username : List.of("test-alice", "test-bob"))
      db.update(
          "INSERT INTO portal_user(username,password_hash,display_name,company) VALUES (?,?,?,?)",
          username,
          encoder.encode("TestPassword!"),
          username,
          "Test Group");
  }

  @Test
  void protectsAnonymousAndCsrf() throws Exception {
    mvc.perform(get("/api/requests")).andExpect(status().isUnauthorized());
    mvc.perform(
            post("/api/auth/login")
                .contentType("application/json")
                .content("{\"username\":\"test-alice\",\"password\":\"TestPassword!\"}"))
        .andExpect(status().isForbidden());
    mvc.perform(
            post("/api/analysis")
                .with(user("test-alice"))
                .contentType("application/json")
                .content("{\"text\":\"ERP 오류를 수정해주세요\"}"))
        .andExpect(status().isForbidden());
  }

  @Test
  void loginLogoutAndHash() throws Exception {
    String hash =
        db.queryForObject(
            "SELECT password_hash FROM portal_user WHERE username='test-alice'", String.class);
    assertTrue(hash.startsWith("$2a$12$"));
    assertNotEquals("TestPassword!", hash);
    mvc.perform(
            post("/api/auth/login")
                .with(csrf())
                .contentType("application/json")
                .content("{\"username\":\"test-alice\",\"password\":\"wrong\"}"))
        .andExpect(status().isUnauthorized());
    var result =
        mvc.perform(
                post("/api/auth/login")
                    .with(csrf())
                    .contentType("application/json")
                    .content("{\"username\":\"test-alice\",\"password\":\"TestPassword!\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.displayName").value("test-alice"))
            .andReturn();
    var session = (MockHttpSession) result.getRequest().getSession(false);
    assertNotNull(session);
    mvc.perform(get("/api/auth/me").session(session)).andExpect(status().isOk());
    mvc.perform(post("/api/auth/logout").session(session).with(csrf()))
        .andExpect(status().isNoContent());
    assertTrue(session.isInvalid());
  }

  @Test
  void crudOwnerIsolationAndConcurrentEdit() throws Exception {
    Map<String, Object> data = new LinkedHashMap<>();
    data.put("originalText", "ERP 오류를 수정해주세요");
    data.put("title", "정산 오류");
    data.put("requestType", "오류수정");
    data.put("targetSystem", "ERP");
    data.put("description", "엑셀 출력 오류 수정");
    data.put("businessImpact", "정산 업무 지연");
    data.put("urgency", "높음");
    data.put("desiredDate", "2026-12-31");
    data.put("status", "접수");
    data.put("version", 0);
    String created =
        mvc.perform(
                post("/api/requests")
                    .with(user("test-alice"))
                    .with(csrf())
                    .contentType("application/json")
                    .content(json.writeValueAsString(data)))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
    long id = json.readTree(created).get("id").asLong();
    String url = "/api/requests/" + id;
    mvc.perform(get(url).with(user("test-alice")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.title").value("정산 오류"));
    mvc.perform(get(url).with(user("test-bob"))).andExpect(status().isNotFound());
    mvc.perform(get("/api/requests").with(user("test-bob")))
        .andExpect(jsonPath("$.length()").value(0));
    mvc.perform(
            put(url)
                .with(user("test-bob"))
                .with(csrf())
                .contentType("application/json")
                .content(json.writeValueAsString(data)))
        .andExpect(status().isNotFound());
    mvc.perform(delete(url).with(user("test-bob")).with(csrf())).andExpect(status().isNotFound());
    data.put("title", "정산 오류 수정 완료");
    data.put("status", "접수");
    mvc.perform(
            put(url)
                .with(user("test-alice"))
                .with(csrf())
                .contentType("application/json")
                .content(json.writeValueAsString(data)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.version").value(1))
        .andExpect(jsonPath("$.status").value("접수"));
    mvc.perform(
            put(url)
                .with(user("test-alice"))
                .with(csrf())
                .contentType("application/json")
                .content(json.writeValueAsString(data)))
        .andExpect(status().isConflict());
    mvc.perform(delete(url).with(user("test-alice")).with(csrf()))
        .andExpect(status().isNoContent());
    mvc.perform(get(url).with(user("test-alice"))).andExpect(status().isNotFound());
  }

  @Test
  void rejectsInvalidPayloadAndAnalyzes() throws Exception {
    mvc.perform(
            post("/api/requests")
                .with(user("test-alice"))
                .with(csrf())
                .contentType("application/json")
                .content("{}"))
        .andExpect(status().isBadRequest());
    mvc.perform(
            post("/api/analysis")
                .with(user("test-alice"))
                .with(csrf())
                .contentType("application/json")
                .content("{\"text\":\"짧음\"}"))
        .andExpect(status().isBadRequest());
    mvc.perform(
            post("/api/analysis")
                .with(user("test-alice"))
                .with(csrf())
                .contentType("application/json")
                .content("{\"text\":\"ERP 오류로 정산 업무가 중단되었습니다. 2026-12-31까지 수정해주세요.\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.urgency").value("긴급"))
        .andExpect(jsonPath("$.desiredDate").value("2026-12-31"));
  }
}
