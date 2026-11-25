import { test, expect } from "@playwright/test";
import { login, logout, manualForm, cleanRequest, password } from "./helpers";
test("login rejects wrong password and logout protects pages", async ({
  page,
}) => {
  await page.goto("/");
  await expect(page).toHaveURL(/login/);
  await page.screenshot({ path: "test-results/login.png", fullPage: true });
  await page.getByLabel("아이디", { exact: true }).fill("kim.finance");
  await page.getByLabel("비밀번호", { exact: true }).fill("incorrect");
  await page.getByRole("button", { name: "로그인", exact: true }).click();
  await expect(page.getByRole("alert")).toContainText("올바르지");
  await page.getByLabel("비밀번호", { exact: true }).fill(password);
  await page.getByRole("button", { name: "로그인", exact: true }).click();
  await expect(page.getByRole("heading", { name: /좋은 하루/ })).toBeVisible();
  await expect(
    page.getByRole("link", { name: "사용자 · 권한", exact: true }),
  ).toHaveCount(0);
  await page.screenshot({
    path: "test-results/requester-dashboard.png",
    fullPage: true,
  });
  await logout(page);
  await page.goto("/requests");
  await expect(page).toHaveURL(/login/);
});
test("requester → admin assignment → assigned developer → requester result", async ({
  page,
}) => {
  test.setTimeout(60000);
  let id;
  const errors = [];
  page.on("pageerror", (e) => errors.push(e.message));
  const title = "E2E 권한 의뢰 " + Date.now();
  try {
    await login(page, "kim.finance");
    await manualForm(page, title);
    await page.screenshot({
      path: "test-results/request-form.png",
      fullPage: true,
    });
    await page
      .getByRole("button", { name: "개발의뢰 접수", exact: true })
      .click();
    await expect(
      page.getByRole("heading", { name: title, exact: true }),
    ).toBeVisible();
    id = page.url().split("/").pop();
    const detail = "/requests/" + id;
    await page.getByRole("link", { name: "의뢰 수정", exact: true }).click();
    await expect(
      page.getByRole("combobox", { name: "처리 상태", exact: true }),
    ).toHaveCount(0);
    await page.getByLabel("업무영향도").fill("회귀 검증: 정산 담당자 60명");
    await page.getByRole("button", { name: "변경사항 저장" }).click();
    await expect(page.getByText("회귀 검증: 정산 담당자 60명")).toBeVisible();
    await page.reload();
    await expect(
      page.getByRole("heading", { name: title, exact: true }),
    ).toBeVisible();
    await logout(page);
    await login(page, "lee.hr");
    await page.goto(detail);
    await expect(page.getByRole("alert")).toContainText("찾을 수");
    await logout(page);
    await login(page, "admin");
    await page
      .getByRole("link", { name: "사용자 · 권한", exact: true })
      .click();
    await expect(
      page.getByRole("cell", { name: "choi.dev", exact: true }),
    ).toBeVisible();
    await page.screenshot({
      path: "test-results/admin-users.png",
      fullPage: true,
    });
    await page.goto("/requests");
    await page.getByLabel("의뢰 검색").fill(title);
    await page.getByRole("link", { name: title, exact: true }).click();
    await page
      .getByLabel("개발담당자 배정")
      .selectOption({ label: "최도윤 · 업무개발팀" });
    await page.getByLabel("처리 상태", { exact: true }).selectOption("검토중");
    await page.getByLabel("처리 메모").fill("업무개발팀 검토 요청");
    await page.getByRole("button", { name: "처리 내용 저장" }).click();
    await expect(page.getByRole("status")).toContainText("저장");
    await page.screenshot({
      path: "test-results/admin-assignment.png",
      fullPage: true,
    });
    await logout(page);
    await login(page, "jung.dev");
    await page.goto(detail);
    await expect(page.getByRole("alert")).toContainText("찾을 수");
    await logout(page);
    await login(page, "choi.dev");
    await expect(
      page.getByRole("link", { name: "새 개발의뢰", exact: true }),
    ).toHaveCount(0);
    await page.goto(detail);
    await expect(
      page.getByRole("link", { name: "의뢰 수정", exact: true }),
    ).toHaveCount(0);
    await expect(page.getByRole("button", { name: "의뢰 삭제" })).toHaveCount(
      0,
    );
    await page.getByLabel("처리 상태", { exact: true }).selectOption("진행중");
    await page.getByLabel("처리 메모").fill("부서명 매핑 수정 착수");
    await page.getByRole("button", { name: "처리 내용 저장" }).click();
    await expect(page.getByRole("status")).toContainText("저장");
    await expect(page.locator(".detail-top .badge")).toHaveText("진행중");
    await page.getByLabel("처리 상태", { exact: true }).selectOption("완료");
    await page.getByLabel("처리 메모").fill("수정 및 업무 담당자 확인 완료");
    await page.getByRole("button", { name: "처리 내용 저장" }).click();
    await expect(page.getByRole("status")).toContainText("저장");
    await page.screenshot({
      path: "test-results/developer-completed.png",
      fullPage: true,
    });
    await logout(page);
    await login(page, "kim.finance");
    await page.goto(detail);
    await expect(page.getByText("수정 및 업무 담당자 확인 완료")).toBeVisible();
    await expect(
      page.getByRole("link", { name: "의뢰 수정", exact: true }),
    ).toHaveCount(0);
    await expect(page.getByRole("button", { name: "의뢰 삭제" })).toHaveCount(
      0,
    );
    await page.goto("/requests");
    await page.getByLabel("의뢰 검색").fill(title);
    await page.getByRole("button", { name: "완료", exact: true }).click();
    await expect(
      page.getByRole("link", { name: title, exact: true }),
    ).toBeVisible();
    expect(errors).toEqual([]);
  } finally {
    await cleanRequest(id);
  }
});
test("requester can delete new request and mobile menu fits", async ({
  page,
}) => {
  let id;
  try {
    await page.setViewportSize({ width: 390, height: 844 });
    await login(page, "park.sales");
    await page.getByRole("button", { name: "메뉴 열기" }).click();
    await page.getByRole("link", { name: "새 개발의뢰", exact: true }).click();
    await expect(page.getByLabel("원문 요청")).toBeVisible();
    await page.screenshot({
      path: "test-results/mobile-form.png",
      fullPage: true,
    });
    expect(
      await page.evaluate(
        () => document.documentElement.scrollWidth <= window.innerWidth,
      ),
    ).toBe(true);
    const title = "E2E 삭제 의뢰 " + Date.now();
    await manualForm(page, title);
    await page
      .getByRole("button", { name: "개발의뢰 접수", exact: true })
      .click();
    await expect(page.getByRole("heading", { name: title })).toBeVisible();
    id = page.url().split("/").pop();
    page.once("dialog", (d) => d.accept());
    await page.getByRole("button", { name: "의뢰 삭제" }).click();
    await expect(page).toHaveURL(/\/requests$/);
    await page.getByLabel("의뢰 검색").fill(title);
    await expect(page.getByText("표시할 의뢰가 없습니다.")).toBeVisible();
  } finally {
    await cleanRequest(id);
  }
});
