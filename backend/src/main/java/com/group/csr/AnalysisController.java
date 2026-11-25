package com.group.csr;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/analysis")
public class AnalysisController {
  private final AnalysisService service;
  private final PortalAccess access;
  private final String provider, model, key;

  public AnalysisController(
      AnalysisService service,
      PortalAccess access,
      @Value("${app.ai.provider}") String provider,
      @Value("${app.ai.gemini.model:gemini-2.5-flash}") String model,
      @Value("${app.ai.gemini.api-key:}") String key) {
    this.service = service;
    this.access = access;
    this.provider = provider;
    this.model = model;
    this.key = key;
  }

  record Input(@NotBlank @Size(min = 10, max = 10000) String text) {}

  @GetMapping
  public Map<String, Object> info() {
    return Map.of(
        "provider",
        provider,
        "model",
        provider.equals("gemini") ? model : "",
        "configured",
        !provider.equals("gemini") || !key.isBlank());
  }

  @PostMapping
  public RequestData analyze(@Valid @RequestBody Input input, Authentication auth) {
    access.require(access.actor(auth).canCreate());
    return service.analyze(input.text(), auth.getName());
  }
}
