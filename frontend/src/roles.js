import { computed } from "vue";
import { session } from "./api";
export const roleLabels = {
  REQUESTER: "요청자",
  DEVELOPER: "개발담당자",
  ADMIN: "관리자",
};
export const roleLabel = computed(
  () => roleLabels[session.user?.role] || "요청자",
);
export const isAdmin = computed(() => session.user?.role === "ADMIN");
export const canCreate = computed(() =>
  ["REQUESTER", "ADMIN"].includes(session.user?.role),
);
export const scopeLabel = computed(() =>
  isAdmin.value
    ? "전체 의뢰"
    : session.user?.role === "DEVELOPER"
      ? "내 담당 의뢰"
      : "내 의뢰",
);
export function formatDate(value, withTime = false) {
  if (!value) return "—";
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return value;
  return new Intl.DateTimeFormat("ko-KR", {
    timeZone: "Asia/Seoul",
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
    ...(withTime ? { hour: "2-digit", minute: "2-digit" } : {}),
  }).format(date);
}
