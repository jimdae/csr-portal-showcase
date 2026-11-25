import { reactive } from "vue";
export const session = reactive({ user: null, loaded: false });
let csrf = null;
export async function refreshCsrf() {
  const response = await fetch("/api/auth/csrf", {
    credentials: "same-origin",
  });
  if (!response.ok) throw new Error("서버에 연결할 수 없습니다.");
  csrf = await response.json();
}
export async function api(url, options = {}) {
  const method = options.method || "GET";
  if (method !== "GET" && !csrf) await refreshCsrf();
  const headers = { "Content-Type": "application/json", ...options.headers };
  if (method !== "GET") headers[csrf.headerName] = csrf.token;
  const res = await fetch("/api" + url, {
    ...options,
    headers,
    credentials: "same-origin",
    body: options.body ? JSON.stringify(options.body) : undefined,
  });
  if (res.status === 204) return null;
  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    if (res.status === 401 && !url.includes("/auth/login")) {
      session.user = null;
      if (location.pathname !== "/login") location.assign("/login");
    }
    if (data.code === "PASSWORD_CHANGE_REQUIRED") {
      if (session.user) session.user.mustChangePassword = true;
      if (location.pathname !== "/change-password")
        location.assign("/change-password");
    } else if (res.status === 403) csrf = null;
    throw new Error(
      data.message || "요청을 처리하지 못했습니다. 잠시 후 다시 시도해주세요.",
    );
  }
  return data;
}
export async function loadSession() {
  try {
    session.user = await api("/auth/me");
  } catch {
    session.user = null;
  } finally {
    session.loaded = true;
  }
}
export async function login(username, password) {
  session.user = await api("/auth/login", {
    method: "POST",
    body: { username, password },
  });
  session.loaded = true;
  await refreshCsrf();
}
export async function logout() {
  // Sessions and CSRF tokens can expire while a tab remains open.
  await refreshCsrf();
  await api("/auth/logout", { method: "POST" });
  session.user = null;
  csrf = null;
}
export async function changePassword(currentPassword, newPassword) {
  session.user = await api("/auth/change-password", {
    method: "POST",
    body: { currentPassword, newPassword },
  });
}
