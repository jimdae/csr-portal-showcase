import { expect, request as requestFactory } from "@playwright/test";
export const password = process.env.DEMO_PASSWORD;
if (!password) throw new Error("Set DEMO_PASSWORD in the project .env before browser tests.");
export async function login(page, username) {
  await page.goto("/login");
  await page.getByLabel("아이디", { exact: true }).fill(username);
  await page.getByLabel("비밀번호", { exact: true }).fill(password);
  await page.getByRole("button", { name: "로그인", exact: true }).click();
  await expect(page.getByRole("heading", { name: /좋은 하루/ })).toBeVisible();
}
export async function logout(page) {
  await page.getByRole("button", { name: "로그아웃", exact: true }).click();
  await expect(page).toHaveURL(/login/);
}
export async function cleanRequest(id) {
  if (!id) return;
  const api = await requestFactory.newContext({
    baseURL: "http://127.0.0.1:15174",
  });
  try {
    let token = await (await api.get("/api/auth/csrf")).json();
    const login = await api.post("/api/auth/login", {
      headers: { [token.headerName]: token.token },
      data: { username: "admin", password },
    });
    if (!login.ok()) throw Error("Test cleanup login failed");
    token = await (await api.get("/api/auth/csrf")).json();
    const deleted = await api.delete("/api/requests/" + id, {
      headers: { [token.headerName]: token.token },
    });
    if (![204, 404].includes(deleted.status()))
      throw Error("Test cleanup delete failed");
  } finally {
    await api.dispose();
  }
}
export async function manualForm(page, title) {
  await page.goto("/requests/new");
  await page
    .getByLabel("원문 요청")
    .fill(
      "ERP 엑셀 출력 시 부서명이 누락되어 정산 담당자 60명의 업무가 지연됩니다. 2026-12-31까지 수정해주세요.",
    );
  await page.getByLabel("제목", { exact: false }).fill(title);
  await page.getByLabel("요청 유형").selectOption("오류수정");
  await page.getByLabel("대상 시스템").fill("ERP");
  await page
    .getByLabel("현상 및 요청내용")
    .fill("엑셀 정산 자료의 부서명 누락 수정");
  await page.getByLabel("업무영향도").fill("정산 담당자 60명 업무 지연");
  await page.getByLabel("긴급도").selectOption("높음");
  await page.getByLabel("희망완료일").fill("2026-12-31");
}
