<script setup>
import { ref, onMounted } from "vue";
import { useRoute, useRouter, onBeforeRouteLeave } from "vue-router";
import { Sparkles, ArrowLeft, Save, Info, CheckCircle2 } from "lucide-vue-next";
import { api } from "../api";
const route = useRoute(),
  router = useRouter(),
  editing = !!route.params.id,
  loading = ref(editing),
  busy = ref(false),
  analyzing = ref(false),
  error = ref(""),
  notice = ref(""),
  dirty = ref(false),
  saved = ref(false),
  aiInfo = ref({ provider: "", model: "", configured: false }),
  loadFailed = ref(false);
const form = ref({
  originalText: "",
  title: "",
  requestType: "기능개선",
  targetSystem: "",
  description: "",
  businessImpact: "",
  urgency: "보통",
  desiredDate: "",
  status: "접수",
  version: 0,
});
const fields = [
  "originalText",
  "title",
  "requestType",
  "targetSystem",
  "description",
  "businessImpact",
  "urgency",
  "desiredDate",
  "status",
  "version",
];
onMounted(async () => {
  try {
    aiInfo.value = await api("/analysis");
  } catch (e) {
    error.value = e.message;
  }
  if (editing)
    try {
      const data = await api("/requests/" + route.params.id);
      if (!data.canEdit) {
        loadFailed.value = true;
        throw new Error("이 의뢰를 수정할 권한이 없습니다.");
      }
      for (const key of fields) form.value[key] = data[key] ?? "";
    } catch (e) {
      loadFailed.value = true;
      error.value = e.message;
    } finally {
      loading.value = false;
    }
});
onBeforeRouteLeave(
  () =>
    !dirty.value ||
    saved.value ||
    window.confirm("작성 중인 내용을 저장하지 않고 이동할까요?"),
);
async function analyze() {
  if (form.value.originalText.trim().length < 10) {
    error.value = "요청 내용을 10자 이상 입력해주세요.";
    return;
  }
  if (
    form.value.title &&
    !window.confirm("기존 입력 항목을 AI 분석 결과로 바꿀까요?")
  )
    return;
  analyzing.value = true;
  error.value = "";
  notice.value = "";
  try {
    const data = await api("/analysis", {
      method: "POST",
      body: { text: form.value.originalText },
    });
    const oldStatus = form.value.status,
      oldVersion = form.value.version;
    Object.assign(form.value, data, {
      desiredDate: data.desiredDate ?? "",
      status: oldStatus,
      version: oldVersion,
    });
    dirty.value = true;
    notice.value =
      "분석 결과를 입력했습니다. 내용을 확인하고 필요한 부분을 수정해주세요.";
  } catch (e) {
    error.value = e.message;
  } finally {
    analyzing.value = false;
  }
}
async function submit() {
  busy.value = true;
  error.value = "";
  try {
    const payload = Object.fromEntries(fields.map((k) => [k, form.value[k]]));
    payload.desiredDate = payload.desiredDate || null;
    const result = await api(
      editing ? "/requests/" + route.params.id : "/requests",
      { method: editing ? "PUT" : "POST", body: payload },
    );
    saved.value = true;
    router.push("/requests/" + result.id);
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
      <span class="eyebrow">{{
        editing ? "EDIT REQUEST" : "NEW REQUEST"
      }}</span>
      <h1>{{ editing ? "개발의뢰 수정" : "새 개발의뢰 작성" }}</h1>
      <p>필요한 업무를 설명하면 AI가 표준 의뢰서 작성을 도와드립니다.</p>
    </div>
    <RouterLink to="/requests" class="text-link"
      ><ArrowLeft :size="17" />목록으로</RouterLink
    >
  </div>
  <div v-if="loading" class="empty">의뢰를 불러오고 있습니다…</div>
  <form
    v-else
    @submit.prevent="submit"
    @input="dirty = true"
    @change="dirty = true"
  >
    <fieldset :disabled="busy || analyzing || loadFailed" class="form-fieldset">
      <div class="request-form-grid">
        <section class="panel ai-panel">
          <span class="step-label">STEP 01 · 요청 내용</span>
          <h2><Sparkles :size="21" />어떤 도움이 필요하신가요?</h2>
          <p>현재 상황과 원하는 결과를 자유롭게 적어주세요.</p>
          <label for="original">원문 요청 <span class="required">*</span></label
          ><textarea
            id="original"
            v-model="form.originalText"
            required
            minlength="10"
            maxlength="10000"
            rows="11"
            placeholder="예: ERP에서 월말 정산 자료를 엑셀로 내려받을 때 부서명이 누락됩니다. 수작업으로 입력하느라 업무가 지연되고 있어요. 부서명도 함께 표시되도록 수정해주세요."
          />
          <div class="char-count">
            {{ form.originalText.length.toLocaleString() }} / 10,000
          </div>
          <button
            type="button"
            class="button primary full"
            @click="analyze"
            :disabled="analyzing || !form.originalText.trim()"
          >
            <Sparkles :size="18" />{{
              analyzing ? "AI가 내용을 분석하고 있습니다…" : "AI 분석하기"
            }}
          </button>
          <div class="info-note">
            <Info :size="17" /><span
              >{{
                aiInfo.provider === "gemini"
                  ? aiInfo.configured
                    ? "Gemini 분석 · " + aiInfo.model
                    : "Gemini API 키 설정이 필요합니다. 직접 작성은 가능합니다."
                  : "체험용 분석 모드입니다."
              }}
              분석 결과는 초안이며 저장 전에 확인해주세요.</span
            >
          </div>
          <div class="writing-tips">
            <b>이렇게 적어주시면 좋아요</b>
            <p>01 &nbsp;어떤 시스템에서 발생했나요?</p>
            <p>02 &nbsp;현재 문제와 원하는 결과는 무엇인가요?</p>
            <p>03 &nbsp;업무 영향과 희망 완료일은 언제인가요?</p>
          </div>
        </section>
        <section class="panel standard-form">
          <div class="section-heading">
            <div>
              <span class="step-label">STEP 02 · 표준 의뢰서</span>
              <h2>의뢰 내용 확인</h2>
            </div>
            <span class="muted small">* 필수 입력</span>
          </div>
          <p v-if="notice" class="success" role="status">
            <CheckCircle2 :size="18" />{{ notice }}
          </p>
          <label
            >제목 <span class="required">*</span
            ><input
              v-model="form.title"
              required
              maxlength="150"
              placeholder="요청을 한 문장으로 요약해주세요"
          /></label>
          <div class="form-row">
            <label
              >요청 유형 <span class="required">*</span
              ><select v-model="form.requestType">
                <option
                  v-for="t in [
                    '신규개발',
                    '기능개선',
                    '오류수정',
                    '데이터요청',
                    '기타',
                  ]"
                  :key="t"
                >
                  {{ t }}
                </option>
              </select></label
            ><label
              >대상 시스템 <span class="required">*</span
              ><input
                v-model="form.targetSystem"
                required
                maxlength="100"
                placeholder="예: ERP, 그룹웨어"
            /></label>
          </div>
          <label
            >현상 및 요청내용 <span class="required">*</span
            ><textarea
              v-model="form.description"
              required
              maxlength="10000"
              rows="5"
              placeholder="현재 현상과 개선 요청을 작성해주세요"
            /></label
          ><label
            >업무영향도 <span class="required">*</span
            ><textarea
              v-model="form.businessImpact"
              required
              maxlength="2000"
              rows="3"
              placeholder="영향받는 부서, 인원, 업무 지연 등을 적어주세요"
            />
          </label>
          <div class="form-row">
            <label
              >긴급도 <span class="required">*</span
              ><select v-model="form.urgency">
                <option v-for="v in ['낮음', '보통', '높음', '긴급']" :key="v">
                  {{ v }}
                </option>
              </select></label
            ><label
              >희망완료일<input type="date" v-model="form.desiredDate"
            /></label>
          </div>
        </section>
      </div>
      <p v-if="error" class="error" role="alert">{{ error }}</p>
      <div class="form-actions">
        <span>접수 상태에서 수정할 수 있으며, 처리 시작 후에는 조회만 가능합니다.</span
        ><RouterLink class="button secondary" to="/requests">취소</RouterLink
        ><button class="button primary" :disabled="busy || analyzing">
          <Save :size="17" />{{
            busy ? "저장 중…" : editing ? "변경사항 저장" : "개발의뢰 접수"
          }}
        </button>
      </div>
    </fieldset>
  </form>
</template>

