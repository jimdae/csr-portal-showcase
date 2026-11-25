package com.group.csr;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.regex.Pattern;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

@Service
@ConditionalOnProperty(name = "app.ai.provider", havingValue = "mock", matchIfMissing = true)
public class MockAnalysisService implements AnalysisService {
  public RequestData analyze(String text, String username) {
    String clean = text.strip();
    String title = clean.lines().findFirst().orElse(clean);
    title = title.length() > 75 ? title.substring(0, 75) + "…" : title;
    String type = "기능개선";
    if (Pattern.compile("오류|에러|장애|안돼|안 돼").matcher(clean).find()) type = "오류수정";
    else if (Pattern.compile("신규|새로운|새 시스템").matcher(clean).find()) type = "신규개발";
    else if (Pattern.compile("데이터|추출|통계").matcher(clean).find()) type = "데이터요청";
    String system = "확인 필요";
    for (String s : new String[] {"ERP", "CRM", "인사", "회계", "그룹웨어", "전자결재", "포털"})
      if (clean.toLowerCase().contains(s.toLowerCase())) {
        system = s;
        break;
      }
    String urgency =
        Pattern.compile("긴급|중단|마비").matcher(clean).find()
            ? "긴급"
            : Pattern.compile("지연|불가|장애").matcher(clean).find() ? "높음" : "보통";
    LocalDate date = null;
    var matcher = Pattern.compile("\\b(20[0-9]{2}-[0-9]{2}-[0-9]{2})\\b").matcher(clean);
    if (matcher.find())
      try {
        date = LocalDate.parse(matcher.group(1));
      } catch (DateTimeParseException ignored) {
      }
    return new RequestData(
        clean, title, type, system, clean, "요청자가 업무 영향 범위와 대상 인원을 확인해주세요.", urgency, date, "접수", 0);
  }
}
