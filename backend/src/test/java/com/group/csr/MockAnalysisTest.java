package com.group.csr;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class MockAnalysisTest {
  private final MockAnalysisService service = new MockAnalysisService();

  @Test
  void recognizesSystemTypeUrgencyAndDate() {
    var d = service.analyze("ERP 오류 때문에 업무가 중단되었습니다. 2026-12-31까지 고쳐주세요.", "demo");
    assertEquals("ERP", d.targetSystem());
    assertEquals("오류수정", d.requestType());
    assertEquals("긴급", d.urgency());
    assertEquals("2026-12-31", d.desiredDate().toString());
  }

  @Test
  void handlesUnknownAndInvalidDate() {
    var d = service.analyze("새로운 시스템을 2026-99-99까지 만들어주세요.", "demo");
    assertNull(d.desiredDate());
    assertEquals("확인 필요", d.targetSystem());
    assertEquals("신규개발", d.requestType());
  }
}
