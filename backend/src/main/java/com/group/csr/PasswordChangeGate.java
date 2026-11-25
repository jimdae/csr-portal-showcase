package com.group.csr;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Component
public class PasswordChangeGate implements HandlerInterceptor, WebMvcConfigurer {
  private final JdbcTemplate db;

  public PasswordChangeGate(JdbcTemplate db) {
    this.db = db;
  }

  @Override
  public void addInterceptors(InterceptorRegistry registry) {
    registry
        .addInterceptor(this)
        .addPathPatterns("/api/**")
        .excludePathPatterns(
            "/api/auth/csrf",
            "/api/auth/login",
            "/api/auth/me",
            "/api/auth/change-password",
            "/api/auth/logout");
  }

  @Override
  public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
      throws Exception {
    Authentication auth = SecurityContextHolder.getContext().getAuthentication();
    if (auth == null || !auth.isAuthenticated()) return true;
    Boolean required =
        db.queryForObject(
            "SELECT must_change_password FROM portal_user WHERE username=?",
            Boolean.class,
            auth.getName());
    if (!Boolean.TRUE.equals(required)) return true;
    response.setStatus(403);
    response.setContentType("application/json;charset=UTF-8");
    response
        .getWriter()
        .write("{\"code\":\"PASSWORD_CHANGE_REQUIRED\",\"message\":\"비밀번호를 먼저 변경해주세요.\"}");
    return false;
  }
}
