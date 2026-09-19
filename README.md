# 안심집 (AnsimZip)

> 곁에 물어볼 사람 없이 첫 임대차 계약을 하는 사람의 보증금을,
> 계약서를 쓰는 순간부터 입주까지 지킨다.

2026 AI·디지털 기반 사회문제 해결 챌린지 · 서비스 개발 부문

---

## 확정 기능

2026-09-08 회의에서 확정. 기능 번호는 초기 아이디어 목록 기준입니다.

### 메인 기능

**④ 카톡 방어 특약 & 협상 문구 생성**
- **목적** — 특약 조항을 몰라 방어 장치 없이 계약서에 도장 찍는 상황 방지
- **내용** — 먹튀 방지 특약 생성 및 공인중개사/임대인에게 전달할 카카오톡 전송용 복사 문구 제공

**⑧ 계약 타임라인 스케줄러 & 푸시 알림**
- **목적** — 전입신고·확정일자 등 주요 날짜를 놓쳐 대항력 보호를 받지 못하는 실수 방지
- **내용** — 계약 단계별 전입신고 D-Day 관리 및 주요 일정 알림

### 부가 기능

**② HUG 악성 임대인 실시간 조회**
- **목적** — 상습 사기 임대인과의 계약 사전 차단
- **내용** — 공공 API 대조를 통한 상습 채무불이행자 여부 검증

> ⚠️ **확인 필요** — 조사 결과 **공식 오픈 API가 없습니다.** 안심전세포털·안심전세앱·국토부 정보공개로만 조회 가능합니다.
> 공개 명단을 스냅샷으로 적재하고 기준일을 표기하는 방식으로 재설계가 필요합니다. 9/12 회의 안건.

**③ 잔금일 등기부 자동 재검증**
- **목적** — 전입신고 효력(다음 날 0시)보다 은행 대출(당일)이 먼저 걸리는 '계약 당일 기습 대출' 허점 차단
- **내용** — 잔금 당일 기습 대출 감지 및 입금 중단 알림

> ⚠️ **확인 필요** — 등기부 **자동 발급이 막혀 있습니다.** 법원 등기정보광장 Open API는 통계 데이터만 제공하고,
> 개별 등기사항증명서 열람은 유료 스크래핑 API(CODEF 등) + 사업자 계약이 필요합니다.
> 사용자가 열람 PDF를 업로드하면 파싱·비교하는 방식으로 재설계가 필요합니다. 9/12 회의 안건.

---

## 9/12 회의 안건

각자 생각해오기로 한 항목입니다. **현재 상태** 칸은 9/9 기준으로 프로토타입에서 확인된 내용이며, **확정이 아니라 검토용 출발점**입니다.

| # | 안건 | 현재 상태 (9/9) |
|---|---|---|
| 1 | **웹 기반** | 확정. PWA(설치형 웹앱)로 갈지 결정 필요 — 심사가 "앱 형태"를 기대할 여지가 있음 |
| 2 | **프론트엔드 기술 스택** | 미착수. React + TypeScript + Vite 검토 중 |
| 3 | **백엔드 기술 스택** | Spring Boot 4.1.1 · Java 21 로 프로토타입 **동작 확인 완료** |
| 4 | **백엔드 ↔ 프론트 응답 방식** | REST/JSON · 성공은 리소스 그대로 · 실패는 `problem+json` · 긴 작업은 잡 폴링 (검토안) |
| 5 | **민간업체 (클라우드)** | **지금 정하지 말 것.** 대회가 민간 클라우드를 무상 제공하며 벤더는 접수 후 확정됨 |
| 6 | **서버** | 단일 VM · Docker Compose · nginx (검토안). 3인 규모에 쿠버네티스는 부적합 |
| 7 | **데이터베이스** | PostgreSQL 16 + Redis 7 로 프로토타입 **동작 확인 완료** |

### 그 외 결정할 것

- **타겟 사용자** — 자립준비청년 / 외국인 유학생·이주노동자. 두 집단을 **"곁에 물어볼 사람 없이 첫 임대차 계약을 하는 사람"** 한 문장으로 묶는 안
- **역할 분담** — 프론트엔드 담당자 지정
- **특약 템플릿** — 10~15개 조사·검수 담당자 지정 (이 서비스의 실질 자산)
- **쉬운 말 모드 / 다국어** 추가 여부

### 참고: 공모전 일정

| 시점 | 제출물 |
|---|---|
| 9. 30. | **참가신청서만** |
| 11. 3. | 상세기획서 (200MB 압축) |
| 12월 초 | 본선 발표자료 + 서비스 결과물 |

9/30이 마감이 아니라 **실제 개발 기간이 12월 초까지 약 12주** 있습니다.

---

## 기술 스택

| 영역 | 사용 |
|---|---|
| 백엔드 | Java 21 · Spring Boot 4.1.1 · Spring Data JPA · Flyway |
| 프론트 | React · TypeScript · Vite · Tailwind + shadcn/ui |
| 데이터 | PostgreSQL 16 · Redis 7 |
| 인프라 | Docker Compose · nginx · GitHub Actions |

> 9/12 회의에서 최종 확정. 위는 동작을 확인한 프로토타입 기준입니다.

---

## 처음 시작하기

### 1. 사전 준비 (각자 한 번만)

세 가지만 설치하면 됩니다.

| | 무엇 | 어디서 |
|---|---|---|
| 1 | **Java 21** (Temurin) — 버전 꼭 21 | https://adoptium.net |
| 2 | **Node.js LTS** | https://nodejs.org |
| 3 | **Docker Desktop** | https://www.docker.com |

> **PostgreSQL · Redis · Gradle 은 설치하지 마세요.** Docker와 프로젝트가 알아서 처리합니다.
> 직접 설치하면 포트가 겹쳐서 원인 찾기 어려운 문제가 생깁니다.

확인:

```bash
java -version    # 21.0.x 로 시작해야 함
node -v          # v22 이상
docker --version
```

### 2. 클론

```bash
git clone https://github.com/seoktae-lee/ansimzip.git
cd ansimzip
```

### 3. DB 실행

Docker Desktop을 켠 상태에서:

```bash
docker compose -f infra/docker-compose.yml up -d
```

### 4. 백엔드 실행

```bash
cd backend
./gradlew bootRun      # 윈도우는  .\gradlew bootRun
```

### 5. 확인

```bash
curl http://localhost:8080/api/v1/health
```

이렇게 나오면 성공입니다.

```json
{
  "status": "UP",
  "time": "2026-09-09T...+09:00",
  "database": "connected",
  "migration": "applied"
}
```

---

## 자주 쓰는 명령

```bash
# DB 켜기 / 끄기
docker compose -f infra/docker-compose.yml up -d
docker compose -f infra/docker-compose.yml down

# DB 완전 초기화 (데이터까지 삭제)
docker compose -f infra/docker-compose.yml down -v

# 백엔드 실행 / 테스트
cd backend && ./gradlew bootRun
cd backend && ./gradlew test
```

---

## 폴더 구조

```
ansimzip/
├─ backend/     Spring Boot (Java 21)
│  └─ src/main/java/kr/ansimzip/
│     ├─ auth/          로그인 · 토큰
│     ├─ contract/      계약 정보
│     ├─ clause/        특약 생성
│     ├─ timeline/      일정 · 알림
│     ├─ registry/      등기부 파싱
│     └─ common/        공통
├─ frontend/    React + Vite
├─ infra/       docker-compose · nginx · 배포 스크립트
└─ docs/        설계 문서
```

**도메인 패키지는 담당자별로 나눠져 있습니다.** 서로 다른 폴더를 만지면 Git 충돌이 거의 나지 않습니다.

---

## 협업 규칙

> 자세한 절차(이슈 → 브랜치 → PR → 리뷰 → 머지, 충돌 해결, 자주 쓰는 명령)는 **[docs/협업가이드.md](docs/협업가이드.md)** 를 보세요.
> AI 도구가 읽는 프로젝트 규칙은 [CLAUDE.md](CLAUDE.md) 에 있습니다.

### 브랜치

`main`에 직접 push하지 않습니다. 항상 브랜치를 파서 PR로 합칩니다.

```bash
git switch main && git pull          # 1. 최신 상태로
git switch -c feat/특약추천           # 2. 브랜치 파기
# ... 작업 ...
git add . && git commit -m "feat: 특약 템플릿 룰 매칭 추가"
git push -u origin feat/특약추천      # 3. 올리고 GitHub에서 PR 생성
```

리뷰어 1명이 승인하면 **Squash and merge**. `main`은 브랜치 보호가 걸려 있어 직접 push가 막힙니다.

### 커밋 메시지

```
feat:     기능 추가
fix:      버그 수정
refactor: 리팩터링
docs:     문서
chore:    설정 · 빌드
```

### 지켜야 할 것

- **작업 시작 전 항상 `git pull`.** 충돌 크기는 main에서 떨어져 있던 시간에 비례합니다
- **PR은 작게, 자주.** 기능 하나 끝날 때마다 올립니다
- **DB 마이그레이션 파일은 한 번 머지되면 수정 금지.** 항상 새 번호(`V2__`, `V3__`)로 추가합니다
- `build.gradle.kts` · `package.json`을 건드릴 땐 단톡방에 한마디. 여기가 충돌 단골입니다

---

## 주의

- `.env` 는 절대 커밋하지 않습니다. API 키가 들어갑니다
- `ddl-auto` 는 `validate` 로 고정입니다. `update` 로 바꾸면 스키마가 사람마다 갈라집니다
