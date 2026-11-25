<script setup>
import { onMounted, reactive, ref } from "vue";
import { api } from "../api";
import { roleLabels } from "../roles";
const users = ref([]),
  error = ref(""),
  success = ref(""),
  saving = ref(false);
const form = reactive({
  username: "",
  displayName: "",
  department: "",
  role: "REQUESTER",
  password: "",
});
const confirmPassword = ref("");
async function load() {
  users.value = await api("/users");
}
onMounted(async () => {
  try {
    await load();
  } catch (e) {
    error.value = e.message;
  }
});
async function create() {
  error.value = "";
  success.value = "";
  if (form.password !== confirmPassword.value) {
    error.value = "비밀번호 확인이 일치하지 않습니다.";
    return;
  }
  if (new TextEncoder().encode(form.password).length > 72) {
    error.value = "비밀번호는 UTF-8 기준 72바이트 이하여야 합니다.";
    return;
  }
  saving.value = true;
  try {
    const created = await api("/users", { method: "POST", body: { ...form } });
    users.value.push(created);
    success.value = `${created.displayName} (${created.username}) 계정이 생성되었습니다. 첫 로그인에서 초기 비밀번호 변경이 필요합니다.`;
    Object.assign(form, {
      username: "",
      displayName: "",
      department: "",
      role: "REQUESTER",
      password: "",
    });
    confirmPassword.value = "";
  } catch (e) {
    error.value = e.message;
  } finally {
    saving.value = false;
  }
}
</script>
<template>
  <div class="page-heading">
    <div>
      <span class="eyebrow">USER MANAGEMENT</span>
      <h1>사용자 · 권한</h1>
      <p>업무 계정을 생성하고 역할을 지정하세요.</p>
    </div>
  </div>
  <p v-if="error" class="error" role="alert">{{ error }}</p>
  <p v-if="success" class="guide-strip" role="status">{{ success }}</p>
  <section class="panel account-panel">
    <div class="section-heading">
      <h2>계정 생성</h2>
      <span class="muted small">관리자 전용</span>
    </div>
    <form @submit.prevent="create" class="account-form">
      <label
        >아이디<input
          v-model="form.username"
          required
          pattern="[a-z0-9][a-z0-9._\-]{2,79}"
          minlength="3"
          maxlength="80"
          autocomplete="off"
          placeholder="예: hong.dev"
        /><small>영문 소문자·숫자·점·밑줄·하이픈, 3~80자</small></label
      >
      <label
        >이름<input
          v-model="form.displayName"
          required
          maxlength="100"
          placeholder="예: 홍길동"
      /></label>
      <label
        >부서<input
          v-model="form.department"
          required
          maxlength="90"
          placeholder="예: 업무개발팀"
        /><small>입력한 부서가 소속으로 표시됩니다.</small></label
      >
      <label
        >권한<select v-model="form.role">
          <option value="REQUESTER">요청자</option>
          <option value="DEVELOPER">개발담당자</option>
          <option value="ADMIN">관리자</option>
        </select></label
      >
      <label
        >초기 비밀번호<input
          v-model="form.password"
          type="password"
          required
          minlength="10"
          maxlength="72"
          autocomplete="new-password"
        /><small
          >10자 이상, UTF-8 기준 72바이트 이하. 사용자가 첫 로그인 후 직접
          변경합니다.</small
        ></label
      >
      <label
        >비밀번호 확인<input
          v-model="confirmPassword"
          type="password"
          required
          minlength="10"
          maxlength="72"
          autocomplete="new-password"
      /></label>
      <p v-if="form.role === 'ADMIN'" class="account-note">
        관리자는 전체 의뢰 조회·담당자 배정·계정 생성 권한을 갖습니다.
      </p>
      <div class="account-actions">
        <button type="submit" class="btn primary" :disabled="saving">
          {{ saving ? "생성 중…" : "계정 생성" }}
        </button>
      </div>
    </form>
  </section>
  <section class="panel">
    <div class="section-heading">
      <h2>등록 사용자 {{ users.length }}명</h2>
    </div>
    <div class="table-scroll">
      <table>
        <thead>
          <tr>
            <th>이름</th>
            <th>아이디</th>
            <th>소속</th>
            <th>권한</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="u in users" :key="u.id">
            <td>{{ u.displayName }}</td>
            <td>{{ u.username }}</td>
            <td>{{ u.company }}</td>
            <td>
              <span class="badge">{{ roleLabels[u.role] }}</span>
            </td>
          </tr>
        </tbody>
      </table>
    </div>
  </section>
  <section class="guide-strip">
    <div>
      <b>역할별 업무 범위</b>
      <p>
        요청자: 본인 의뢰 접수 · 개발담당자: 배정 의뢰 처리 · 관리자: 전체 조회,
        배정 및 계정 생성
      </p>
    </div>
  </section>
</template>
<style scoped>
.account-panel {
  margin-bottom: 24px;
}
.account-form {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 20px;
  padding: 0 24px 24px;
}
.account-form label {
  display: flex;
  flex-direction: column;
  gap: 8px;
  font-size: 14px;
  font-weight: 600;
}
.account-form input,
.account-form select {
  width: 100%;
  padding: 11px;
  border: 1px solid #cbd5e1;
  border-radius: 8px;
  background: white;
  color: #172b4d;
}
.account-form small {
  font-size: 12px;
  font-weight: 400;
  color: #64748b;
}
.account-actions,
.account-note {
  grid-column: 1/-1;
}
.account-actions {
  display: flex;
  justify-content: flex-end;
}
.account-actions button {
  padding: 12px 20px;
  background: #185adb;
  color: white;
  border: 0;
  border-radius: 8px;
  cursor: pointer;
}
.account-actions button:disabled {
  opacity: 0.6;
}
.account-note {
  color: #9a6700;
}
@media (max-width: 640px) {
  .account-form {
    grid-template-columns: 1fr;
    padding: 0 16px 20px;
  }
}
</style>
