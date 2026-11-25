<script setup>
import { computed, ref } from "vue";
import { useRoute, useRouter } from "vue-router";
import {
  LayoutDashboard,
  ClipboardList,
  Plus,
  LogOut,
  ArrowUpRight,
  Layers,
  Menu,
  X,
  ShieldCheck,
  KeyRound,
} from "lucide-vue-next";
import { canCreate, isAdmin, roleLabel } from "./roles";
import { session, logout } from "./api";
const route = useRoute(),
  router = useRouter(),
  menu = ref(false),
  error = ref(""),
  signingOut = ref(false);
const title = computed(() =>
  route.path === "/users"
    ? "사용자 · 권한"
    : route.path === "/change-password"
      ? "비밀번호 변경"
      : route.path === "/"
        ? "업무 대시보드"
        : route.path.endsWith("/new")
          ? "개발의뢰 작성"
          : route.path.endsWith("/edit")
            ? "개발의뢰 수정"
            : route.path === "/requests"
              ? "개발의뢰 목록"
              : "개발의뢰 상세",
);
async function signOut() {
  if (signingOut.value) return;
  signingOut.value = true;
  error.value = "";
  try {
    await logout();
    await router.replace("/login");
  } catch (e) {
    error.value = e.message;
  } finally {
    signingOut.value = false;
  }
}
</script>
<template>
  <section v-if="!route.matched.length" class="startup-status" role="status">
    <h1>개발의뢰 포털</h1>
    <p>서버 연결을 확인하고 있습니다. 잠시 기다려주세요.</p>
    <p>첫 접속은 서버 시작으로 1분 이상 걸릴 수 있습니다.</p>
  </section>
  <RouterView
    v-else-if="route.path === '/login' || route.path === '/change-password'"
  />
  <div v-else class="shell">
    <div v-if="menu" class="scrim" @click="menu = false"></div>
    <aside :class="['sidebar', { open: menu }]">
      <RouterLink to="/" class="brand"
        ><span class="brand-icon"><Layers :size="22" /></span
        ><span>CONNECT<small>개발의뢰 포털</small></span></RouterLink
      >
      <div class="workspace-label">WORKSPACE <span>업무 포털</span></div>
      <nav aria-label="주 메뉴">
        <RouterLink
          to="/"
          @click="menu = false"
          :class="{ active: route.path === '/' }"
          ><LayoutDashboard :size="19" />대시보드</RouterLink
        ><RouterLink
          to="/requests"
          @click="menu = false"
          :class="{
            active:
              route.path.startsWith('/requests') &&
              !route.path.endsWith('/new'),
          }"
          ><ClipboardList :size="19" />개발의뢰 목록</RouterLink
        ><RouterLink
          v-if="canCreate"
          to="/requests/new"
          @click="menu = false"
          :class="{ active: route.path.endsWith('/new') }"
          ><Plus :size="19" />새 개발의뢰</RouterLink
        >
        <RouterLink
          v-if="isAdmin"
          to="/users"
          @click="menu = false"
          :class="{ active: route.path === '/users' }"
          ><ShieldCheck :size="19" />사용자 · 권한</RouterLink
        >
      </nav>
      <div v-if="canCreate" class="side-note">
        <span class="mini-label">WORK SMARTER</span>
        <h3>요청은 간단하게,<br />업무는 명확하게.</h3>
        <p>자연어로 작성하면 AI가<br />개발의뢰 양식을 정리해드려요.</p>
        <RouterLink to="/requests/new"
          >AI로 의뢰 작성 <ArrowUpRight :size="16"
        /></RouterLink>
      </div>
      <div class="sidebar-bottom">
        <ShieldCheck :size="16" />업무 공간 <span>v0.4</span>
      </div>
    </aside>
    <div class="main-shell">
      <header class="topbar">
        <button
          class="icon-button mobile-only"
          aria-label="메뉴 열기"
          @click="menu = !menu"
        >
          <Menu />
        </button>
        <div class="breadcrumb">
          워크스페이스 <span>/</span><strong>{{ title }}</strong>
        </div>
        <div class="account">
          <span class="avatar">{{
            session.user?.displayName?.slice(0, 1)
          }}</span>
          <div>
            <b>{{ session.user?.displayName }} · {{ roleLabel }}</b
            ><small>{{ session.user?.company }}</small>
          </div>
          <RouterLink
            to="/change-password"
            class="icon-button"
            aria-label="비밀번호 변경"
            title="비밀번호 변경"
          >
            <KeyRound :size="18" />
          </RouterLink>
          <button
            class="icon-button"
            :aria-label="signingOut ? '로그아웃 중' : '로그아웃'"
            :disabled="signingOut"
            title="로그아웃"
            @click="signOut"
          >
            <LogOut :size="18" />
          </button>
        </div>
      </header>
      <p v-if="error" class="error" role="alert">{{ error }}</p>
      <main><RouterView :key="route.fullPath" /></main>
      <footer>
        CONNECT <span>더 나은 업무의 시작, 개발의뢰 포털</span
        ><span>INTERNAL WORKSPACE</span>
      </footer>
    </div>
  </div>
</template>
<style scoped>
.startup-status {
  max-width: 560px;
  margin: 15vh auto;
  padding: 24px;
  text-align: center;
}
.startup-status h1 {
  font-size: 24px;
}
.startup-status p {
  color: #64748b;
  line-height: 1.8;
}
</style>
