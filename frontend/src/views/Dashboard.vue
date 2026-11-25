<script setup>
import { ref, onMounted, computed } from "vue";
import {
  ArrowUpRight,
  ArrowRight,
  Plus,
  Sparkles,
  ClipboardList,
  Clock3,
  CheckCircle2,
  Activity,
} from "lucide-vue-next";
import { canCreate, scopeLabel, formatDate } from "../roles";
import { api, session } from "../api";
const requests = ref([]),
  busy = ref(true),
  error = ref("");
onMounted(async () => {
  try {
    requests.value = await api("/requests");
  } catch (e) {
    error.value = e.message;
  } finally {
    busy.value = false;
  }
});
const stats = computed(() => [
  {
    label: "전체 의뢰",
    count: requests.value.length,
    icon: ClipboardList,
    note: scopeLabel.value,
    tone: "green",
  },
  {
    label: "접수 · 검토",
    count: requests.value.filter((r) => ["접수", "검토중"].includes(r.status))
      .length,
    icon: Clock3,
    note: "담당자 검토를 기다리고 있어요",
    tone: "amber",
  },
  {
    label: "진행 중",
    count: requests.value.filter((r) => r.status === "진행중").length,
    icon: Activity,
    note: "개발 작업을 진행하고 있어요",
    tone: "blue",
  },
  {
    label: "완료",
    count: requests.value.filter((r) => r.status === "완료").length,
    icon: CheckCircle2,
    note: "요청한 업무가 완료되었어요",
    tone: "gray",
  },
]);
const satisfaction = computed(() => {
  const ratings = requests.value
    .map((r) => r.satisfactionRating)
    .filter(Boolean);
  return ratings.length
    ? (ratings.reduce((a, b) => a + b, 0) / ratings.length).toFixed(1)
    : null;
});
const date = new Intl.DateTimeFormat("ko-KR", {
  year: "numeric",
  month: "long",
  day: "numeric",
  weekday: "long",
}).format(new Date());
</script>
<template>
  <div class="page-heading">
    <div>
      <span class="eyebrow">MY WORKSPACE</span>
      <h1>{{ session.user?.displayName }}님, 좋은 하루 보내세요.</h1>
      <p>오늘의 개발의뢰 현황을 한눈에 확인하세요.</p>
    </div>
    <span class="date-label">{{ date }}</span>
  </div>
  <section class="hero">
    <div>
      <span class="hero-tag"><Sparkles :size="14" /> AI ASSISTED REQUEST</span>
      <h2>어떤 업무를 개선하고 싶으신가요?</h2>
      <p>
        필요한 내용을 자유롭게 적어주세요.<br />AI가 개발에 필요한 항목으로
        정리해드립니다.
      </p>
      <RouterLink v-if="canCreate" to="/requests/new" class="button white"
        >새 개발의뢰 작성<ArrowUpRight :size="18"
      /></RouterLink>
    </div>
    <div class="hero-visual" aria-hidden="true">
      <div class="visual-label">IDEA → REQUEST</div>
      <div class="visual-card">
        <span class="visual-icon"><Sparkles :size="18" /></span
        ><b>요청 내용 분석 완료</b>
        <div class="visual-line long"></div>
        <div class="visual-line"></div>
        <div class="visual-tags">
          <span>요청 유형</span><span>업무 영향도</span><span>긴급도</span>
        </div>
        <div class="visual-done">
          <CheckCircle2 :size="14" />명확한 요구사항으로 한 걸음 더
        </div>
      </div>
      <span class="visual-dot"></span>
    </div>
  </section>
  <p v-if="error" class="error" role="alert">{{ error }}</p>
  <section class="stat-grid" aria-label="의뢰 현황">
    <article v-for="s in stats" :key="s.label" class="stat-card">
      <div>
        <span>{{ s.label }}</span
        ><span :class="['stat-icon', s.tone]"
          ><component :is="s.icon" :size="18"
        /></span>
      </div>
      <strong>{{ busy ? "—" : s.count }}<small>건</small></strong>
      <p>{{ s.note }}</p>
    </article>
  </section>
  <p v-if="session.user?.role === 'ADMIN' && satisfaction" class="guide-strip">
    완료 의뢰 만족도 평균 {{ satisfaction }}/5점 · 평가
    {{ requests.filter((r) => r.satisfactionRating).length }}건
  </p>
  <section class="panel">
    <div class="section-heading">
      <div>
        <h2>
          최근 개발의뢰 <span class="count">{{ requests.length }}</span>
        </h2>
        <p>{{ scopeLabel }}의 처리 현황을 확인하세요.</p>
      </div>
      <RouterLink to="/requests" class="text-link"
        >전체 보기<ArrowRight :size="16"
      /></RouterLink>
    </div>
    <div v-if="busy" class="empty">의뢰를 불러오고 있습니다…</div>
    <div v-else-if="!requests.length" class="empty">
      아직 등록한 의뢰가 없습니다. 첫 개발의뢰를 작성해보세요.
    </div>
    <div v-else class="table-scroll">
      <table>
        <thead>
          <tr>
            <th>접수번호</th>
            <th>의뢰 제목</th>
            <th>대상 시스템</th>
            <th>긴급도</th>
            <th>처리 상태</th>
            <th>요청일</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="r in requests.slice(0, 5)" :key="r.id">
            <td class="mono">{{ r.requestNumber }}</td>
            <td>
              <RouterLink :to="'/requests/' + r.id" class="request-title">{{
                r.title
              }}</RouterLink
              ><small class="row-sub">{{ r.requestType }}</small>
            </td>
            <td>{{ r.targetSystem }}</td>
            <td>
              <span
                :class="[
                  'urgency',
                  { urgent: ['긴급', '높음'].includes(r.urgency) },
                ]"
                >{{ r.urgency }}</span
              >
            </td>
            <td>
              <span class="badge" :data-status="r.status">{{ r.status }}</span>
            </td>
            <td class="muted">{{ formatDate(r.createdAt) }}</td>
          </tr>
        </tbody>
      </table>
    </div>
  </section>
  <section class="guide-strip">
    <span class="guide-number">TIP</span>
    <div>
      <b>구체적인 요청이 더 빠른 해결로 이어집니다.</b>
      <p>
        대상 시스템, 현재 상황, 원하는 결과를 함께 적어주세요. AI 분석 후 내용을
        직접 수정할 수 있습니다.
      </p>
    </div>
    <RouterLink to="/requests/new" class="text-link"
      >작성 시작<ArrowUpRight :size="17"
    /></RouterLink>
  </section>
</template>
