package com.group.csr;

import jakarta.validation.constraints.*;
import java.time.LocalDate;

public record RequestData(
    @NotBlank @Size(max = 10000) String originalText,
    @NotBlank @Size(max = 150) String title,
    @NotNull @Pattern(regexp = "신규개발|기능개선|오류수정|데이터요청|기타") String requestType,
    @NotBlank @Size(max = 100) String targetSystem,
    @NotBlank @Size(max = 10000) String description,
    @NotBlank @Size(max = 2000) String businessImpact,
    @NotNull @Pattern(regexp = "낮음|보통|높음|긴급") String urgency,
    LocalDate desiredDate,
    @NotNull @Pattern(regexp = "접수|검토중|진행중|완료|보류") String status,
    @Min(0) int version) {}
