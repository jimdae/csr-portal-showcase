package com.group.csr;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.*;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class RoleIntegrationTest {
  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate db;
  @Autowired ObjectMapper json;

  @BeforeEach
  void seed() {
    for (String[] u :
        List.of(
            new String[] {"role-owner", "REQUESTER"},
            new String[] {"role-other", "REQUESTER"},
            new String[] {"role-dev", "DEVELOPER"},
            new String[] {"role-dev2", "DEVELOPER"},
            new String[] {"role-admin", "ADMIN"}))
      db.update(
          "INSERT INTO portal_user(username,password_hash,display_name,company,role) VALUES"
              + " (?,'unused-test-hash',?,'테스트 그룹',?)",
          u[0],
          u[0],
          u[1]);
  }

  long uid(String u) {
    return db.queryForObject("SELECT id FROM portal_user WHERE username=?", Long.class, u);
  }

  Map<String, Object> data() {
    Map<String, Object> d = new LinkedHashMap<>();
    d.put("originalText", "ERP 엑셀 출력 오류를 수정해주세요.");
    d.put("title", "엑셀 출력 오류");
    d.put("requestType", "오류수정");
    d.put("targetSystem", "ERP");
    d.put("description", "엑셀 부서명 누락 수정");
    d.put("businessImpact", "정산 담당자 60명 업무 지연");
    d.put("urgency", "높음");
    d.put("desiredDate", null);
    d.put("status", "접수");
    d.put("version", 0);
    return d;
  }

  long create() throws Exception {
    return json.readTree(
            mvc.perform(
                    post("/api/requests")
                        .with(user("role-owner"))
                        .with(csrf())
                        .contentType("application/json")
                        .content(json.writeValueAsString(data())))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString())
        .get("id")
        .asLong();
  }

  ResultActions workflow(long id, String who, String status, Long assigned, int version)
      throws Exception {
    Map<String, Object> b = new LinkedHashMap<>();
    b.put("status", status);
    b.put("assigneeId", assigned);
    b.put("version", version);
    b.put("note", "테스트 처리 메모");
    return mvc.perform(
        patch("/api/requests/" + id + "/workflow")
            .with(user(who))
            .with(csrf())
            .contentType("application/json")
            .content(json.writeValueAsString(b)));
  }

  @Test
  void requesterCannotForgeStatusOrAdminAccess() throws Exception {
    var d = data();
    d.put("status", "완료");
    mvc.perform(
            post("/api/requests")
                .with(user("role-owner"))
                .with(csrf())
                .contentType("application/json")
                .content(json.writeValueAsString(d)))
        .andExpect(status().isBadRequest());
    mvc.perform(get("/api/users").with(user("role-owner"))).andExpect(status().isForbidden());
    long id = create();
    workflow(id, "role-owner", "완료", null, 0).andExpect(status().isForbidden());
    mvc.perform(get("/api/requests/" + id + "/history").with(user("role-other")))
        .andExpect(status().isNotFound());
    mvc.perform(
            put("/api/requests/" + id)
                .with(user("role-owner"))
                .with(csrf())
                .contentType("application/json")
                .content(json.writeValueAsString(d)))
        .andExpect(status().isForbidden());
  }

  @Test
  void developerOnlySeesAssignmentAndCannotEditOrReassign() throws Exception {
    long id = create();
    mvc.perform(get("/api/requests/" + id).with(user("role-dev"))).andExpect(status().isNotFound());
    workflow(id, "role-admin", "검토중", uid("role-dev"), 0).andExpect(status().isOk());
    mvc.perform(get("/api/requests/" + id).with(user("role-dev")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.canEdit").value(false))
        .andExpect(jsonPath("$.canProcess").value(true));
    mvc.perform(get("/api/requests/" + id).with(user("role-dev2")))
        .andExpect(status().isNotFound());
    mvc.perform(delete("/api/requests/" + id).with(user("role-dev")).with(csrf()))
        .andExpect(status().isForbidden());
    mvc.perform(
            put("/api/requests/" + id)
                .with(user("role-dev"))
                .with(csrf())
                .contentType("application/json")
                .content(json.writeValueAsString(data())))
        .andExpect(status().isForbidden());
    workflow(id, "role-dev", "진행중", uid("role-dev2"), 1).andExpect(status().isForbidden());
    mvc.perform(
            post("/api/requests")
                .with(user("role-dev"))
                .with(csrf())
                .contentType("application/json")
                .content(json.writeValueAsString(data())))
        .andExpect(status().isForbidden());
  }

  @Test
  void assignmentProcessingAndHistoryAreAtomicAndVersioned() throws Exception {
    long id = create();
    workflow(id, "role-admin", "검토중", uid("role-dev"), 0)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.version").value(1));
    workflow(id, "role-dev", "완료", uid("role-dev"), 1).andExpect(status().isBadRequest());
    workflow(id, "role-dev", "진행중", uid("role-dev"), 1).andExpect(status().isOk());
    workflow(id, "role-dev", "완료", uid("role-dev"), 1).andExpect(status().isConflict());
    workflow(id, "role-dev", "완료", uid("role-dev"), 2).andExpect(status().isOk());
    workflow(id, "role-dev", "검토중", uid("role-dev"), 3).andExpect(status().isBadRequest());
    mvc.perform(delete("/api/requests/" + id).with(user("role-owner")).with(csrf()))
        .andExpect(status().isForbidden());
    mvc.perform(get("/api/requests/" + id + "/history").with(user("role-owner")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(4));
    assertEquals(
        4,
        db.queryForObject(
            "SELECT COUNT(*) FROM request_history WHERE request_id=?", Integer.class, id));
    workflow(id, "role-admin", "검토중", uid("role-dev2"), 3).andExpect(status().isOk());
    mvc.perform(get("/api/requests/" + id).with(user("role-dev"))).andExpect(status().isNotFound());
    mvc.perform(delete("/api/requests/" + id).with(user("role-admin")).with(csrf()))
        .andExpect(status().isNoContent());
    assertEquals(
        0,
        db.queryForObject(
            "SELECT COUNT(*) FROM request_history WHERE request_id=?", Integer.class, id));
  }

  @Test
  void validatesAssigneeAndRequiresAssignmentToStart() throws Exception {
    long id = create();
    workflow(id, "role-admin", "검토중", uid("role-owner"), 0).andExpect(status().isBadRequest());
    workflow(id, "role-admin", "검토중", null, 0).andExpect(status().isOk());
    workflow(id, "role-admin", "진행중", null, 1).andExpect(status().isBadRequest());
  }

  @Test
  void adminCanListUsersWithoutPasswordAndSeeAllRequests() throws Exception {
    long id = create();
    mvc.perform(get("/api/requests/" + id).with(user("role-admin")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.canAssign").value(true));
    var result =
        mvc.perform(get("/api/users").with(user("role-admin")))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
    assertFalse(result.contains("password"));
    assertFalse(result.contains("unused-test-hash"));
    mvc.perform(get("/api/auth/me").with(user("role-admin")))
        .andExpect(jsonPath("$.role").value("ADMIN"));
  }

  ResultActions review(
      long id, String who, String decision, Integer rating, String comment, int version)
      throws Exception {
    Map<String, Object> b = new LinkedHashMap<>();
    b.put("decision", decision);
    b.put("rating", rating);
    b.put("comment", comment);
    b.put("version", version);
    return mvc.perform(
        post("/api/requests/" + id + "/review")
            .with(user(who))
            .with(csrf())
            .contentType("application/json")
            .content(json.writeValueAsString(b)));
  }

  @Test
  void requesterReworksSameRequestThenRatesSecondCompletion() throws Exception {
    long id = create();
    review(id, "role-owner", "ACCEPT", 5, "좋습니다", 0).andExpect(status().isConflict());
    workflow(id, "role-admin", "검토중", uid("role-dev"), 0).andExpect(status().isOk());
    workflow(id, "role-dev", "진행중", uid("role-dev"), 1).andExpect(status().isOk());
    workflow(id, "role-dev", "완료", uid("role-dev"), 2)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.completionRound").value(1))
        .andExpect(jsonPath("$.canReview").value(false));
    mvc.perform(get("/api/requests/" + id).with(user("role-owner")))
        .andExpect(jsonPath("$.canReview").value(true));
    review(id, "role-other", "REWORK", null, "다시 검토해주세요", 3).andExpect(status().isNotFound());
    review(id, "role-dev", "REWORK", null, "다시 검토해주세요", 3).andExpect(status().isForbidden());
    review(id, "role-owner", "REWORK", null, "짧음", 3).andExpect(status().isBadRequest());
    review(id, "role-owner", "REWORK", null, "부서명과 조직코드를 다시 확인해주세요", 3)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("검토중"))
        .andExpect(jsonPath("$.requestNumber").value(String.format("CSR-%06d", id)))
        .andExpect(jsonPath("$.reviews[0].decision").value("REWORK"));
    review(id, "role-owner", "REWORK", null, "같은 차수 중복 보완 요청", 4).andExpect(status().isConflict());
    workflow(id, "role-dev", "진행중", uid("role-dev"), 4).andExpect(status().isOk());
    workflow(id, "role-dev", "완료", uid("role-dev"), 5)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.completionRound").value(2));
    review(id, "role-owner", "ACCEPT", 0, "", 6).andExpect(status().isBadRequest());
    review(id, "role-owner", "ACCEPT", 5, "재작업 결과가 좋습니다", 6)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.reviews[0].round").value(2))
        .andExpect(jsonPath("$.reviews[0].rating").value(5))
        .andExpect(jsonPath("$.reviews[1].round").value(1))
        .andExpect(jsonPath("$.canReview").value(false));
    review(id, "role-owner", "ACCEPT", 4, "중복", 7).andExpect(status().isConflict());
    workflow(id, "role-admin", "검토중", uid("role-dev"), 7).andExpect(status().isConflict());
    mvc.perform(get("/api/requests").with(user("role-admin")))
        .andExpect(jsonPath("$[0].satisfactionRating").value(5));
    assertEquals(
        2,
        db.queryForObject(
            "SELECT COUNT(*) FROM request_review WHERE request_id=?", Integer.class, id));
  }

  @Test
  void reviewRequiresCsrfAndRejectsForgedRating() throws Exception {
    long id = create();
    workflow(id, "role-admin", "검토중", uid("role-dev"), 0).andExpect(status().isOk());
    workflow(id, "role-dev", "진행중", uid("role-dev"), 1).andExpect(status().isOk());
    workflow(id, "role-dev", "완료", uid("role-dev"), 2).andExpect(status().isOk());
    mvc.perform(
            post("/api/requests/" + id + "/review")
                .with(user("role-owner"))
                .contentType("application/json")
                .content(
                    json.writeValueAsString(
                        Map.of("decision", "ACCEPT", "rating", 5, "comment", "", "version", 3))))
        .andExpect(status().isForbidden());
    review(id, "role-owner", "REWORK", 5, "보완 요청에 점수를 넣으면 안 됩니다", 3)
        .andExpect(status().isBadRequest());
    review(id, "role-owner", "ACCEPT", 6, "", 3).andExpect(status().isBadRequest());
  }
}
