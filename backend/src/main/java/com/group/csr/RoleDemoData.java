package com.group.csr;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Order(10)
@ConditionalOnProperty(name = "app.demo.enabled", havingValue = "true")
public class RoleDemoData implements ApplicationRunner {
  private final JdbcTemplate db;
  private final PasswordEncoder encoder;
  private final String password;

  public RoleDemoData(
      JdbcTemplate db, PasswordEncoder encoder, @Value("${app.demo.password}") String password) {
    this.db = db;
    this.encoder = encoder;
    this.password = password;
  }

  @Override
  @Transactional
  public void run(ApplicationArguments args) {
    if (password.length() < 10
        || password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72)
      throw new IllegalStateException("Demo password must be >=10 characters and <=72 UTF-8 bytes");
    String[][] users = {
      {"kim.finance", "김서연", "재무기획팀", "REQUESTER"},
      {"lee.hr", "이민준", "인사운영팀", "REQUESTER"},
      {"park.sales", "박지우", "영업지원팀", "REQUESTER"},
      {"choi.dev", "최도윤", "업무개발팀", "DEVELOPER"},
      {"jung.dev", "정하린", "플랫폼개발팀", "DEVELOPER"},
      {"admin", "한수진", "IT서비스관리팀", "ADMIN"}
    };
    for (String[] u : users) {
      if (db.queryForObject(
              "SELECT COUNT(*) FROM portal_user WHERE username=?", Integer.class, u[0])
          > 0) continue;
      db.update(
          "INSERT INTO portal_user(username,password_hash,display_name,company,role) VALUES"
              + " (?,?,?,?,?)",
          u[0],
          encoder.encode(password),
          u[1],
          u[2],
          u[3]);
    }
    // Existing users/passwords/requests are preserved; create seed requests only once per new
    // requester.
    String[][] samples = {
      {"kim.finance", "ERP 정산 보고서 부서별 집계 개선", "ERP", "기능개선", "검토중", "높음", "choi.dev"},
      {"lee.hr", "인사 포털 휴가 조회 오류", "인사", "오류수정", "진행중", "높음", "jung.dev"},
      {"park.sales", "CRM 신규 고객 등록 화면 개선", "CRM", "기능개선", "접수", "보통", ""}
    };
    // A marker prevents re-seeding after the user intentionally deletes sample requests.
    if (db.queryForObject(
            "SELECT COUNT(*) FROM portal_seed_marker WHERE name='role-samples-v2'", Integer.class)
        > 0) return;
    for (String[] s : samples) {
      long owner =
          db.queryForObject("SELECT id FROM portal_user WHERE username=?", Long.class, s[0]);
      Long assignee =
          s[6].isBlank()
              ? null
              : db.queryForObject("SELECT id FROM portal_user WHERE username=?", Long.class, s[6]);
      long id =
          db.queryForObject(
              "INSERT INTO"
                  + " development_request(owner_id,original_text,title,request_type,target_system,description,business_impact,urgency,status,assignee_id)"
                  + " VALUES (?,?,?,?,?,?,?,?,?,?) RETURNING id",
              Long.class,
              owner,
              s[1] + " 요청드립니다.",
              s[1],
              s[3],
              s[2],
              s[1] + "이 필요합니다. 현재 업무 흐름을 확인하고 개선해주세요.",
              "해당 부서 업무 처리 시간 증가",
              s[5],
              s[4],
              assignee);
      db.update(
          "INSERT INTO request_history(request_id,actor_id,action,to_status,note) VALUES"
              + " (?,?,'CREATED',?,'역할별 기능 확인용 예시 의뢰')",
          id,
          owner,
          s[4]);
    }
    db.update("INSERT INTO portal_seed_marker(name) VALUES ('role-samples-v2')");
  }
}
