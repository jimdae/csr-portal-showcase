package com.group.csr;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class PortalAccess {
  private final JdbcTemplate db;

  public PortalAccess(JdbcTemplate db) {
    this.db = db;
  }

  public record Actor(long id, String role) {
    public boolean admin() {
      return role.equals("ADMIN");
    }

    public boolean developer() {
      return role.equals("DEVELOPER");
    }

    public boolean canCreate() {
      return !developer();
    }
  }

  // Read the current DB role on each request, including sessions created before a role change.
  public Actor actor(Authentication auth) {
    return db
        .query(
            "SELECT id,role FROM portal_user WHERE username=?",
            (rs, n) -> new Actor(rs.getLong(1), rs.getString(2)),
            auth.getName())
        .stream()
        .findFirst()
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "다시 로그인해주세요."));
  }

  public void require(boolean allowed) {
    if (!allowed) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "이 작업을 수행할 권한이 없습니다.");
  }
}
