# 안심집 (AnsimZip) — AI 코딩 도구용 프로젝트 설명서

이 파일은 Claude Code · Cursor 등 AI 도구가 매 세션 읽는다. 팀원 세 명의 AI가 같은 규칙을 알아야 코드가 갈라지지 않는다.
스택·규칙이 바뀌면 이 파일도 같이 고칠 것.

## 무엇을 만드나

곁에 물어볼 사람 없이 첫 임대차 계약을 하는 사람(자립준비청년, 외국인 유학생·이주노동자)의 보증금을 계약서 작성부터 입주까지 지키는 **웹 서비스**.
2026 AI·디지털 기반 사회문제 해결 챌린지(과기정통부·NIA) **서비스 개발 부문** 출품작. 3인 팀, 한국외대 정보통신공학과.

핵심 서사 "세 개의 틈": ①법의 틈 — 전입신고 대항력은 **익일 0시**, 은행 근저당은 **당일** 효력 ②제도의 틈 — 외국인은 체류지 변경신고 15일 이내 ③관계의 틈 — 조언자 0명.

### 기능 (2026-09-08 확정, 번호는 초기 아이디어 목록 기준)
- **④ 방어 특약 & 카톡 문구 생성** (메인) — 특약 템플릿 룰 매칭 + AI 문구, 중개사/임대인에게 보낼 카톡 복사 문구
- **⑧ 계약 타임라인 & 푸시 알림** (메인) — 전입신고·확정일자 D-Day. **익일 0시 발효를 D-Day 계산에 반드시 반영**
  - 입력 방식 2 (2026-09-19 추가): 카톡 대화 붙여넣기 → LLM이 일정을 JSON으로 추출(구조화 출력 강제, 서버 현재 시각 주입) → 사용자 [확인] 후에만 저장. 법정 기한과 어긋나는 안내는 노란색 "확인 필요"로만 표시(붉은색은 ③ 특약 위반 전용). **대화 원문 저장 금지, 이름·전화번호 마스킹 후 LLM 전송**
- **③ 잔금일 등기부 재검증** (부가) — 자동 발급 API 없음 → 사용자가 열람 PDF 업로드하면 파싱·비교
- **② 악성 임대인 조회** (부가) — 공식 오픈 API 없음 → 공개 명단 스냅샷 적재 + 기준일 표기
- 기반층: 쉬운 말 모드 / 다국어(EN·中·VN)

### 일정
- 09-30 참가신청서 · 11-03 상세기획서 · 12월 초 본선 발표 + 시연. **실제 개발 기간은 12월 초까지.**

## 기술 스택

| 영역 | 사용 | 비고 |
|---|---|---|
| 백엔드 | Java 21 · Spring Boot **4.1.1** · Spring Data JPA · Flyway · Lombok | `backend/` |
| 프론트 | React 19 · TypeScript · Vite · Tailwind 4 · shadcn/ui (radix-nova) · oxlint · Prettier | `frontend/`. `@/` = `src/`. 백엔드 호출은 `src/lib/api.ts` |
| 데이터 | PostgreSQL 16 · Redis 7 | `infra/docker-compose.yml` |
| 인프라 | Docker Compose · nginx · GitHub Actions | 클라우드 벤더는 대회 측 무상 제공분 확정 후 결정 |
| AI | Claude API (특약 문구·내용증명 생성) | 프롬프트·검증 규칙은 `backend/.../clause/` |

## Spring Boot 4 함정 — 3.x 블로그 따라 하면 여기서 막힘

- `spring-boot-starter-web` 은 없다 → **`spring-boot-starter-webmvc`**
- Flyway는 **`spring-boot-starter-flyway`** + `flyway-database-postgresql`
- 테스트 스타터가 모듈별로 쪼개짐: `-webmvc-test`, `-data-jpa-test`, `-flyway-test`
- 자바는 Gradle 툴체인으로 21 고정. 시스템 기본 JDK가 달라도 `./gradlew` 가 알아서 21을 쓴다
- 가상 스레드 켜져 있음 (`spring.threads.virtual.enabled: true`). `synchronized` 블록 안에서 I/O 하지 말 것

## 코드 규칙

### 패키지 구조 — 도메인별, 담당자별
```
backend/src/main/java/kr/ansimzip/
├─ auth/       로그인 · 토큰
├─ contract/   계약 정보
├─ clause/     특약 생성 (④)
├─ timeline/   일정 · 알림 (⑧)
├─ registry/   등기부 파싱 (③)
├─ landlord/   악성 임대인 조회 (②)
└─ common/     공통 (예외, 응답 형식, 설정)
```
각 도메인 안은 `controller / service / repository / domain(entity) / dto`. 새 도메인은 위 목록에 맞춰 만들고 이 파일에 추가.

### API
- 경로 `/api/v1/...`, REST + JSON
- 성공: 리소스 그대로 반환. 실패: **`application/problem+json`** (RFC 9457) — `common/` 의 전역 예외 핸들러가 담당
- 오래 걸리는 작업(등기부 파싱, AI 생성)은 202 + 잡 ID 반환 후 폴링
- 날짜는 `LocalDate`/`OffsetDateTime`, 타임존 **Asia/Seoul** 고정

### DB
- 스키마는 **Flyway만** 관리. `ddl-auto: validate` 고정, `update` 로 바꾸지 말 것
- 마이그레이션은 `backend/src/main/resources/db/migration/V{n}__{설명}.sql`. **머지된 파일은 절대 수정하지 않고 새 번호로 추가**
- 새 마이그레이션 만들기 전 main의 최신 번호 확인 (번호 충돌 단골)
- 등기부 원본(임대인 실명 포함)은 저장하지 않는다. 판단에 필요한 값(근저당 총액, 소유자 변동 여부)만 남긴다

### 표현 수위 — 법적 리스크
- 개별 물건·임대인을 "위험" 이라고 **단정하지 않는다**. 수치와 통용 기준을 나란히 놓고 판단은 사용자가 하게 한다
- 가격을 추정하지 않는다. 공시된 값끼리의 비율만 보여준다
- 등기부 관련 결과 화면에는 항상 "등기부 원본을 직접 확인하세요" 안내

### UI (프론트)
- 화면 작업 전에 **`docs/디자인시스템.md`를 먼저 읽는다.** 값의 원본은 `frontend/src/index.css` 의 `@theme inline`
- 색·글자 크기·반경은 토큰 클래스로만 쓴다 (`bg-surface`, `text-fg-muted`, `text-body`, `rounded-lg` …). 색 코드나 `text-[15px]` 같은 임의 값 금지
- 신호색의 뜻: 라임=진행·행동, 노랑(`amber`)=확인 필요, 코랄=**③ 특약 위반 전용**. shadcn `destructive` 도 코랄이므로 같은 규칙
- 제목·숫자는 `font-display`(Black Han Sans, 굵기 지정 금지), 나머지는 Pretendard. 다크 단일 테마

### 일반
- 한국어 주석 OK. 주석은 "왜"를 적고 "무엇"은 코드로
- 테스트: 도메인 서비스 로직은 단위 테스트, 컨트롤러는 `@WebMvcTest`. D-Day 계산은 반드시 테스트(익일 0시 케이스 포함)
- `.env` · API 키 · 비밀번호는 커밋 금지. 설정은 환경변수로 주입

## Git 규칙 (자세한 건 `docs/협업가이드.md`)

- `main` 직접 push 금지 (브랜치 보호 적용됨). 항상 `종류/이슈번호-설명` 브랜치 → PR → 리뷰 1명 → Squash merge
- 커밋 메시지: `feat:` `fix:` `docs:` `chore:` `refactor:` + 한국어 설명
- **커밋에 `Co-Authored-By: Claude` 같은 AI 서명을 넣지 않는다**
- PR은 기능 하나 단위로 작게. 내 도메인 패키지 밖의 파일(특히 `build.gradle.kts`, `application.yml`, `package.json`, `docker-compose.yml`)은 꼭 필요할 때만, 팀에 알리고 수정
- 팀 OS 혼재(맥 1 · 윈도우 2). 줄바꿈은 `.gitattributes`가 LF로 통일. 스크립트 예시는 `./gradlew` / `.\gradlew` 둘 다 적기

## 실행

```bash
npm run setup      # 처음 한 번
npm run dev        # DB·Redis(Docker) + 백엔드 8080 + 프론트 5173. 자세한 건 docs/개발환경.md
npm run format     # PR 전 포맷 (Spotless · Prettier). CI가 검사한다
```

- Java 는 Gradle 툴체인이 자동 다운로드 (foojay). 로컬 JDK 버전에 의존하지 말 것
- 설정값은 `application.yml`의 `${ENV:기본값}` 형태. 새 외부 연동 키는 `.env.example`에 이름만 추가
- 포맷은 도구가 맞춘다: Java = google-java-format AOSP(4칸), TS = Prettier. 손으로 정렬하지 말 것
- 프론트 개발 중 `/api`는 Vite 프록시 → 8080. 배포는 `frontend/nginx.conf`가 같은 역할

## 미해결 · 결정 대기

- 프론트엔드 뼈대만 있음(헬스체크 화면), 담당자 미정
- 클라우드 벤더: 대회 제공분 확정 후
- 특약 템플릿 10~15개 조사·검수 담당자 미정 — 이 서비스의 실질 자산
- 인터뷰 0건, 협력처 0건 (예선 배점 협력성 15점)
