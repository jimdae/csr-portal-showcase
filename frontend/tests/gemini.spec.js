import { test, expect } from "@playwright/test";
import { login, cleanRequest } from "./helpers";
test.describe("live Gemini integration", () => {
  test.skip(
    process.env.LIVE_GEMINI !== "true",
    "Explicit LIVE_GEMINI=true required for real billable API calls",
  );
  for (const scenario of [
    {
      name: "explicit date and system",
      text: "ERP 월말 정산 자료를 엑셀로 내려받으면 부서명이 누락됩니다. 정산 담당자 60명이 수작업으로 입력하느라 업무가 지연됩니다. 부서명이 정상 출력되도록 2026-12-31까지 수정해주세요.",
      system: "ERP",
      date: "2026-12-31",
    },
    {
      name: "unknown deadline stays empty",
      text: "인사 포털에서 휴가 내역을 조회하면 오류가 발생해 직원들이 휴가 잔여일을 확인할 수 없습니다. 조회 오류를 수정해주세요. 희망완료일은 아직 정하지 않았습니다.",
      system: "인사",
      date: "",
    },
  ]) {
    test(scenario.name, async ({ page }) => {
      test.setTimeout(90000);
      let id;
      try {
        await login(page, "kim.finance");
        await page.goto("/requests/new");
        await expect(page.getByText(/Gemini 분석 ·/)).toBeVisible();
        await page.getByLabel("원문 요청").fill(scenario.text);
        const responsePromise = page.waitForResponse(
          (r) =>
            r.url().endsWith("/api/analysis") &&
            r.request().method() === "POST",
          { timeout: 60000 },
        );
        await page.getByRole("button", { name: "AI 분석하기" }).click();
        const response = await responsePromise;
        const result = await response.json();
        expect(response.status(), JSON.stringify(result)).toBe(200);
        await expect(page.getByRole("status")).toContainText("분석 결과");
        await expect(page.getByLabel("대상 시스템")).toHaveValue(
          new RegExp(scenario.system, "i"),
        );
        await expect(page.getByLabel("희망완료일")).toHaveValue(scenario.date);
        await expect(page.getByLabel("제목", { exact: false })).not.toHaveValue(
          "",
        );
        expect(result.originalText).toBe(scenario.text);
        expect([
          "신규개발",
          "기능개선",
          "오류수정",
          "데이터요청",
          "기타",
        ]).toContain(result.requestType);
        await page.screenshot({
          path: "test-results/gemini-" + scenario.system + ".png",
          fullPage: true,
        });
        const title = "LIVE Gemini " + scenario.name + " " + Date.now();
        await page.getByLabel("제목", { exact: false }).fill(title);
        await page
          .getByRole("button", { name: "개발의뢰 접수", exact: true })
          .click();
        await expect(page.getByRole("heading", { name: title })).toBeVisible();
        id = page.url().split("/").pop();
        await page.reload();
        await expect(page.getByRole("heading", { name: title })).toBeVisible();
        await expect(
          page.getByText(scenario.text, { exact: true }),
        ).toBeVisible();
      } finally {
        await cleanRequest(id);
      }
    });
  }
});
