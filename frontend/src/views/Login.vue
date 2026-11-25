<script setup>
import { ref } from "vue";
import { useRouter } from "vue-router";
import {
  Layers,
  ArrowRight,
  Check,
  Sparkles,
  ShieldCheck,
} from "lucide-vue-next";
import { login, session } from "../api";
const router = useRouter(),
  username = ref(""),
  password = ref(""),
  busy = ref(false),
  error = ref("");
async function submit() {
  busy.value = true;
  error.value = "";
  try {
    await login(username.value, password.value);
    router.push(session.user?.mustChangePassword ? "/change-password" : "/");
  } catch (e) {
    error.value = e.message;
  } finally {
    busy.value = false;
  }
}
</script>
<template>
  <div class="login-page">
    <section class="login-story">
      <div class="brand light">
        <span class="brand-icon"><Layers /></span
        ><span>CONNECT<small>개발의뢰 포털</small></span>
      </div>
      <div class="story-copy">
        <span class="eyebrow">BETTER REQUESTS. BETTER WORK.</span>
        <h1>업무의 아이디어를<br />실행 가능한 의뢰로.</h1>
        <p>
          업무에 필요한 개발 요청을 한곳에서 접수하고,<br />AI와 함께 명확한
          요구사항으로 정리하세요.
        </p>
        <div class="story-card">
          <span class="story-spark"><Sparkles :size="20" /></span>
          <div>
            <b>복잡한 양식 대신, 평소 쓰는 말로</b>
            <p>AI가 요청 내용을 읽고 표준 의뢰서를 작성합니다.</p>
          </div>
          <Check :size="18" />
        </div>
        <div class="story-steps">
          <span>01 요청 작성</span><i></i><span>02 AI 표준화</span><i></i
          ><span>03 의뢰 접수</span>
        </div>
      </div>
      <small>업무의 연결이 더 나은 업무를 만듭니다.</small>
    </section>
    <section class="login-form-panel">
      <div class="login-form-wrap">
        <span class="eyebrow">WELCOME TO CONNECT</span>
        <h2>반갑습니다.</h2>
        <p class="muted">업무 계정으로 로그인하고 의뢰를 시작하세요.</p>
        <form @submit.prevent="submit">
          <label
            >아이디<input
              v-model="username"
              required
              autocomplete="username"
              placeholder="아이디를 입력하세요"
              maxlength="80" /></label
          ><label
            >비밀번호<input
              v-model="password"
              type="password"
              required
              autocomplete="current-password"
              placeholder="비밀번호를 입력하세요"
              maxlength="200"
          /></label>
          <p class="error" role="alert" v-if="error">{{ error }}</p>
          <button class="button primary login-button" :disabled="busy">
            {{ busy ? "로그인 중…" : "로그인" }}<ArrowRight :size="18" />
          </button>
        </form>
        <div class="login-note">
          <ShieldCheck :size="18" /><span
            >승인된 사용자 전용 포털입니다.<br />계정 문의는 사내 시스템
            관리자에게 연락해주세요.</span
          >
        </div>
      </div>
      <small class="login-footer"
        >CONNECT · DEVELOPMENT REQUEST PORTAL</small
      >
    </section>
  </div>
</template>
