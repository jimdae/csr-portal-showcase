package com.group.csr;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.demo.enabled", havingValue = "true")
public class DemoData implements ApplicationRunner {
  private final JdbcTemplate db;
  private final PasswordEncoder encoder;
  private final String password;

  public DemoData(
      JdbcTemplate db, PasswordEncoder encoder, @Value("${app.demo.password}") String password) {
    this.db = db;
    this.encoder = encoder;
    this.password = password;
  }

  public void run(ApplicationArguments args) {
    if (password.length() < 10)
      throw new IllegalStateException("DEMO_PASSWORD must have at least 10 characters");
    if (db.queryForObject("SELECT COUNT(*) FROM portal_user WHERE username='demo'", Integer.class)
        > 0) return;
    db.update(
        "INSERT INTO portal_user(username,password_hash,display_name,company) VALUES (?,?,?,?)",
        "demo",
        encoder.encode(password),
        "김업무",
        "디지털전략팀");
    Long owner = db.queryForObject("SELECT id FROM portal_user WHERE username='demo'", Long.class);
    String[][] samples = {
      {"전자결재 승인 알림 개선", "기능개선", "전자결재", "진행중", "보통"},
      {"ERP 월말 정산 데이터 추출", "데이터요청", "ERP", "검토중", "높음"},
      {"인사 포털 휴가 조회 오류 수정", "오류수정", "인사", "완료", "보통"}
    };
    for (String[] s : samples)
      db.update(
          "INSERT INTO"
              + " development_request(owner_id,original_text,title,request_type,target_system,description,business_impact,urgency,status)"
              + " VALUES (?,?,?,?,?,?,?,?,?)",
          owner,
          s[0] + " 요청드립니다.",
          s[0],
          s[1],
          s[2],
          s[0] + "이 필요합니다. 현재 사용 흐름을 검토하고 개선해주세요.",
          "관련 부서 업무 효율 개선",
          s[4],
          s[3]);
  }
}
