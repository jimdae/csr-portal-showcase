package com.group.csr;

import com.fasterxml.jackson.databind.*;
import jakarta.validation.Validator;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
@ConditionalOnProperty(name = "app.ai.provider", havingValue = "dify")
public class RestAnalysisService implements AnalysisService {
  private final String url, key;
  private final ObjectMapper mapper;
  private final Validator validator;
  private final HttpClient client =
      HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

  public RestAnalysisService(
      @Value("${app.ai.url}") String url,
      @Value("${app.ai.api-key}") String key,
      ObjectMapper mapper,
      Validator validator) {
    this.url = url;
    this.key = key;
    this.mapper = mapper;
    this.validator = validator;
  }

  public RequestData analyze(String text, String username) {
    try {
      if (url.isBlank() || key.isBlank())
        throw new IllegalStateException("Missing AI configuration");
      String body =
          mapper.writeValueAsString(
              Map.of(
                  "inputs",
                  Map.of("request_text", text),
                  "response_mode",
                  "blocking",
                  "user",
                  username));
      var request =
          HttpRequest.newBuilder(URI.create(url))
              .timeout(Duration.ofSeconds(45))
              .header("Authorization", "Bearer " + key)
              .header("Content-Type", "application/json")
              .POST(HttpRequest.BodyPublishers.ofString(body))
              .build();
      var response = client.send(request, HttpResponse.BodyHandlers.ofString());
      if (response.statusCode() / 100 != 2) throw new IllegalStateException("AI request failed");
      JsonNode output = mapper.readTree(response.body()).path("data").path("outputs");
      if (output.has("result")) output = output.get("result");
      if (output.isTextual()) output = mapper.readTree(output.asText());
      var d = mapper.treeToValue(output, RequestData.class);
      var normalized =
          new RequestData(
              text,
              d.title(),
              d.requestType(),
              d.targetSystem(),
              d.description(),
              d.businessImpact(),
              d.urgency(),
              d.desiredDate(),
              "접수",
              0);
      if (!validator.validate(normalized).isEmpty())
        throw new IllegalStateException("Invalid AI output");
      return normalized;
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw unavailable();
    } catch (Exception e) {
      throw unavailable();
    }
  }

  private ResponseStatusException unavailable() {
    return new ResponseStatusException(
        HttpStatus.BAD_GATEWAY, "AI 분석 서비스 응답을 확인할 수 없습니다. 잠시 후 재시도하거나 직접 작성해주세요.");
  }
}
