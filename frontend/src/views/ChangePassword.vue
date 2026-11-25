<script setup>
import { reactive, ref } from "vue";
import { useRouter } from "vue-router";
import { KeyRound, Layers } from "lucide-vue-next";
import { changePassword, logout, session } from "../api";

const router = useRouter();
const form = reactive({ current: "", next: "", confirm: "" });
const busy = ref(false);
const error = ref("");

async function submit() {
  error.value = "";
  if (form.next !== form.confirm) {
    error.value = "새 비밀번호 확인이 일치하지 않습니다.";
    return;
  }
  if (new TextEncoder().encode(form.next).length > 72) {
    error.value = "비밀번호는 UTF-8 기준 72바이트 이하여야 합니다.";
    return;
  }
  busy.value = true;
  try {
    await changePassword(form.current, form.next);
    form.current = form.next = form.confirm = "";
    await router.replace("/");
  } catch (e) {
    error.value = e.message;
  } finally {
    busy.value = false;
  }
}
async function signOut() {
  try {
    await logout();
    await router.replace("/login");
  } catch (e) {
    error.value = e.message;
  }
}
</script>

<template>
  <div class="password-page">
    <div class="password-card">
      <div class="brand">
        <span class="brand-icon"><Layers /></span
        ><span>CONNECT<small>개발의뢰 포털</small></span>
      </div>
      <div class="password-icon"><KeyRound :size="24" /></div>
      <span class="eyebrow">ACCOUNT SECURITY</span>
      <h1>비밀번호 변경</h1>
      <p v-if="session.user?.mustChangePassword" class="muted">
        관리자가 만든 계정입니다. 업무를 시작하기 전에 초기 비밀번호를
        변경해주세요.
      </p>
      <p v-else class="muted">
        현재 비밀번호를 확인한 뒤 새 비밀번호를 설정하세요.
      </p>
      <form @submit.prevent="submit">
        <label
          >현재 비밀번호<input
            v-model="form.current"
            type="password"
            autocomplete="current-password"
            required
        /></label>
        <label
          >새 비밀번호<input
            v-model="form.next"
            type="password"
            autocomplete="new-password"
            minlength="10"
            maxlength="72"
            required
        /></label>
        <label
          >새 비밀번호 확인<input
            v-model="form.confirm"
            type="password"
            autocomplete="new-password"
            minlength="10"
            maxlength="72"
            required
        /></label>
        <small
          >10자 이상, UTF-8 기준 72바이트 이하. 현재 비밀번호와 다르게
          설정하세요.</small
        >
        <p v-if="error" class="error" role="alert">{{ error }}</p>
        <button class="button primary" :disabled="busy">
          {{ busy ? "변경 중…" : "비밀번호 변경" }}
        </button>
      </form>
      <div class="password-footer">
        <button type="button" @click="signOut">로그아웃</button>
        <RouterLink v-if="!session.user?.mustChangePassword" to="/"
          >돌아가기</RouterLink
        >
      </div>
    </div>
  </div>
</template>

<style scoped>
.password-page {
  min-height: 100vh;
  display: grid;
  place-items: center;
  padding: 24px;
  background: #f3f6f4;
}
.password-card {
  width: min(100%, 470px);
  background: #fff;
  border: 1px solid #dce5df;
  border-radius: 20px;
  padding: 34px;
  box-shadow: 0 20px 60px #12342212;
}
.password-card .brand {
  margin-bottom: 35px;
}
.password-icon {
  width: 48px;
  height: 48px;
  display: grid;
  place-items: center;
  border-radius: 14px;
  background: #e8f4ec;
  color: #176537;
  margin-bottom: 17px;
}
h1 {
  margin: 8px 0;
  font-size: 28px;
}
.muted {
  line-height: 1.7;
  margin-bottom: 25px;
}
form {
  display: grid;
  gap: 16px;
}
label {
  display: grid;
  gap: 8px;
  font-size: 14px;
  font-weight: 600;
}
input {
  width: 100%;
  padding: 12px;
  border: 1px solid #cbd5d1;
  border-radius: 9px;
  font: inherit;
}
form small {
  color: #64756b;
  line-height: 1.6;
}
form .button {
  width: 100%;
  justify-content: center;
}
.password-footer {
  display: flex;
  justify-content: space-between;
  margin-top: 24px;
}
.password-footer button {
  border: 0;
  background: none;
  color: #526a5b;
  cursor: pointer;
}
.password-footer a {
  color: #176537;
}
@media (max-width: 500px) {
  .password-card {
    padding: 25px 20px;
  }
}
</style>
