<script setup>
import { ref, computed, onMounted } from "vue";
import { useRoute, useRouter } from "vue-router";
import {
  ArrowLeft,
  Pencil,
  Trash2,
  FileText,
  Save,
  History,
} from "lucide-vue-next";
import { api } from "../api";
import { formatDate } from "../roles";
const route = useRoute(),
  router = useRouter(),
  request = ref(null),
  history = ref([]),
  developers = ref([]),
  error = ref(""),
  notice = ref(""),
  busy = ref(false),
  reviewDecision = ref("ACCEPT"),
  rating = ref(5),
  reviewComment = ref(""),
  workflow = ref({ status: "", assigneeId: null, note: "" });
const transitions = {
  접수: ["검토중", "보류"],
  검토중: ["진행중", "보류"],
  진행중: ["완료", "보류"],
  보류: ["검토중", "진행중"],
  완료: [],
};
const statusOptions = computed(() =>
  request.value
    ? [
        request.value.status,
        ...(request.value.status === "완료" && request.value.canAssign
          ? ["검토중"]
          : transitions[request.value.status] || []),
      ]
    : [],
);
async function load() {
  const detail = await api("/requests/" + route.params.id);
  const records = await api("/requests/" + route.params.id + "/history");
  const people = detail.canAssign
    ? (await api("/users")).filter((u) => u.role === "DEVELOPER")
    : [];
  workflow.value = {
    status: detail.status,
    assigneeId: detail.assigneeId,
    note: "",
  };
  history.value = records;
  developers.value = people;
  request.value = detail;
}
onMounted(async () => {
  try {
    await load();
  } catch (e) {
    error.value = e.message;
  }
});
async function process() {
  busy.value = true;
  error.value = "";
  notice.value = "";
  try {
    await api("/requests/" + request.value.id + "/workflow", {
      method: "PATCH",
      body: { ...workflow.value, version: request.value.version },
    });
    await load();
    notice.value = "처리 내용과 이력을 저장했습니다.";
  } catch (e) {
    error.value = e.message;
  } finally {
    busy.value = false;
  }
}
async function submitReview() {
  busy.value = true;
  error.value = "";
  notice.value = "";
  try {
    await api("/requests/" + request.value.id + "/review", {
      method: "POST",
      body: {
        decision: reviewDecision.value,
        rating: reviewDecision.value === "ACCEPT" ? Number(rating.value) : null,
        comment: reviewComment.value,
        version: request.value.version,
      },
    });
    await load();
    reviewComment.value = "";
    notice.value =
      reviewDecision.value === "ACCEPT"
        ? "결과 확인과 만족도를 저장했습니다."
        : "보완 요청을 저장했습니다. 같은 접수번호로 다시 검토합니다.";
  } catch (e) {
    error.value = e.message;
  } finally {
    busy.value = false;
  }
}
async function remove() {
  if (
    !window.confirm(
      "이 개발의뢰와 처리 이력을 삭제할까요? 삭제한 내용은 복구할 수 없습니다.",
    )
  )
    return;
  busy.value = true;
  try {
    await api("/requests/" + request.value.id, { method: "DELETE" });
    router.push("/requests");
  } catch (e) {
    error.value = e.message;
  } finally {
    busy.value = false;
  }
}
</script>
<template>
  <div class="page-heading">
    <div>
      <span class="eyebrow">REQUEST DETAIL</span>
      <h1>개발의뢰 상세</h1>
      <p>접수 내용과 담당자 처리 이력을 확인하세요.</p>
    </div>
    <RouterLink class="text-link" to="/requests"
      ><ArrowLeft :size="17" />목록으로</RouterLink
    >
  </div>
  <p v-if="error" class="error" role="alert">{{ error }}</p>
  <p v-if="notice" class="success" role="status">{{ notice }}</p>
  <div v-if="request" class="detail-grid">
    <div>
      <section class="panel detail-main">
        <div class="detail-top">
          <span class="mono">{{ request.requestNumber }}</span
          ><span class="badge" :data-status="request.status">{{
            request.status
          }}</span>
        </div>
        <h2>{{ request.title }}</h2>
        <div class="detail-meta">
          <span>{{ request.requestType }}</span
          ><span>{{ request.targetSystem }}</span
          ><span>{{ request.ownerName }} · {{ request.company }}</span>
        </div>
        <div class="detail-section">
          <h3>현상 및 요청내용</h3>
          <p class="pre-wrap">{{ request.description }}</p>
        </div>
        <div class="detail-section">
          <h3>업무영향도</h3>
          <p class="pre-wrap">{{ request.businessImpact }}</p>
        </div>
        <div class="original-box">
          <h3><FileText :size="17" />사용자 원문</h3>
          <p class="pre-wrap">{{ request.originalText }}</p>
        </div>
      </section>
      <section class="panel history-panel">
        <div class="section-heading">
          <h2><History :size="17" /> 처리 이력</h2>
          <span class="muted small">최신순</span>
        </div>
        <ol class="history-list">
          <li v-for="h in history" :key="h.id">
            <div>
              <b>{{ h.actorName }}</b
              ><span class="badge" :data-status="h.toStatus"
                >{{
                  h.fromStatus && h.fromStatus !== h.toStatus
                    ? h.fromStatus + " → "
                    : ""
                }}{{ h.toStatus }}</span
              ><time>{{ formatDate(h.createdAt, true) }}</time>
            </div>
            <p class="pre-wrap">{{ h.note }}</p>
          </li>
          <li v-if="!history.length" class="muted">처리 이력이 없습니다.</li>
        </ol>
      </section>
      <section v-if="request.reviews?.length" class="panel history-panel">
        <div class="section-heading"><h2>결과 확인 · 만족도</h2></div>
        <ol class="history-list">
          <li v-for="review in request.reviews" :key="review.round">
            <b
              >{{ review.round }}차
              {{ review.decision === "ACCEPT" ? "결과 확인" : "보완 요청" }}</b
            >
            <span v-if="review.rating"> · 만족도 {{ review.rating }}/5점</span>
            <time>{{ formatDate(review.createdAt, true) }}</time>
            <p v-if="review.comment" class="pre-wrap">{{ review.comment }}</p>
          </li>
        </ol>
      </section>
    </div>
    <aside class="panel detail-side">
      <h3>접수 정보</h3>
      <dl>
        <dt>처리 상태</dt>
        <dd>
          <span class="badge" :data-status="request.status">{{
            request.status
          }}</span>
        </dd>
        <dt>개발담당자</dt>
        <dd>{{ request.assigneeName || "미배정" }}</dd>
        <dt>긴급도</dt>
        <dd>
          <span
            :class="[
              'urgency',
              { urgent: ['높음', '긴급'].includes(request.urgency) },
            ]"
            >{{ request.urgency }}</span
          >
        </dd>
        <dt>희망완료일</dt>
        <dd>{{ request.desiredDate || "미지정" }}</dd>
        <dt>요청일</dt>
        <dd>{{ formatDate(request.createdAt) }}</dd>
        <dt>최종 수정</dt>
        <dd>{{ formatDate(request.updatedAt, true) }}</dd>
      </dl>
      <form
        v-if="request.canReview"
        class="workflow-form"
        @submit.prevent="submitReview"
      >
        <h3>완료 결과 확인</h3>
        <p class="small muted">
          같은 의뢰의 {{ request.completionRound }}차 완료 결과를 확인해주세요.
        </p>
        <fieldset :disabled="busy" class="form-fieldset">
          <label for="review-decision">결과 선택</label>
          <select id="review-decision" v-model="reviewDecision">
            <option value="ACCEPT">결과 확인 · 만족도 남기기</option>
            <option value="REWORK">같은 의뢰 보완 요청</option>
          </select>
          <template v-if="reviewDecision === 'ACCEPT'">
            <label for="review-rating">만족도</label>
            <select id="review-rating" v-model.number="rating">
              <option v-for="n in 5" :key="n" :value="n">{{ n }}점</option>
            </select>
          </template>
          <label for="review-comment">{{
            reviewDecision === "REWORK" ? "보완할 내용 *" : "의견 (선택)"
          }}</label>
          <textarea
            id="review-comment"
            v-model="reviewComment"
            :required="reviewDecision === 'REWORK'"
            :minlength="reviewDecision === 'REWORK' ? 10 : undefined"
            maxlength="2000"
            rows="4"
            :placeholder="
              reviewDecision === 'REWORK'
                ? '미흡한 점과 원하는 수정 내용을 적어주세요'
                : '좋았던 점이나 개선 의견을 남겨주세요'
            "
          />
          <p v-if="reviewDecision === 'REWORK'" class="small muted">
            기존 내용과 이력을 보존하고 같은 접수번호를 검토중으로 되돌립니다.
          </p>
          <button class="button primary full" :disabled="busy">
            {{ busy ? "저장 중…" : "결과 제출" }}
          </button>
        </fieldset>
      </form>
      <form
        v-if="request.canProcess"
        class="workflow-form"
        @submit.prevent="process"
      >
        <h3>담당자 처리</h3>
        <fieldset :disabled="busy" class="form-fieldset">
          <label v-if="request.canAssign" for="assignee">개발담당자 배정</label
          ><select
            v-if="request.canAssign"
            id="assignee"
            v-model="workflow.assigneeId"
          >
            <option :value="null">미배정</option>
            <option v-for="u in developers" :key="u.id" :value="u.id">
              {{ u.displayName }} · {{ u.company }}
            </option></select
          ><label for="workflow-status">처리 상태</label
          ><select id="workflow-status" v-model="workflow.status">
            <option v-for="s in statusOptions" :key="s">{{ s }}</option></select
          ><label for="workflow-note">처리 메모 *</label
          ><textarea
            id="workflow-note"
            v-model="workflow.note"
            required
            maxlength="1900"
            rows="3"
            placeholder="검토·진행·완료 내용을 남겨주세요"
          />
          <p class="small muted">
            요청자가 이 내용을 처리 이력에서 볼 수 있습니다. 상태를 유지하면
            답변만 남길 수 있습니다.
          </p>
          <button class="button primary full" :disabled="busy">
            <Save :size="16" />{{ busy ? "저장 중…" : "처리 내용 저장" }}
          </button>
        </fieldset>
      </form>
      <RouterLink
        v-if="request.canEdit"
        :to="'/requests/' + request.id + '/edit'"
        class="button secondary full"
        ><Pencil :size="16" />의뢰 수정</RouterLink
      ><button
        v-if="request.canDelete"
        class="button danger full"
        @click="remove"
        :disabled="busy"
      >
        <Trash2 :size="16" />의뢰 삭제
      </button>
      <p v-if="!request.canEdit && !request.canProcess" class="small muted">
        담당자가 처리 중인 의뢰는 요청자가 수정·삭제할 수 없습니다.
      </p>
    </aside>
  </div>
  <div v-else-if="!error" class="empty">의뢰를 불러오고 있습니다…</div>
</template>
