package com.group.csr;

import jakarta.servlet.http.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
  private final UserDetailsService users;
  private final PasswordEncoder encoder;
  private final SecurityContextRepository repo;
  private final JdbcTemplate db;

  public AuthController(
      UserDetailsService users,
      PasswordEncoder encoder,
      SecurityContextRepository repo,
      JdbcTemplate db) {
    this.users = users;
    this.encoder = encoder;
    this.repo = repo;
    this.db = db;
  }

  record Login(
      @NotBlank @Size(max = 80) String username, @NotBlank @Size(max = 200) String password) {}

  record PasswordChange(
      @NotBlank String currentPassword, @NotBlank @Size(min = 10, max = 72) String newPassword) {}

  @GetMapping("/csrf")
  public Map<String, String> csrf(CsrfToken token) {
    return Map.of("token", token.getToken(), "headerName", token.getHeaderName());
  }

  @PostMapping("/login")
  public Map<String, Object> login(
      @Valid @RequestBody Login body, HttpServletRequest request, HttpServletResponse response) {
    UserDetails user;
    try {
      user = users.loadUserByUsername(body.username());
    } catch (UsernameNotFoundException ex) {
      throw invalid();
    }
    if (!encoder.matches(body.password(), user.getPassword())) throw invalid();
    if (request.getSession(false) != null) request.changeSessionId();
    var context = SecurityContextHolder.createEmptyContext();
    context.setAuthentication(
        UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities()));
    SecurityContextHolder.setContext(context);
    repo.saveContext(context, request, response);
    new HttpSessionCsrfTokenRepository().saveToken(null, request, response);
    return profile(user.getUsername());
  }

  @GetMapping("/me")
  public Map<String, Object> me(Authentication auth) {
    return profile(auth.getName());
  }

  @PostMapping("/change-password")
  public Map<String, Object> changePassword(
      Authentication auth, @Valid @RequestBody PasswordChange body) {
    if (body.newPassword().getBytes(StandardCharsets.UTF_8).length > 72)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "새 비밀번호는 UTF-8 기준 72바이트 이하여야 합니다.");
    String oldHash =
        db.queryForObject(
            "SELECT password_hash FROM portal_user WHERE username=?", String.class, auth.getName());
    if (!encoder.matches(body.currentPassword(), oldHash))
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "현재 비밀번호가 올바르지 않습니다.");
    if (encoder.matches(body.newPassword(), oldHash))
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "현재 비밀번호와 다른 비밀번호를 입력해주세요.");
    int updated =
        db.update(
            "UPDATE portal_user SET password_hash=?,must_change_password=FALSE WHERE username=? AND"
                + " password_hash=?",
            encoder.encode(body.newPassword()),
            auth.getName(),
            oldHash);
    if (updated != 1)
      throw new ResponseStatusException(HttpStatus.CONFLICT, "비밀번호가 변경되었습니다. 다시 시도해주세요.");
    return profile(auth.getName());
  }

  private Map<String, Object> profile(String username) {
    return db.queryForMap(
        "SELECT id,username,display_name AS \"displayName\",company,role,must_change_password AS"
            + " \"mustChangePassword\" FROM portal_user WHERE username=?",
        username);
  }

  private ResponseStatusException invalid() {
    return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "아이디 또는 비밀번호가 올바르지 않습니다.");
  }
}
