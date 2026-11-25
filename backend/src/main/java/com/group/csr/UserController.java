package com.group.csr;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/users")
public class UserController {
  private final JdbcTemplate db;
  private final PortalAccess access;
  private final PasswordEncoder encoder;

  public UserController(JdbcTemplate db, PortalAccess access, PasswordEncoder encoder) {
    this.db = db;
    this.access = access;
    this.encoder = encoder;
  }

  public record NewUser(
      @NotBlank @Pattern(regexp = "[a-z0-9][a-z0-9._-]{2,79}") String username,
      @NotBlank @Size(max = 100) String displayName,
      @NotBlank @Size(max = 90) String department,
      @NotBlank @Pattern(regexp = "REQUESTER|DEVELOPER|ADMIN") String role,
      @NotBlank @Size(min = 10, max = 72) String password) {}

  @GetMapping
  public List<Map<String, Object>> list(Authentication auth) {
    access.require(access.actor(auth).admin());
    return db.queryForList(
        "SELECT id,username,display_name AS \"displayName\",company,role FROM portal_user ORDER BY"
            + " role,display_name");
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public Map<String, Object> create(Authentication auth, @Valid @RequestBody NewUser body) {
    access.require(access.actor(auth).admin());
    if (body.password().getBytes(StandardCharsets.UTF_8).length > 72)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "비밀번호는 UTF-8 기준 72바이트 이하여야 합니다.");
    try {
      Long id =
          db.queryForObject(
              "INSERT INTO"
                  + " portal_user(username,password_hash,display_name,company,role,must_change_password)"
                  + " VALUES (?,?,?,?,?,TRUE) RETURNING id",
              Long.class,
              body.username(),
              encoder.encode(body.password()),
              body.displayName().trim(),
              body.department().trim(),
              body.role());
      return db.queryForMap(
          "SELECT id,username,display_name AS \"displayName\",company,role FROM portal_user WHERE"
              + " id=?",
          id);
    } catch (DuplicateKeyException ex) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "이미 사용 중인 아이디입니다.");
    }
  }
}
