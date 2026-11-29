# CONNECT: 개발의뢰(CSR) 업무 포털

그룹사 개발 의뢰(CSR)의 접수부터 완료까지를 처리하는 업무 포털입니다. 요청자가 의뢰를 접수하면 관리자가 담당자를 배정하고, 개발담당자가 답변과 진행 상태를 기록합니다. 요청자는 완료 결과를 평가하거나 같은 접수번호로 보완을 요청할 수 있습니다. 의뢰서 작성을 돕기 위해 자연어로 쓴 요청을 표준 의뢰서 초안으로 정리해 주는 보조 기능도 있습니다.

사내 공모전 출품작으로 직접 설계·개발했으며, 본부 대표 작품으로 선정됐습니다. 이 저장소는 개인이 정리한 시연용 사본이며, 화면과 예시 데이터의 인물·조직·업무는 가상입니다.

> This repository is a standalone source snapshot for portfolio review. It uses a fresh local database and starts with a mock AI provider; a Gemini API key is optional.

## 핵심 흐름

```mermaid
flowchart LR
  A[요청자: 자연어 입력] --> B[AI: 7개 항목 초안]
  B --> C[요청자: 수정·접수]
  C --> D[관리자: 담당자 배정]
  D --> E[개발담당자: 답변·진행·완료]
  E --> F{요청자 결과 확인}
  F -->|만족도 1~5점| G[결과 확정]
  F -->|보완 요청| E
```

- **역할별 처리:** 요청자, 개발담당자, 관리자 권한을 서버에서 검사합니다. 담당자 배정과 상태 변경은 의뢰 본문 수정과 분리했습니다.
- **처리 이력과 재작업:** 상태·답변·평가 이력을 저장하고 완료 차수별 만족도와 보완 요청을 같은 의뢰에 연결합니다.
- **인증과 무결성:** BCrypt 비밀번호 해시, HttpOnly 세션, CSRF 보호, 낙관적 잠금 버전 검사를 사용합니다.
- **의뢰서 작성 보조(선택 기능):** 자연어 요청에서 제목, 요청유형, 대상시스템, 현상 및 요청내용, 업무영향도, 긴급도, 희망완료일 초안을 제안합니다. 사용자가 확인하고 수정한 뒤 저장합니다.
- **의뢰서 작성 보조(선택 기능) 구현 교체:** `AnalysisService`를 통해 기본 Mock과 Google Gemini REST 구현을 선택합니다. API 키는 백엔드 환경변수에서만 읽습니다.

## 화면

| AI 분석 후 수정 가능한 의뢰서 | 관리자 담당자 배정 |
|---|---|
| ![개발의뢰 작성](docs/images/request-form.png) | ![담당자 배정](docs/images/admin-assignment.png) |

추가 화면: [로그인](docs/images/login.png) · [개발담당자 완료 처리](docs/images/developer-completed.png)

## 기술 구성

| 영역 | 기술 |
|---|---|
| 프론트엔드 | Vue 3, Vite, Vue Router, Playwright |
| 백엔드 | Java 21, Spring Boot 3, Spring Security, JDBC |
| DB | PostgreSQL 17, Flyway |
| AI | Mock 기본 제공, Google AI Studio Gemini REST 선택 |

`frontend/src/views`에 로그인·대시보드·의뢰 작성/목록/상세·사용자 관리 화면이 있습니다. `backend/src/main/java/com/group/csr`에는 인증, 권한, 의뢰 처리, AI 분석이 있습니다. DB 정의는 `backend/src/main/resources/db/migration/V1__initial_schema.sql`에 있습니다.

## 로컬 실행

Windows PowerShell 기준입니다. Java 21, Node.js 22.12 이상, pnpm, Docker Desktop이 필요합니다. `compose.yaml`은 빈 로컬 PostgreSQL을 띄우는 선택적 실행 보조 파일이며 DB 데이터나 접속 비밀값을 포함하지 않습니다. **이 공개용 사본은 새 로컬 DB에서만 실행하세요.** 기존 운영 또는 개인 프로젝트 DB의 Flyway 이력과 호환되지 않습니다.

```powershell
Copy-Item .env.example .env
# .env에서 DB_PASSWORD와 DEMO_PASSWORD에 각자 정한 값을 입력합니다.
.\scripts\start.ps1
```

`http://127.0.0.1:15174`에서 `demo`, `admin`, `choi.dev` 등 가상 계정으로 로그인할 수 있습니다. 각 계정의 최초 비밀번호는 로컬 `.env`의 `DEMO_PASSWORD` 값입니다. `.env`는 Git에서 제외됩니다. 기본 `AI_PROVIDER=mock`으로 AI 분석부터 접수까지 API 키 없이 시험할 수 있습니다.

실제 Gemini를 연결하려면 `.env`에서 `AI_PROVIDER=gemini`로 바꾸고 `GEMINI_API_KEY`를 설정한 뒤 다시 시작하세요. 브라우저에 키를 넣지 않습니다. 실행 종료는 `.\scripts\stop.ps1`입니다.

## 검증

```powershell
.\scripts\test.ps1          # PostgreSQL 통합 테스트와 프론트엔드 빌드
pnpm --dir frontend exec playwright install chromium # 최초 한 번
.\scripts\test-browser.ps1  # 포털 실행 중 브라우저 흐름 테스트
.\scripts\test-gemini.ps1   # 선택: 실제 Gemini 호출, API 사용량 발생
```

테스트는 별도의 `csrportal_test` DB를 사용합니다. 2026-11-25 공개용 사본 기준 백엔드 33개 테스트, 프론트 빌드, 브라우저 흐름 3개가 통과했습니다. 실제 Gemini 호출 테스트 2개는 키와 API 사용량이 필요해 기본 실행에서 제외됩니다. `frontend/tests`에는 로그인·로그아웃, 의뢰 작성과 역할별 흐름이 있고, `backend/src/test`에는 인증·권한·AI 응답·의뢰 처리·완료 평가 검증이 있습니다.

## 범위

실제 회사 시스템이나 SSO와 연결되지 않은 개인 시연용 코드입니다. 첨부파일, 알림, 장기 감사 로그, 로그인 시도 제한은 포함하지 않았습니다. 화면의 데이터와 계정은 모두 예시입니다.
