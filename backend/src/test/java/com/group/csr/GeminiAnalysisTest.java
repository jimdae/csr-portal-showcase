package com.group.csr;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.*;
import com.sun.net.httpserver.HttpServer;
import jakarta.validation.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.web.server.ResponseStatusException;

class GeminiAnalysisTest {
  HttpServer server;
  ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();
  ValidatorFactory factory;
  AtomicReference<String> captured = new AtomicReference<>(), keyHeader = new AtomicReference<>();
  String response;
  int code = 200;

  @BeforeEach
  void start() throws Exception {
    factory = Validation.buildDefaultValidatorFactory();
    server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    response = wrap(valid(), "STOP");
    server.createContext(
        "/models/test-model:generateContent",
        ex -> {
          captured.set(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
          keyHeader.set(ex.getRequestHeaders().getFirst("x-goog-api-key"));
          byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
          ex.sendResponseHeaders(code, bytes.length);
          ex.getResponseBody().write(bytes);
          ex.close();
        });
    server.start();
  }

  @AfterEach
  void stop() {
    server.stop(0);
    factory.close();
  }

  GeminiAnalysisService service(String key) {
    return new GeminiAnalysisService(
        key,
        "test-model",
        "http://127.0.0.1:" + server.getAddress().getPort(),
        2,
        mapper,
        factory.getValidator());
  }

  Map<String, Object> valid() {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("title", "정산 오류 수정");
    m.put("requestType", "오류수정");
    m.put("targetSystem", "ERP");
    m.put("description", "엑셀 부서명 누락 현상을 수정해주세요.");
    m.put("businessImpact", "정산 업무 지연");
    m.put("urgency", "높음");
    m.put("desiredDate", "2026-12-31");
    return m;
  }

  String wrap(Object fields, String finish) throws Exception {
    return mapper.writeValueAsString(
        Map.of(
            "candidates",
            List.of(
                Map.of(
                    "finishReason",
                    finish,
                    "content",
                    Map.of("parts", List.of(Map.of("text", mapper.writeValueAsString(fields))))))));
  }

  @Test
  void sendsSchemaAndMapsSevenFieldsWithoutLeakingIdentity() throws Exception {
    String original = "ERP 오류로 정산 작업이 지연됩니다. 2026-12-31까지 수정해주세요.";
    var d = service("private-test-key").analyze(original, "private-username");
    assertEquals(original, d.originalText());
    assertEquals("ERP", d.targetSystem());
    assertEquals("2026-12-31", d.desiredDate().toString());
    assertEquals("접수", d.status());
    assertEquals("private-test-key", keyHeader.get());
    assertFalse(captured.get().contains("private-username"));
    assertFalse(captured.get().contains("private-test-key"));
    assertEquals(
        7,
        mapper
            .readTree(captured.get())
            .path("generationConfig")
            .path("responseSchema")
            .path("required")
            .size());
  }

  @Test
  void allowsUnknownDate() throws Exception {
    var v = valid();
    v.put("desiredDate", null);
    response = wrap(v, "STOP");
    assertNull(service("key").analyze("원문 의뢰 내용입니다.", "user").desiredDate());
  }

  @Test
  void missingKeyFailsWithoutNetwork() {
    var e =
        assertThrows(
            ResponseStatusException.class, () -> service("").analyze("원문 의뢰 내용입니다.", "user"));
    assertEquals(503, e.getStatusCode().value());
    assertNull(captured.get());
  }

  @ParameterizedTest
  @ValueSource(ints = {400, 401, 403, 404, 429, 500})
  void handlesUpstreamFailuresWithoutExposingResponse(int status) {
    code = status;
    response = "upstream contains private-test-key";
    var e =
        assertThrows(
            ResponseStatusException.class,
            () -> service("private-test-key").analyze("원문 의뢰 내용입니다.", "user"));
    assertEquals(status == 429 ? 429 : 502, e.getStatusCode().value());
    assertFalse(e.getReason().contains("private-test-key"));
  }

  @Test
  void rejectsTruncatedAndBlockedResponse() throws Exception {
    response = wrap(valid(), "MAX_TOKENS");
    assertEquals(
        502,
        assertThrows(
                ResponseStatusException.class, () -> service("key").analyze("원문 의뢰 내용입니다.", "user"))
            .getStatusCode()
            .value());
    response = "{\"promptFeedback\":{\"blockReason\":\"SAFETY\"}}";
    assertThrows(
        ResponseStatusException.class, () -> service("key").analyze("원문 의뢰 내용입니다.", "user"));
  }

  @Test
  void rejectsInvalidEnumDateAndUnexpectedFields() throws Exception {
    for (String field : List.of("urgency", "desiredDate", "role")) {
      var v = valid();
      v.put(field, "invalid");
      response = wrap(v, "STOP");
      assertThrows(
          ResponseStatusException.class, () -> service("key").analyze("원문 의뢰 내용입니다.", "user"));
    }
  }

  @Test
  void rejectsMalformedJson() {
    response = "not json";
    assertThrows(
        ResponseStatusException.class, () -> service("key").analyze("원문 의뢰 내용입니다.", "user"));
  }
}
