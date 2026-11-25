<script setup>
import { ref, computed, onMounted } from "vue";
import { Search, Plus, ArrowRight } from "lucide-vue-next";
import { canCreate, scopeLabel, formatDate } from "../roles";
import { api } from "../api";
const rows = ref([]),
  query = ref(""),
  status = ref("전체"),
  busy = ref(true),
  error = ref("");
const statuses = ["전체", "접수", "검토중", "진행중", "완료", "보류"];
const filtered = computed(() =>
  rows.value.filter(
    (r) =>
      (status.value === "전체" || r.status === status.value) &&
      [r.title, r.requestNumber, r.targetSystem].some((v) =>
        v.toLowerCase().includes(query.value.toLowerCase()),
      ),
  ),
);
onMounted(async () => {
  try {
    rows.value = await api("/requests");
  } catch (e) {
    error.value = e.message;
  } finally {
    busy.value = false;
  }
});
</script>
<template>
  <div class="page-heading">
    <div>
      <span class="eyebrow">MY REQUESTS</span>
      <h1>개발의뢰 목록</h1>
      <p>{{ scopeLabel }}를 검색하고 처리 현황을 확인하세요.</p>
    </div>
    <RouterLink v-if="canCreate" to="/requests/new" class="button primary"
      ><Plus :size="18" />새 개발의뢰</RouterLink
    >
  </div>
  <p v-if="error" class="error" role="alert">{{ error }}</p>
  <section class="panel">
    <div class="list-tools">
      <div class="tabs" aria-label="상태 필터">
        <button
          v-for="s in statuses"
          :key="s"
          :class="{ selected: status === s }"
          @click="status = s"
        >
          {{ s }}<span v-if="s === '전체'">{{ rows.length }}</span>
        </button>
      </div>
      <label class="search"
        ><Search :size="17" /><input
          aria-label="의뢰 검색"
          v-model="query"
          placeholder="제목, 접수번호, 시스템 검색"
      /></label>
    </div>
    <div v-if="busy" class="empty">의뢰를 불러오고 있습니다…</div>
    <div v-else-if="!filtered.length" class="empty">
      <Search :size="28" />
      <h3>표시할 의뢰가 없습니다.</h3>
      <p>검색 조건을 바꾸거나 새 개발의뢰를 작성해주세요.</p>
    </div>
    <div v-else class="table-scroll">
      <table>
        <thead>
          <tr>
            <th>접수번호</th>
            <th>의뢰 제목</th>
            <th>요청자 / 소속</th>
            <th>담당자</th>
            <th>대상 시스템</th>
            <th>긴급도</th>
            <th>처리 상태</th>
            <th>만족도</th>
            <th>요청일</th>
            <th></th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="r in filtered" :key="r.id">
            <td class="mono">{{ r.requestNumber }}</td>
            <td>
              <RouterLink class="request-title" :to="'/requests/' + r.id">{{
                r.title
              }}</RouterLink
              ><small class="row-sub">{{ r.requestType }}</small>
            </td>
            <td>
              {{ r.ownerName }}<small class="row-sub">{{ r.company }}</small>
            </td>
            <td>{{ r.assigneeName || "미배정" }}</td>
            <td>{{ r.targetSystem }}</td>
            <td>
              <span
                :class="[
                  'urgency',
                  { urgent: ['높음', '긴급'].includes(r.urgency) },
                ]"
                >{{ r.urgency }}</span
              >
            </td>
            <td>
              <span class="badge" :data-status="r.status">{{ r.status }}</span>
            </td>
            <td>
              {{ r.satisfactionRating ? r.satisfactionRating + "/5" : "—" }}
            </td>
            <td class="muted">{{ formatDate(r.createdAt) }}</td>
            <td>
              <RouterLink
                :to="'/requests/' + r.id"
                :aria-label="r.title + ' 상세 보기'"
                ><ArrowRight :size="16"
              /></RouterLink>
            </td>
          </tr>
        </tbody>
      </table>
      <div class="table-footer">총 {{ filtered.length }}건의 의뢰</div>
    </div>
  </section>
</template>
