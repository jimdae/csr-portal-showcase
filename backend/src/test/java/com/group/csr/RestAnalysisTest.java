package com.group.csr;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import jakarta.validation.Validation;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class RestAnalysisTest {
  private RestAnalysisService service(HttpServer server) {
    return new RestAnalysisService(
        "http://127.0.0.1:" + server.getAddress().getPort() + "/run",
        "test-key",
        new ObjectMapper().findAndRegisterModules(),
        Validation.buildDefaultValidatorFactory().getValidator());
  }

  @Test
  void mapsDifyOutputAndPreservesOriginal() throws Exception {
    var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext(
        "/run",
        exchange -> {
          byte[] body =
              "{\"data\":{\"outputs\":{\"title\":\"분석 제목\",\"requestType\":\"기능개선\",\"targetSystem\":\"ERP\",\"description\":\"분석 내용\",\"businessImpact\":\"업무 영향\",\"urgency\":\"보통\",\"desiredDate\":\"2026-12-31\"}}}"
                  .getBytes(StandardCharsets.UTF_8);
          exchange.sendResponseHeaders(200, body.length);
          exchange.getResponseBody().write(body);
          exchange.close();
        });
    server.start();
    try {
      var d = service(server).analyze("사용자가 입력한 원문 요청", "demo");
      assertEquals("분석 제목", d.title());
      assertEquals("사용자가 입력한 원문 요청", d.originalText());
      assertEquals("접수", d.status());
    } finally {
      server.stop(0);
    }
  }

  @Test
  void rejectsMalformedOutput() throws Exception {
    var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext(
        "/run",
        exchange -> {
          byte[] body = "{\"data\":{\"outputs\":{}}}".getBytes(StandardCharsets.UTF_8);
          exchange.sendResponseHeaders(200, body.length);
          exchange.getResponseBody().write(body);
          exchange.close();
        });
    server.start();
    try {
      assertEquals(
          502,
          assertThrows(
                  ResponseStatusException.class, () -> service(server).analyze("요청 원문입니다.", "demo"))
              .getStatusCode()
              .value());
    } finally {
      server.stop(0);
    }
  }
}
