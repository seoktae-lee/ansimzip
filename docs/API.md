# 안심집 API 명세서 v1.0

---

## 0. 먼저 읽기 — 화면 시안과 달라진 점

| 화면 | 시안 | 이 명세서 | 이유 |
| --- | --- | --- | --- |
| 전월세 전환율 결과 | 적정 월세 | 계약 전 목록 3번으로 두되 **"적정 월세"라고 표시하지 않는다** | 법정 전환율은 기존 계약을 바꿀 때만 적용. 신규 계약 "적정 월세"로 쓰면 오안내 |
| 공시가격 결과 | 실거래 평균가 | **평균가 삭제**, 같은 건물 거래 목록만 | 가격 추정 금지 규칙 |
| 공시가격 결과 | 보증금 비율 없음 | **`depositRatio`(보증금 ÷ 공시가격 %) 맨 위에 추가** | 화면 제목이 묻는 값 |
| 공시가격 · 오피스텔 | 공시가격 표시 | 오피스텔은 **국세청 기준시가 파일을 DB에 적재**해서 조회하고 화면에 "기준시가"로 표시 | 오피스텔은 공시가격이 아니라 국세청 기준시가를 파일로 고시(매년 1월 1일) |
| 주소 입력 (전 화면) | 카카오 지도 검색 | **도로명주소 API 하나로 통일** (`GET /addresses`) | 주소 필드가 갈라지지 않게. 키 승인 완료 |
| 명단 조회 결과 | 미반환 채무액 표시 | **채무액 칸 삭제**. 같은 이름 여러 명이면 목록 | HUG 응답에 채무액 필드 없음 |
| 등기부 입력 | 상세주소 직접 입력/검색 두 버전 | 주소 검색 + 동·호 입력 하나로. 이미 넣은 주소가 있으면 채워서 보여줌 | — |
| 등기부 결과 · 계약 전 | "새로 생긴 근저당", 비교 기준 | 계약 전(첫 업로드)은 **"기록된 것"만**. "새로"는 전입 다음 날에만 | 첫 업로드엔 비교 대상이 없음 |
| 등기부 결과 버튼 | 중개사 문구 만들기 | **따로 화면을 만들지 않고 쉬운 말 탭 "부동산 용어 치환"으로 이동**(시작 문장만 채움, 8-10) | 2026-11-14 결정. 같은 일을 하는 화면을 둘 두지 않음 |
| 상세 상단 번호 | 2/5, 4/6, 5/5 뒤섞임 | **목록 순서로 자동 계산** | — |
| 내 정보 | 이름 | **닉네임**(카카오에서 받음, 수정 가능) | 실명 불필요 |

---

## 1. 담당과 패키지

| 패키지 (`kr.ansimzip.*`) | 내용 | 담당 |
| --- | --- | --- |
| `auth/` | 카카오 · 구글 로그인 · 로그아웃 · `GET /me` · users 테이블 | 석태 |
| `user/` | `PATCH /me` · `DELETE /me` (내 정보 · 탈퇴) | 동규 |
| `contract/` | 내 계약(주소·금액·날짜) | 석태 |
| `timeline/` | 계약 전·중·후 할 일, 내 일정, D-Day, 완료 상태, 카톡 일정 추출, 알림 | 석태 |
| `check/` | 계약 중 외부 조회: 사업자 상태(국세청), 건축물대장(건축HUB) | 석태 |
| `clause/` | 표준 특약 대조 | 석태 |
| `registry/` | 등기부 PDF 분석 · 비교 · 소유자 이름 대조 | 동규 |
| `landlord/` | HUG 상습 채무불이행자 명단 조회 | 동규 |
| `price/` | 공시가격 · 실거래가 · 보증금 비율 | 동규 |
| `easy/` | 쉬운 말 (해석 · 치환) | 동규 |
| `common/` | 에러 형식, `Clock`, 작업(job), 주소 검색, LLM 클라이언트, 마스킹 | 석태 |

- 다른 사람 패키지의 코드는 **호출만** 하고 고치지 않는다. 필요하면 상대에게 요청.
- 공통(`common/`)은 석태가 첫 PR(뼈대)로 올린다. 동규형은 그 위에서 시작.

---

## 2. 공통 규칙 [확정]

### 2-1. 기본

| 항목 | 규칙 |
| --- | --- |
| 경로 | `/api/v1/` + 복수형 명사, kebab-case. 예 `/registry-checks`, `/easy-texts` |
| 형식 | 요청·응답 `application/json; charset=UTF-8`. 파일만 `multipart/form-data` |
| JSON 키 | camelCase. 불리언은 `is`·`has` 접두 (`isForeigner`, `hasAddress`). 단 enum으로 충분하면 enum |
| ID | 숫자 `Long`. 작업 ID(`jobId`)만 문자열 UUID |
| 날짜 | `"2026-11-06"` (LocalDate) |
| 시각 | `"2026-11-06T09:30:00+09:00"` (OffsetDateTime, Asia/Seoul) |
| 시각만 | `"09:30"` (LocalTime) |
| 금액 | **원 단위 정수(Long)**. 화면 "만 원" ↔ 원 변환은 프론트 `src/lib/money.ts`의 `toWon` · `toManwon`에서만 |
| 면적 | ㎡, 소수 둘째 자리까지 숫자. 평 → ㎡ 변환(× 3.3058)은 프론트에서 |
| 비율 | % 숫자, 소수 첫째 자리. 예 `87.0` |
| enum | `UPPER_SNAKE` 문자열. **화면 글자는 프론트 i18n이 고른다**(서버는 한국어 문구를 보내지 않음. 예외: 쉬운 말 결과, 외부 원문) |
| 빈 값 | 키는 항상 보내고 값은 `null`. 빈 목록은 `[]` |
| 성공 | 리소스를 그대로 반환(감싸는 `data` 없음). 목록은 배열 또는 `{ totalCount, items }`(페이지가 있을 때만) |
| 생성 | `201` + 생성된 리소스 · 삭제 `204` · 비동기 접수 `202` |
| 오늘 날짜 | 서버 `Clock` 빈 기준. 프론트는 D-Day를 **계산하지 않고** 서버 값(`today`, `dDay`)을 쓴다 (시연 때 날짜 조작) |
| 타임아웃 | 외부 API 호출 5초, LLM 20초 |

### 2-2. 로그인 (세션 쿠키)

- 카카오 · 구글 로그인([구글로그인_API.md](구글로그인_API.md)). 서버 세션(Spring Session + Redis), 쿠키 이름 `SESSION`, httpOnly · Secure · SameSite=Lax, 30일.
- 프론트는 토큰을 다루지 않는다. `fetch`에 `credentials: "include"` 불필요(같은 도메인).
- 로그인이 필요한 API에 로그인 없이 오면 `401` + `code: "AUTH_REQUIRED"` → 프론트가 **로그인 바텀시트**를 띄운다.
- 로그인 없이 되는 것: 할 일 목록(템플릿), 주소 검색, 공시가격, 명단 조회, 계약 전 등기부 분석(결과만 보고 저장 안 함), 사업자 상태, 건축물대장.
- 로그인이 필요한 것: 쉬운 말(하루 횟수를 사람마다 세려고, 8-10), 내 계약·일정 저장, 완료 상태 저장, 카톡 일정 추출, 전입 다음 날 등기부(비교하려면 이전 결과가 저장돼 있어야 함), 표준 특약 대조, 알림.

### 2-3. 실패 응답 (RFC 9457 `application/problem+json`)

```json
{
  "type": "https://ansimzip.kr/problems/registry-not-pdf",
  "title": "PDF 파일이 아니에요",
  "status": 400,
  "detail": "등기부 열람 PDF만 올릴 수 있어요.",
  "instance": "/api/v1/registry-checks",
  "code": "REGISTRY_NOT_PDF",
  "errors": []
}
```

- 화면은 **`code`로만 분기**한다. `title`·`detail`은 개발용(로그·디버깅).
- 입력 검증 실패(`VALIDATION_FAILED`)는 `errors: [{ "field": "deposit", "reason": "REQUIRED" }]`. `reason`: `REQUIRED` `INVALID_FORMAT` `OUT_OF_RANGE` `TOO_LONG`. 화면은 이 `field` 칸을 테두리로 강조하고 아래에 안내 문구(`FieldError`)를 단다. **신호색(코랄·amber)은 쓰지 않는다** — 코랄은 특약 위반 전용이라 입력 오류에 쓰면 위반으로 오해한다(디자인시스템.md 1장).
- 에러 코드 전체 목록은 **11장**.

### 2-4. 오래 걸리는 작업 (job) [확정]

등기부 분석 · 카톡 일정 추출 · 표준 특약 대조는 `202`로 접수하고 폴링한다.

```
POST ...            → 202 { "jobId": "6f1c…", "status": "PENDING" }
GET /api/v1/jobs/{jobId}   (1초 간격, 60초 지나면 프론트가 중단 → "시간이 오래 걸려요" 안내)
```

`GET /api/v1/jobs/{jobId}` 응답:

```json
{
  "jobId": "6f1c2a9e-…",
  "type": "REGISTRY_CHECK",
  "status": "RUNNING",
  "steps": [
    { "code": "ADDRESS", "status": "DONE" },
    { "code": "OWNERSHIP", "status": "DONE" },
    { "code": "MORTGAGE", "status": "RUNNING" },
    { "code": "RESTRICTION", "status": "PENDING" }
  ],
  "resultId": null,
  "result": null,
  "error": null
}
```

| 필드 | 값 |
| --- | --- |
| `type` | `REGISTRY_CHECK` · `SCHEDULE_EXTRACTION` · `CLAUSE_CHECK` |
| `status` | `PENDING` · `RUNNING` · `DONE` · `FAILED` |
| `steps` | 등기부만 4단계(로딩 화면 체크리스트). 나머지는 `[]` |
| `resultId` | 저장되는 결과면 그 ID (등기부 `registryCheckId`) |
| `result` | 저장 안 되는 결과면 결과 본문 (카톡 추출 후보, 특약 대조, 비로그인 등기부) |
| `error` | `FAILED`일 때 `{ "code": "REGISTRY_PARSE_FAILED" }` |

- 작업은 Redis에 30분 보관 후 삭제. 지난 jobId → `404 JOB_NOT_FOUND`.
- 로그인 사용자의 작업은 본인만 조회. 비로그인 작업은 jobId를 아는 사람만(UUID).

### 2-5. 개인정보 [확정]

- LLM으로 가는 모든 글은 `common/privacy/Masker`를 거친다: 전화번호 → `[전화]`, 이메일 → `[이메일]`, 주민번호 → `[주민번호]`, 계좌번호 → `[계좌]`. 사람 이름은 "○○님/씨" 패턴만 `[이름]`. 카톡 참여자 이름은 `[참여자]`: 말풍선 복사 `[홍길동] [오후 2:00]`, 휴대폰 대화 내보내기 `2026년 11월 1일 오후 2:00, 홍길동 :` · `2026. 11. 1. 오후 2:00, 홍길동 :` · 영어 `Nov 1, 2026 at 2:00 PM, Name :`, PC CSV `2026-11-01 14:00:00,"홍길동",`. 연도 없는 보통 메시지 `오후 2:00, 잔금 : 3억`은 남긴다.
- **저장하지 않는 것**: 카톡 원문, 쉬운 말 입력·결과, 등기부 PDF(보관 없이 분석 직후 폐기, 8-7), 등기부의 이름·주소, 명단 조회한 이름, 송금 통장 예금주.
- 등기부 소유자 이름은 HMAC-SHA256(서버 비밀키 `NAME_HASH_SECRET`)으로만 저장해서 계약 중 1번 대조에 쓴다.
- 로그에 요청 본문을 남기지 않는다(이름·주소가 섞임).

### 2-6. 호출 횟수 제한

LLM을 쓰는 API(카톡 추출, 특약 대조)는 사용자(비로그인은 IP)당 **시간당 30회**. 넘으면 `429 RATE_LIMITED`.
두 API를 합친 서비스 전체 **하루 `LLM_DAILY_TOTAL`회**(기본 300, 한국 시간 자정에 다시 채움). 넘으면 `429 AI_QUOTA_EXCEEDED`. 계정을 여러 개 만들어도 GPT 비용이 여기서 멈추게 하려는 것이다. 사람당 한도에 걸린 요청은 전체 횟수에 넣지 않는다.

쉬운 말은 Gemini 무료 등급 한도 안에서 쓰려고 따로 센다(8-10): 한 사람 **하루 10회**(`429 RATE_LIMITED`), 서비스 전체 **하루 `EASY_DAILY_TOTAL`회**(`429 AI_QUOTA_EXCEEDED`). 날짜는 한국 시간, 자정에 다시 채운다.

---

## 3. 이름 사전 [확정]

Java 필드 · JSON 키 · TS 타입 · DB 컬럼(snake_case로)이 모두 이 이름을 쓴다.

| 한글 | 코드 | 비고 |
| --- | --- | --- |
| 계약 / 집주인 / 중개사 / 대리인 | `contract` / `landlord` / `agent` / `proxy` | `broker`·`owner`(집주인 뜻으로) 쓰지 않기 |
| 등기부상 소유자 | `owner` | 등기부 맥락에서만 |
| 계약 단계 | `phase`: `BEFORE` `DURING` `AFTER` | |
| 집 유형 | `houseType`: `VILLA`(연립·다세대) `OFFICETEL` `APARTMENT` `HOUSE`(단독·다가구) | |
| 계약 형태 | `leaseType`: `JEONSE` `MONTHLY` | 반전세 = `MONTHLY` |
| 보증금 / 월세 | `deposit` / `monthlyRent` | 원 |
| 계약일 | `contractDate` | |
| 계약금 낸 날 / 중도금 / 잔금일 | `downPaymentDate` / `interimPaymentDate` / `balanceDate` | |
| 이사일(입주) | `moveInDate` | 비어 있으면 잔금일로 계산 |
| 전입신고 한 날 | `moveInReportDate` | 실제로 한 날 |
| 중개보수 내는 날 | `brokerFeeDate` | |
| 계약 끝나는 날 | `leaseEndDate` | |
| 확정일자 / 임대차 신고 / 체류지 변경신고 / 반환보증 | `fixedDate` / `leaseReport` / `residenceChangeReport` / `depositGuarantee` | |
| 외국인 / 언어 | `isForeigner` / `language`: `ko` `en` `zh` `vi` `ja` | 온보딩 화면 4개 언어 + 한국어 |
| 닉네임 | `nickname` | 실명 아님 |
| 도로명주소 / 지번주소 | `roadAddress` / `jibunAddress` | |
| 동 / 호 | `dong` / `ho` | `dong`은 문자열이고 숫자가 아닌 값도 허용(`"101"`, `"가"`, `"B"`). `ho`는 숫자만 문자열로(`"1204"`). 단 오피스텔은 `"A-101"`처럼 숫자가 아닌 값도 허용(8-9). "동"·"호" 글자는 프론트가 붙임 |
| 행정코드 · 필지번호 | `admCd`(10자리) · `pnu`(19자리) | 4-2 |
| 공시가격 / 보증금 비율 | `officialPrice` / `depositRatio` | 오피스텔의 `officialPrice`는 국세청 기준시가. `officialPriceType`으로 구분 |
| 실거래 | `trade` | 매매 실거래 |
| 등기부 확인 1회 | `registryCheck` | |
| 열람 일시 | `issuedAt` | 등기부를 뗀 시각 |
| 근저당 / 채권최고액 | `mortgage` / `maxClaimAmount` | |
| 압류 / 가압류 / 경매개시결정 / 임차권등기 | `SEIZURE` / `PROVISIONAL_SEIZURE` / `AUCTION` / `LEASEHOLD_REGISTRATION` | `restriction.type` |
| 접수일 / 접수번호 | `receiptDate` / `receiptNo` | 등기 비교의 기준 |
| 신탁 | `trust` | |
| 처리 중인 등기신청 | `pendingApplication` | |
| 상습 채무불이행자 명단 | `defaulter` | "악성 임대인"은 코드에 쓰지 않기 |
| 표준 특약 | `standardClause` | |
| 할 일 / 내 일정 | `task` / `event` | |

---

## 4. 공통 값

### 4-1. 상태 enum

| 이름 | 값 | 화면 |
| --- | --- | --- |
| `checkResult` | `NO_ISSUE` · `NEEDS_CHECK` · `VIOLATION` | 특이사항 없음(회색) · 확인 필요(노랑 amber) · 특약 위반(코랄). **`SAFE`·`DANGER`는 만들지 않는다** |
| `taskStatus` | `TODO` · `DONE` · `SKIPPED` | 회색 동그라미 · 라임 체크 · 회색 점선(나중에 할게요) |
| `eventSource` | `CONTRACT` · `USER` · `EXTRACTED` | 계약 날짜에서 · 직접 추가 · 카톡에서 (셋 다 타임라인 왼쪽 핑크) |
| `eventType` | `CONTRACT` · `DOWN_PAYMENT` · `INTERIM_PAYMENT` · `BALANCE` · `MOVE_IN` · `MOVE_IN_REPORT` · `BROKER_FEE` · `LEASE_END` · `OTHER` | `OTHER`만 사용자가 제목을 씀 |
| `registryCheckPurpose` | `BEFORE_CONTRACT` · `BEFORE_BALANCE` · `AFTER_MOVE_IN` | 계약 전 · 잔금 송금 전 · 전입신고 다음 날 (3회) |
| `defaulterMatch` | `MATCHED` · `NOT_MATCHED` · `UNAVAILABLE` | 명단 API 장애를 "없음"으로 보여주면 안 됨 |
| `ownerNameMatch` | `MATCHED` · `NOT_MATCHED` · `NOT_PROVIDED` · `NO_REGISTRY` | 이름 안 넣음 · 등기부 없음 |
| `flagCode` | `LEGAL_DEADLINE_EXCEEDED` · `DATE_ORDER` · `PAST_DATE` | 노란 "확인 필요"의 이유 |

### 4-2. 주소 키 (공시가·실거래·건축물대장·등기부 공통)

도로명주소 API 결과에서 서버가 만든다. 프론트는 받은 그대로 다시 보낸다.

| 키 | 만드는 법 | 예 |
| --- | --- | --- |
| `admCd` | 도로명주소 `admCd` | `1123011000` |
| `sigunguCd` / `bjdongCd` | `admCd` 앞 5 / 뒤 5 | `11230` / `11000` |
| `mainNo` / `subNo` | `lnbrMnnm` / `lnbrSlno` (**지번** 본번·부번, 문자열). 도로명 건물번호(`buldMnnm`)가 아님 | `"270"` / `"0"` |
| `isMountain` | `mtYn == "1"` | `false` |
| `pnu` | `admCd` + (산 `2` / 일반 `1`) + 본번 4자리 + 부번 4자리 | `1123011000102700000` |
| `lawdCd` (실거래 요청용) | `admCd` 앞 5 | `11230` |

**법정동코드 변경 (2026년):** 경기 화성시(2026-02-01), 인천·전남광주통합특별시(2026-07-01)의 코드가 바뀌었다. 도로명주소 API는 새 코드를 주지만, 옛 코드로만 조회되는 외부 자료가 있다. 옛 코드와 새 코드의 대응은 `backend/src/main/resources/data/adm_code_map.csv` 한 파일에서 읽는다(원본: 행정표준코드관리시스템 변경 안내). 한 옛 코드가 여러 새 코드로 나뉜 경우가 있으므로 새 코드에서 옛 코드를 찾는 방향으로 쓴다.

| 자료 | 받는 코드 (2026-11-01 호출 확인) |
| --- | --- |
| 실거래가 | 새 코드만. 옛 `lawdCd`는 오류 없이 0건 |
| 브이월드 공동주택가격 | 인천·전남광주는 옛 코드만, 화성은 둘 다 |
| 국세청 기준시가 파일 | 옛 코드(2026-01-01 기준) |
| 건축HUB 건축물대장 | 미확인 (석태) |

---

## 5. 할 일 코드 (`taskCode`) [확정]

제목·설명은 프론트 i18n 키 `task.<taskCode>.title` / `.desc`. 순서는 서버가 `order`로 보낸다. 상세 화면 상단 "계약 후 · 3/5"의 숫자는 적용 대상 안의 순번 / `totalCount`(8-4).

| phase | order | taskCode | 화면 이름 | 담당 | 상세에서 쓰는 API |
| --- | --- | --- | --- | --- | --- |
| BEFORE | 1 | `REGISTRY_BEFORE_CONTRACT` | 등기부 올려서 주소·빚 확인 | 동규 | `POST /registry-checks` |
| BEFORE | 2 | `DEPOSIT_RATIO` | 보증금이 공시가격의 몇 %인지 | 동규 | `GET /housing-prices` |
| BEFORE | 3 | `RENT_CONVERSION` | 전월세 전환율 확인 | 동규 | 브라우저 계산 · 저장 없음(8-4 아래) |
| BEFORE | 4 | `DEFAULTER_LIST` | 집주인 이름 공개 명단 조회 | 동규 | `GET /defaulters` |
| BEFORE | 5 | `LANDLORD_TAX` | 집주인 밀린 세금 확인 | 동규 | 없음(안내 + 링크) |
| DURING | 1 | `LANDLORD_IDENTITY` | 집주인 본인 확인 | 석태 | `POST /registry-checks/owner-match` |
| DURING | 2 | `PROXY_CHECK` | 대리인 위임 확인 | 석태 | `POST /registry-checks/owner-match` (입력한 예금주 이름 대조) |
| DURING | 3 | `AGENT_LICENSE` | 중개사 등록·영업 확인 | 석태 | `POST /business-status` |
| DURING | 4 | `CONTRACT_LEDGER_MATCH` | 계약서·건축물대장 대조 | 석태 | `GET /building-ledgers` + `POST /registry-checks/owner-match` |
| DURING | 5 | `STANDARD_CLAUSE` | 표준 특약 대조 | 석태 | `POST /clause-checks` |
| AFTER | 1 | `REGISTRY_BEFORE_BALANCE` | 잔금 보내기 전 등기부 확인 | 동규 | `POST /registry-checks` |
| AFTER | 2 | `MOVE_IN_REPORT` | 잔금 송금 후 전입신고 | 동규 | 없음(링크) |
| AFTER | 3 | `LEASE_REPORT` | 주택 임대차 신고(확정일자 자동) | 동규 | 없음(링크) |
| AFTER | 4 | `REGISTRY_AFTER_MOVE_IN` | 전입 다음 날 등기부 확인 | 동규 | `POST /registry-checks` |
| AFTER | 5 | `DEPOSIT_GUARANTEE` | 반환보증 가입 | 동규 | 없음(링크) |
| AFTER | 6 | `RESIDENCE_CHANGE_REPORT` | 체류지 변경신고 (외국인만) | 동규 | 없음(링크) |

- AFTER는 6개(동규형 시안 5개 + 잔금 전 등기부 확인). `REGISTRY_BEFORE_BALANCE`는 돈을 보내기 전에 봐야 해서 1번이다. 내국인이면 `RESIDENCE_CHANGE_REPORT`는 `isApplicable: false`(목록 표시 방식은 동규형이 정함), 외국인이면 `MOVE_IN_REPORT`가 `isApplicable: false`.

### 5-1. 할 일 날짜 규칙 (서버 `timeline/` 계산)

| taskCode | `dueDate` (하라고 띄울 날) | `deadline` (법정 기한, 화면 보조 문구) | 필요한 값 |
| --- | --- | --- | --- |
| BEFORE 5개 | `contractDate` | 없음 | `contractDate` |
| DURING 5개 | `contractDate` | 없음 | `contractDate` |
| `REGISTRY_BEFORE_BALANCE` | `balanceDate` | 없음 | `balanceDate` |
| `MOVE_IN_REPORT` | `entry` | `entry` + 14일 | `entry` |
| `LEASE_REPORT` | `balanceDate`와 deadline 중 빠른 날 | `contractDate` + 30일 | `contractDate` 또는 `balanceDate` |
| `REGISTRY_AFTER_MOVE_IN` | `base` + 1일 | 없음 | `base` |
| `DEPOSIT_GUARANTEE` | `base` + 1일 | 계약기간 절반 지나기 전 (`balanceDate`~`leaseEndDate` 중간) | `base`, `balanceDate`, `leaseEndDate` |
| `RESIDENCE_CHANGE_REPORT` | `entry` | `entry` + 15일 | `entry` |

- `entry`(입주일) = `moveInDate ?? balanceDate`, `base`(전입 기준일) = 신고 할 일이 `DONE`이면 `moveInReportDate ?? entry`, 아니면 `entry`. 잔금 뒤에 입주해도 입주 전에 신고·재확인을 안내하지 않는다.
- 필요한 날짜가 없으면 `dueDate: null` → 화면 "날짜 미정". 다른 날짜로 대신 채우지 않는다.
- `MOVE_IN_REPORT`·`RESIDENCE_CHANGE_REPORT`에는 `effectiveAt`(신고한 다음 날 0시, 예 `"2026-11-07T00:00:00+09:00"`)을 보낸다. **그 할 일이 `DONE`이고 실제 신고한 날(`moveInReportDate`)이 있을 때만** 값이 있고, 그 밖에는 null이다. 화면은 신고 전에도 "효력은 신고한 다음 날 0시부터" 고정 문구를 **반드시 표시**한다(이 서비스의 핵심).
- 외국인의 체류지 변경신고한 날도 `moveInReportDate`에 저장한다(체류지 변경신고가 전입신고를 갈음, 출입국관리법 제88조의2).
- 적용 대상: 내국인은 `RESIDENCE_CHANGE_REPORT`, 외국인은 `MOVE_IN_REPORT`가 비대상. `LEASE_REPORT`는 보증금 6천만 원 초과 또는 월세 30만 원 초과이면서 대상 지역(광역시·경기도 밖 도의 군 제외)일 때만 대상. 비대상은 `status: SKIPPED`, `isApplicable: false`.
- 법정 기한 일수(14·15·30일)는 조문 원문 확인 완료. 근거·세부 규칙·필수 테스트는 [법정기한_타임라인_API.md](법정기한_타임라인_API.md).
- **D-Day 단위 테스트 필수**(익일 0시 케이스 포함, CLAUDE.md 규칙).

---

## 6. DB 테이블 · 마이그레이션 번호 [확정]

| 번호 | 테이블 | 담당 | 비고 |
| --- | --- | --- | --- |
| V2 | `users` | 석태 | |
| V3 | `contract` | 석태 | 사용자당 1건(시연 범위) |
| V4 | `timeline_event` | 석태 | `task_status`는 V8로 분리 |
| V5 | `registry_check`, `registry_entry` | 동규 | 원본·실명 없음 |
| V6 | (비움) | | 오피스텔 기준시가를 처음 V6으로 정했지만 V8 · V9가 먼저 적용되어 V13으로 옮김 |
| V7 | (비움) | | V8을 먼저 적용한 DB가 있어 쓰지 않음 |
| V8 | `task_status` | 석태 | 구현 PR #67. 기존 V4는 수정하지 않는다 |
| V9 | `task_status` 제약 갱신 | 석태 | 계약 전 `RENT_CONVERSION` 추가(#95) |
| V10 | `push_subscription`, `notification_delivery` | 석태 | 발송 중복 방지([알림_API.md](알림_API.md)) |
| V11 | `users.google_sub` | 석태 | [구글로그인_API.md](구글로그인_API.md) |
| V12 | `task_status` 제약 갱신 | 석태 | 계약 후 `REGISTRY_BEFORE_BALANCE` 추가(#170) |
| V13 | `officetel_building`, `officetel_unit` (오피스텔 기준시가 적재) | 동규 | 데이터는 Flyway가 아니라 적재 명령으로 넣는다([오피스텔_기준시가_적재.md](오피스텔_기준시가_적재.md)). 매년 1월 1일 고시분으로 갱신 |
| V14~ | 단톡방에 선언 후 | | 머지 순서와 번호가 어긋나면 늦게 머지하는 쪽이 번호 올리기 |

```
users            id, kakao_id(unique), google_sub(unique), nickname, is_foreigner, language, notification_enabled,
                 onboarded_at, created_at, updated_at
contract         id, user_id(unique, FK), house_type, lease_type, deposit, monthly_rent,
                 address(jsonb: roadAddress, jibunAddress, dong, ho, admCd, pnu),
                 contract_date, down_payment_date, down_payment_time, interim_payment_date,
                 balance_date, move_in_date, move_in_report_date, broker_fee_date, lease_end_date,
                 registry_check_date, revision(>= 1, 수동 일정 충돌 검사), updated_at   (V3, #77)
timeline_event   id, user_id, client_key, kind, event_type, title, date, time, source(USER|EXTRACTED), sort_order
                 UNIQUE(user_id, client_key)
task_status      user_id, task_code, status, updated_at        PK(user_id, task_code)
registry_check   id, user_id, purpose, issued_at, pending_application, has_trust,
                 owner_name_hashes(text[]), owner_name_match, owner_transfer_receipt_nos(text[], 본문 없으면 null),
                 mortgage_count, max_claim_total, address_matched,
                 mortgage_source_mismatch, restriction_source_mismatch,
                 property_key_hash(부동산 고유번호 HMAC, 못 읽으면 null), created_at
                 INDEX(user_id, purpose, id desc), INDEX(user_id, purpose, property_key_hash, id desc)
registry_entry   id, registry_check_id, kind(MORTGAGE|SEIZURE|PROVISIONAL_SEIZURE|AUCTION|LEASEHOLD_REGISTRATION),
                 section(GAP|EUL), rank_no, receipt_date, receipt_no, max_claim_amount(근저당만), sort_order
push_subscription id, user_id, endpoint(unique), p256dh, auth, created_at, updated_at
notification_delivery id, subscription_id(FK), user_id, slot_at, task_code, status(PENDING|SENT|FAILED),
                 attempts, next_attempt_at, lease_until, last_http_status, created_at, sent_at
                 UNIQUE(subscription_id, slot_at, task_code)   (V10, 알림_API.md)
officetel_building id, notice_date, source_no, source_adm_cd, land_type, lot_main, lot_sub,
                 source_pnu(nullable), building_name, name_norm
                 UNIQUE(notice_date, source_no), INDEX(source_pnu, notice_date), INDEX(source_adm_cd, name_norm)
officetel_unit   id, building_id(FK, on delete cascade), dong_raw, dong_norm, floor_type, floor_raw,
                 ho_raw, ho_norm, price_per_m2, exclusive_area, shared_area(nullable)
                 INDEX(building_id, ho_norm, dong_norm)
```

- `officetel_unit`에는 유니크 제약을 걸지 않는다. 층까지 같아도 값이 다른 행이 파일에 있다. 모든 값이 같은 중복 행만 적재할 때 지운다.
- `source_*`는 파일 값 그대로다. 현재 코드로 바꿔 저장하지 않고 조회할 때 변환표로 찾는다(8-9).

- 사용자를 지우면(`DELETE /me`) 위 행을 전부 지운다(FK `on delete cascade`).
- 금액 컬럼은 `bigint`, 날짜는 `date`, 시각은 `timestamptz`.

---

## 7. API 한눈에 보기

| 메서드 | 경로 | 로그인 | 담당 | 화면 |
| --- | --- | --- | --- | --- |
| GET | `/auth/kakao/login?redirect=` | — | 석태 | 로그인 바텀시트 |
| GET | `/auth/kakao/callback` | — | 석태 | (카카오가 호출) |
| GET | `/auth/google/login?redirect=` | — | 석태 | 로그인 바텀시트 |
| GET | `/auth/google/callback` | — | 석태 | (구글이 호출) |
| POST | `/auth/logout` | 필요 | 석태 | 내 정보 |
| POST | `/auth/dev-login` | — | 석태 | local 프로필 전용 |
| GET | `/me` | 필요 | 석태 | 앱 시작, 내 정보 |
| PATCH | `/me` | 필요 | 동규 | 내 정보, 온보딩 반영 |
| DELETE | `/me` | 필요 | 동규 | 회원 탈퇴 |
| GET | `/addresses?keyword=` | — | 석태 | 모든 주소 검색 |
| GET | `/contracts/current` | 필요 | 석태 | 일정관리 |
| PATCH | `/contracts/current` | 필요 | 석태 | 일정관리 수동 · 공시가 화면 주소 저장 |
| GET | `/timeline?phase=` | 선택 | 석태 | 타임라인 세 토글 |
| PUT | `/tasks/{taskCode}/status` | 필요 | 석태 | 상세 "다 했어요" / "나중에 할게요" |
| POST | `/tasks/sync` | 필요 | 석태 | 로그인 직후 |
| POST | `/events` · PATCH/DELETE `/events/{id}` | 필요 | 석태 | 다른 일정 추가 |
| POST | `/schedule-extractions` | 필요 | 석태 | 카톡 붙여넣기 |
| POST | `/schedule-extractions/{jobId}/confirm` | 필요 | 석태 | 찾은 일정 확인 |
| GET | `/jobs/{jobId}` | 선택 | 석태 | 모든 로딩 화면 |
| POST | `/business-status` | — | 석태 | 계약 중 3 |
| GET | `/building-ledgers` | — | 석태 | 계약 중 4 |
| GET | `/standard-clauses` | — | 석태 | 계약 중 5 |
| POST | `/clause-checks` | 필요 | 석태 | 계약 중 5 |
| POST | `/registry-checks` | 목적별 | 동규 | 등기부 3회 |
| GET | `/registry-checks/{id}` | 필요 | 동규 | 등기부 결과 |
| GET | `/registry-checks?purpose=` | 필요 | 동규 | 타임라인 완료 표시 |
| POST | `/registry-checks/owner-match` | 필요 | 동규 | 계약 중 1·2·4 |
| GET | `/defaulters?name=` | — | 동규 | 계약 전 4 |
| GET | `/housing-prices` | — | 동규 | 계약 전 2 |
| POST | `/easy-texts` | 필요 | 동규 | 쉬운 말 |
| GET | `/easy-texts/usage` | 필요 | 동규 | 쉬운 말 오늘 남은 횟수 |
| GET | `/push/public-key` | — | 석태 | 알림 구독 준비(VAPID 공개키) |
| POST | `/push/subscriptions` · DELETE | 필요 | 석태 | 알림 켜기 |
| PUT | `/demo/clock` | 시연 토큰 | 석태 | demo 프로필 + `X-Demo-Token` 전용 |
| POST | `/demo/notify-now` | 필요 + 시연 토큰 | 석태 | demo 프로필 전용, 호출자 본인에게만 발송 |

모든 경로 앞에 `/api/v1`.

---

## 8. API 상세

### 8-1. 로그인 · 내 정보

#### `GET /auth/kakao/login?redirect=/timeline` [확정]
카카오 로그인 화면으로 `302`. `redirect`는 로그인 후 돌아올 앱 경로(같은 도메인 경로만 허용, 아니면 `/timeline`).

#### `GET /auth/kakao/callback?code=…&state=…`
카카오가 부른다. 가입 또는 로그인 처리 → `SESSION` 쿠키 → `redirect` 경로로 `302`.
실패하면 `/timeline?loginError=KAKAO_FAILED`로 `302`(프론트가 토스트).

#### `GET /auth/google/login` · `GET /auth/google/callback`
카카오와 같은 흐름이다. 실패하면 `loginError=GOOGLE_FAILED`. 세부는 [구글로그인_API.md](구글로그인_API.md).

#### `POST /auth/logout` → `204`

#### `POST /auth/dev-login` (local 프로필만)
```json
{ "nickname": "테스트" }
```
→ `204` + 쿠키. 카카오 앱 설정 전에도 로그인 필요한 화면을 개발하려고.

#### `GET /me` → `200`
```json
{
  "id": 12,
  "nickname": "석태",
  "isForeigner": false,
  "language": "ko",
  "notificationEnabled": true,
  "onboardedAt": "2026-11-02T10:00:00+09:00",
  "createdAt": "2026-11-02T10:00:00+09:00"
}
```
비로그인 → `401 AUTH_REQUIRED`(프론트는 이걸로 로그인 여부 판단. 화면에 에러 띄우지 않음).

#### `PATCH /me` → `200` (`GET /me`와 같은 본문)
보낸 키만 바꾼다. `null`은 허용 안 함.
```json
{ "nickname": "석태", "isForeigner": true, "language": "en", "notificationEnabled": false }
```
| 필드 | 규칙 |
| --- | --- |
| `nickname` | 앞뒤 공백을 뺀 뒤 1~20글자(이모지도 한 글자). 비면 `REQUIRED`, 넘치면 `TOO_LONG`, 줄바꿈 같은 제어 문자는 `INVALID_FORMAT` |
| `isForeigner` · `notificationEnabled` | `true` · `false`만. 다른 타입은 `INVALID_FORMAT` |
| `language` | `ko` `en` `zh` `vi` `ja`. 그 밖은 `INVALID_FORMAT` |

- 키를 보냈는데 값이 `null`이면 그 칸 `REQUIRED`. 틀린 칸은 한 번에 모아 `400 VALIDATION_FAILED`로 주고 아무것도 바꾸지 않는다. 모르는 키는 무시한다.
- `onboardedAt`이 `null`일 때 `isForeigner`나 `language`가 들어오면 그 시각을 기록한다(한 번만). 닉네임 · 알림만 바꾼 것은 온보딩으로 보지 않는다.
- 세션은 있는데 회원이 없으면(다른 탭에서 탈퇴) `GET /me`처럼 `401 AUTH_REQUIRED`.

- **온보딩 연결**: 로그인 전 온보딩 선택은 브라우저 `localStorage["ansimzip.profile"] = {"isForeigner":true,"language":"en"}`. 로그인 직후 `GET /me`의 `onboardedAt`이 `null`이면 이 값으로 `PATCH /me` 한 번(서버가 `onboardedAt` 기록).

#### `DELETE /me` → `204`
계약·일정·완료 상태·등기부 결과·알림 구독·세션 전부 삭제. 프론트는 `localStorage`의 `ansimzip.*`도 지우고 온보딩으로.
- 순서는 [구글로그인 부록](구글로그인_API.md) 3장: 회원 행 삭제(커밋) → 그 회원의 모든 세션 → 지금 세션 무효화 · `SESSION` 쿠키 만료. 모든 세션 정리는 indexed 세션 저장소(#158)가 들어오면 동작하고, 그 전에는 지금 세션만 지운다(다른 기기 세션은 회원이 없어 `401`).
- 이미 탈퇴한 세션이면 `401 AUTH_REQUIRED`. 프론트는 이때도 브라우저 정리 후 온보딩으로 간다.

---

### 8-2. 주소 검색 [확정] — 석태 (`common/address`)

#### `GET /addresses?keyword=이문로 107&page=1&size=10`
| 파라미터 | 규칙 |
| --- | --- |
| `keyword` | 2자 이상. 특수문자 제거는 서버가 |
| `page` / `size` | 기본 1 / 10, `size` 최대 20 |

```json
{
  "totalCount": 1,
  "items": [
    {
      "roadAddress": "서울특별시 동대문구 이문로 107",
      "jibunAddress": "서울특별시 동대문구 이문동 270",
      "zipCode": "02450",
      "buildingName": "한국외국어대학교",
      "admCd": "1123011000",
      "sigunguCd": "11230",
      "bjdongCd": "11000",
      "isMountain": false,
      "mainNo": "270",
      "subNo": "0",
      "pnu": "1123011000102700000",
      "lawdCd": "11230",
      "isMultiUnitHousing": false
    }
  ]
}
```
- `isMultiUnitHousing`은 도로명주소 `bdKdcd=1`(공동주택: 아파트·연립·다세대) 여부다. 아파트만 구분할 때는 계약의 `houseType`을 쓴다.
- 동·호는 이 결과에 없다. 화면의 동·호 칸에서 따로 받는다.
- 결과 0건이면 `items: []`(에러 아님). 외부 장애는 `502 EXTERNAL_API_FAILED`.

---

### 8-3. 내 계약 [확정] — 석태

#### `GET /contracts/current` → `200`
아직 없으면 모든 값이 `null`인 본문(404 아님).
```json
{
  "houseType": "VILLA",
  "leaseType": "JEONSE",
  "deposit": 150000000,
  "monthlyRent": null,
  "address": {
    "roadAddress": "서울특별시 동대문구 이문로 107",
    "jibunAddress": "서울특별시 동대문구 이문동 270",
    "dong": "101",
    "ho": "1204",
    "admCd": "1123011000",
    "pnu": "1123011000102700000"
  },
  "contractDate": "2026-11-03",
  "downPaymentDate": "2026-11-03",
  "interimPaymentDate": null,
  "balanceDate": "2026-11-28",
  "moveInDate": null,
  "moveInReportDate": null,
  "brokerFeeDate": "2026-11-28",
  "leaseEndDate": "2028-11-27",
  "currentPhase": "DURING",
  "updatedAt": "2026-11-02T21:10:00+09:00"
}
```

#### `PATCH /contracts/current` → `200` (위와 같은 본문)
보낸 키만 바꾸고, `null`을 보내면 지운다. `address`는 통째로 바꾼다.
- 받는 키는 `houseType` `leaseType` `deposit` `monthlyRent` `moveInDate` `leaseEndDate` `address` 7개뿐이다. 계약일·계약금·잔금일·중개보수 날짜는 수동 일정 PUT, 신고한 날(`moveInReportDate`)은 할 일 완료 `doneDate`가 맡고, 이 키들이 PATCH로 오면 `400 VALIDATION_FAILED`. 키 소유·잠금·revision·주소 하위 키 규칙은 [내 계약 조회·수정 첫 구현](내계약_API.md)을 따른다.
- 검증: `leaseEndDate`는 `contractDate`·`balanceDate` 중 있는 날짜보다 뒤, 금액 0 이상 1,000억 이하 → 어기면 `400 VALIDATION_FAILED`(`reason: OUT_OF_RANGE`). `leaseType`이 `JEONSE`면 `monthlyRent`는 null로 저장.
- PATCH는 수동 일정 revision을 올리지 않는다(일정 화면 스냅샷에 없는 키만 바꾸므로).
- **값이 바뀌면 타임라인·알림이 다시 계산된다**(서버가 처리, 프론트는 `GET /timeline` 다시 부르기).
- `currentPhase` 자동 판단: 계약일 전 `BEFORE`, 계약일 ~ 잔금일 전 `DURING`, 잔금일부터 `AFTER`, 날짜 없으면 `BEFORE`.
- **계약 전 1번(등기부) · 2번(공시가) 화면의 주소**: 할 일 순서는 등기부가 1번이지만 사용자는 어느 쪽을 먼저 해도 된다. 그래서 **주소를 먼저 받은 화면이 저장하고, 다른 화면은 저장된 값으로 미리 채운다.** 두 화면 모두 로그인 상태면 저장된 `address`로 주소 · 동 · 호 칸을 채우고, 사용자가 입력 · 수정한 `address`(주소 검색 결과 + 동 · 호를 합친 것)를 이 API로 저장한다. 공시가 화면은 `houseType` · `deposit`도 함께 저장한다. 집주인 이름은 저장하지 않는다(8-7). 비로그인은 저장하지 않는다.
- **저장이 실패해도 확인은 진행한다**: PATCH가 400 · 네트워크 오류로 실패해도 등기부 분석 · 공시가 조회는 화면에 입력한 값으로 그대로 진행한다(두 API 모두 주소를 요청에 따로 받는다). 저장 실패는 결과 화면에 막지 않는 한 줄 안내로만 알린다.
- **저장된 주소와 다르게 고치면**: 새 주소를 저장하고, "주소를 바꾸면 앞서 한 확인은 새 주소로 다시 해 주세요" 한 줄을 보여 준다. 앞선 결과 · 완료 상태를 자동으로 지우지는 않는다.

---

### 8-4. 타임라인 [확정] — 석태 (세 토글 공통, 동규형 화면도 이 API를 씀)

#### `GET /timeline?phase=AFTER&foreigner=true`

계약 중 조회의 응답 보완·첫 구현 범위는 [계약 중 타임라인 API](계약중타임라인_API.md)를 따른다. `contract`·`balance` 날짜 요약을 추가하며, 첫 연결은 `phase=DURING`을 명시해 호출한다. 계약 전·후 조회와 phase 생략 시 자동 선택은 후속 구현이며, 첫 구현에서 미지원 phase·생략은 `400 VALIDATION_FAILED`로 응답한다. 아래 세 단계 공통 규칙은 전체 연결의 목표 명세다. 계약 전·후 조회, phase 생략, 법정 기한·`effectiveAt`·적용 대상·집계 규칙은 [계약 전·후 타임라인과 법정 기한 계산](법정기한_타임라인_API.md)을 따른다.

| 파라미터 | 규칙 |
| --- | --- |
| `phase` | 없으면 `currentPhase` |
| `foreigner` | **비로그인일 때만** 씀(온보딩 값). 생략하면 `false`(내국인). 로그인 상태면 무시하고 `users.is_foreigner` |

```json
{
  "today": "2026-11-27",
  "currentPhase": "DURING",
  "phase": "AFTER",
  "doneCount": 1,
  "totalCount": 5,
  "nextTask": { "taskCode": "REGISTRY_BEFORE_BALANCE", "phase": "AFTER", "dDay": 1 },
  "tasks": [
    {
      "taskCode": "REGISTRY_BEFORE_BALANCE",
      "order": 1,
      "status": "TODO",
      "isApplicable": true,
      "dueDate": "2026-11-28",
      "dDay": 1,
      "deadline": null,
      "effectiveAt": null,
      "registryCheckId": null
    },
    {
      "taskCode": "MOVE_IN_REPORT",
      "order": 2,
      "status": "TODO",
      "isApplicable": true,
      "dueDate": "2026-11-28",
      "dDay": 1,
      "deadline": "2026-12-12",
      "effectiveAt": null,
      "registryCheckId": null
    },
    {
      "taskCode": "REGISTRY_AFTER_MOVE_IN",
      "order": 4,
      "status": "TODO",
      "isApplicable": true,
      "dueDate": "2026-11-29",
      "dDay": 2,
      "deadline": null,
      "effectiveAt": null,
      "registryCheckId": null
    }
  ],
  "events": [
    {
      "id": "CONTRACT:BALANCE",
      "eventType": "BALANCE",
      "source": "CONTRACT",
      "title": null,
      "date": "2026-11-28",
      "time": null,
      "dDay": 1,
      "flag": null
    },
    {
      "id": "EVENT:31",
      "eventType": "OTHER",
      "source": "EXTRACTED",
      "title": "이사 업체 견적",
      "date": "2026-11-20",
      "time": "14:00",
      "dDay": -7,
      "flag": { "code": "PAST_DATE" }
    }
  ]
}
```
| 필드 | 뜻 |
| --- | --- |
| `dDay` | `dueDate − today` (일). `3` → "D-3", `0` → "D-Day", `-2` → "D+2". 날짜 없으면 `null` |
| `status` | 비로그인이면 서버는 적용 대상은 `TODO`, 비대상은 `SKIPPED` → 프론트가 적용 대상만 `localStorage["ansimzip.tasks"]` 값으로 덮어 그린다 |
| `isApplicable` | `false`면 화면 목록에서 숨긴다. 진행 표기 "2/5"는 적용 대상 안의 순번 / `totalCount` |
| `effectiveAt` | 신고한 다음 날 0시. 실제 신고한 날이 있을 때만 값, 신고 전에는 `null`(예정일로 계산하지 않음) |
| `events` | 해당 phase 기간의 내 일정(타임라인 왼쪽 핑크). `title: null`이면 프론트가 `eventType`으로 이름 표시 |
| `events[].id` | `CONTRACT:<eventType>`(계약 날짜에서 나온 것, 수정은 그 키를 소유한 경로: 네 일정 날짜는 수동 일정 PUT, 입주일·계약 종료일은 `PATCH /contracts/current`, 신고한 날은 할 일 완료. [내계약 부록](내계약_API.md) 키 소유 표) 또는 `EVENT:<id>`(직접 추가, 수정은 `/events/{id}`) |
| `registryCheckId` | 등기부 할 일이면 그 목적의 최근 결과 ID(완료 표시·결과 다시 보기용) |
| `flag` | 노란 "확인 필요". 붉은색 쓰지 않음 |

- 비로그인 · 계약 없음: `tasks`는 템플릿 그대로(날짜 값 `null`, 적용 대상 규칙은 같음), `events: []`.
- phase 경계: BEFORE는 `contractDate` 전(없으면 `balanceDate` 전), DURING은 `contractDate`~`balanceDate` 전, AFTER는 `balanceDate`부터. 날짜가 빠진 경우는 부록 "events 기간" 표.

#### `PUT /tasks/{taskCode}/status` → `200`
```json
{ "status": "DONE" }
```
→ `{ "taskCode": "MOVE_IN_REPORT", "status": "DONE", "updatedAt": "…" }`

- 로그인 필수. 세션 사용자와 `taskCode`의 조합으로 저장하며 사용자 ID를 본문에서 받지 않는다.
- `taskCode`는 5장의 코드만, `status`는 `TODO`·`DONE`·`SKIPPED`만 허용한다. 누락·잘못된 값은 `400 VALIDATION_FAILED`다. 임의의 조회 성공이나 화면 이동으로 상태를 바꾸지 않는다.
- 같은 상태·같은 전입신고일로 재요청하면 저장된 `updatedAt`을 그대로 반환한다. 처음 `TODO`를 명시한 요청도 저장한다. 서로 다른 요청은 사용자별로 직렬화하고 마지막으로 처리한 요청을 반영한다. 요청 시각은 서버 `Clock`의 KST 시각이며 클라이언트 시각은 받지 않는다(`POST /tasks/sync`의 병합 규칙과 별개).
- `MOVE_IN_REPORT`(외국인은 `RESIDENCE_CHANGE_REPORT`)를 `DONE`으로 하면서 실제 한 날을 같이 보낼 수 있다: `{ "status": "DONE", "doneDate": "2026-11-28" }` → 서버가 `contract.moveInReportDate`에 저장하고 `effectiveAt`·`REGISTRY_AFTER_MOVE_IN`·`DEPOSIT_GUARANTEE` 날짜를 다시 계산. 외국인의 체류지 변경신고가 전입신고를 갈음하므로(출입국관리법 제88조의2) 같은 칸을 쓴다. 그 사용자에게 비대상인 쪽에 `doneDate`가 오면 `400 VALIDATION_FAILED`.
- `doneDate`는 위 조합에서만 허용하는 선택 필드다. 생략·`null`은 기존 날짜 유지, 값이 있으면 연도 0001~9999의 유효한 `YYYY-MM-DD`여야 한다. 다른 할 일이나 `TODO`·`SKIPPED`와 함께 값이 오면 `400 VALIDATION_FAILED`다. 오늘(서울)보다 미래 날짜는 `400`(`OUT_OF_RANGE`)이다. 상태를 되돌려도 기존 신고일은 지우지 않지만, `DONE`이 아니면 `effectiveAt`과 `base` 계산에 쓰지 않는다.
- 상태·신고일은 한 트랜잭션으로 저장한다. 신고일이 실제로 바뀌면 계약 `revision`도 올려 기존 수동 일정 화면의 오래된 저장을 `409 SCHEDULE_CHANGED`로 막는다([수동 일정 API 명세 PR #45](https://github.com/seoktae-lee/ansimzip/pull/45)). 계약이 없으면 신고일을 담는 계약을 만들되 다른 날짜는 채우지 않는다. 상태만 바꾸면 계약을 만들거나 `revision`을 올리지 않는다.
- 조회 API는 저장된 날짜를 기준으로 다시 계산하고, 이 요청에서 알림 발송·기관 조회·AI 호출은 하지 않는다. `task_status`는 사용자당 코드별 한 행이며 탈퇴 시 함께 삭제한다. 구현 PR #67은 V8로 추가하며 기존 V4는 수정하지 않는다. 머지 전 최신 main과 부모 브랜치의 번호 충돌을 다시 확인한다.
- 등기부 할 일은 결과 저장(`POST /registry-checks`)만으로 서버가 `DONE`을 만들지 않는다. 완료는 화면이 결과를 보여 준 뒤 `PUT /tasks/{taskCode}/status`로 저장한다. 올리기만 하고 결과를 안 본 사람이 완료로 보이지 않게 한다. 저장하는 때는 화면마다 다르다.

| 할 일 | 언제 `DONE`을 저장하나 |
|---|---|
| `REGISTRY_BEFORE_CONTRACT` | 결과 화면의 다음 버튼("집주인 이름 명단 조회로")을 누를 때. 저장에 실패하면 다음 화면으로 가지 않고 실패 문구를 보인다 |
| `REGISTRY_BEFORE_BALANCE` · `REGISTRY_AFTER_MOVE_IN` | ① 방금 올린 결과이고 오늘 뗀 등기부(`isStale: false`)이고 새 대출이 없으면(`mortgage.result: NO_ISSUE`) 결과를 보여 주면서 **자동으로** 저장한다(시안에 "다 했어요"가 없음, 2026-11-11 결정). ② 새 대출이 있으면(`NEEDS_CHECK` · `VIOLATION`) 자동으로 끝내지 않는다. 중개사 · 집주인에게 물어본 뒤 "중개사·집주인에게 확인했어요"를 눌러야 저장한다. ③ 예전 등기부(`isStale: true`)면 완료 버튼 없이 오늘 뗀 등기부를 다시 올리라고 먼저 권한다. ④ 자동 저장이 실패하면(서버 오류 · 통신 끊김) "완료 다시 저장하기" 보조 버튼을 보인다. 저장된 결과를 다시 열 때(`GET /registry-checks/{id}`)는 자동 저장하지 않는다 |

#### `POST /tasks/sync` → `200` (`GET /timeline`과 같은 본문, `phase` = 현재 단계)
로그인 직후 한 번. 브라우저에 쌓인 완료 상태를 서버로 합친다(같은 항목은 `updatedAt`이 늦은 쪽).
```json
{ "statuses": [ { "taskCode": "DEPOSIT_RATIO", "status": "DONE", "updatedAt": "2026-11-01T20:00:00+09:00" } ] }
```
성공하면 프론트는 `localStorage["ansimzip.tasks"]`를 지운다.

#### `POST /events` → `201` · `PATCH /events/{id}` → `200` · `DELETE /events/{id}` → `204`
```json
{ "title": "이사 업체 견적", "date": "2026-11-20", "time": "14:00" }
```
`title` 1~30자, `time` 선택. 응답은 `events[]` 한 개와 같은 모양.

#### 계약 전 3번 `RENT_CONVERSION` — 화면만 (동규)
API 없음. 브라우저에서만 계산하고 입력값은 서버 · 브라우저 어디에도 저장하지 않는다. 끝내면 다른 계약 전 할 일처럼 `PUT /tasks/RENT_CONVERSION/status`(비로그인은 브라우저 완료 상태).

| 항목 | 규칙 |
| --- | --- |
| 입력 | 전세가격 · 바꾼 뒤 남는 보증금(만 원). 보증금을 비우면 0, 전세 이상이면 계산하지 않음 |
| 전환율 | `min(연 10%, 한국은행 기준금리 + 연 2%p)` — 주택임대차보호법 제7조의2 · 시행령 제9조. 기준금리는 프론트 상수(`rentConversionModel.ts` `BASE_RATE`), 금통위 결정 때 고친다 |
| 월세 | `전환율 × (전세 − 보증금) ÷ 12`, 백 원 단위 반올림 |
| 표현 | 결과를 "적정 월세"라고 부르지 않는다. 결과 바로 아래에 **새 계약 = 법적 효력 없음(참고 기준)**, **계약 중 · 갱신 때 전환 = 법적 상한**을 나란히 적는다 |
| 시세 | 가져오지 않는다. 네이버페이 부동산 · 직방 · 다방 링크로 사용자가 직접 비교 |

---

### 8-5. 카톡 일정 추출 [확정] — 석태

실제 GPT 첫 연결 범위·마스킹·실패·저장 경계는 [GPT 일정 추출 API](GPT일정추출_API.md)를 따른다. 첫 화면 연결은 계약금/잔금/중개보수 세 날짜와 계약금 시각을 추출해 사용자의 확인 후 기존 PUT /schedule/manual로 저장한다. 아래 일반 이벤트·confirm API는 후속 목표 명세다.

#### `POST /schedule-extractions` → `202 { "jobId", "status" }`
```json
{ "text": "(카톡 대화 붙여넣기)" }
```
- `text` 1~3,000자(넘으면 `400 TEXT_TOO_LONG`). **원문은 저장하지 않는다**. 마스킹 후 LLM에 보내고, 서버 현재 시각(`Clock`)을 같이 넣어 "다음 주 금요일" 같은 말을 날짜로 바꾼다.

#### `GET /jobs/{jobId}` → `DONE`일 때 `result`
```json
{
  "isEmpty": false,
  "candidates": [
    {
      "tempId": "c1",
      "eventType": "BALANCE",
      "title": null,
      "date": "2026-11-28",
      "time": "10:00",
      "flag": null
    },
    {
      "tempId": "c2",
      "eventType": "MOVE_IN_REPORT",
      "title": null,
      "date": "2026-12-15",
      "time": null,
      "flag": { "code": "LEGAL_DEADLINE_EXCEEDED" }
    }
  ]
}
```
- 일정을 하나도 못 찾으면 `isEmpty: true`, `candidates: []` → 화면 S1(일정 못 찾음).
- LLM 출력은 구조화 출력(JSON 스키마)으로 강제. 스키마 밖 값은 버린다.

#### `POST /schedule-extractions/{jobId}/confirm` → `200` (`GET /timeline` 본문)
사용자가 확인(수정 포함)한 것만 보낸다. **[확인] 전에는 아무것도 저장하지 않는다.**
```json
{ "items": [ { "tempId": "c1", "eventType": "BALANCE", "title": null, "date": "2026-11-28", "time": "10:00" } ] }
```
- `eventType`이 `OTHER`가 아니면 계약 날짜(`contract`)에 쓰고, `OTHER`는 `timeline_event`에 `source: EXTRACTED`로 저장. 계약 날짜는 그 키를 소유한 경로와 같은 검증·잠금·revision 규칙을 따르고, `MOVE_IN_REPORT`·`INTERIM_PAYMENT`는 저장하지 않는다([내계약 부록](내계약_API.md) "추출 확인 저장의 키").

---

### 8-6. 계약 중 외부 조회 — 석태

#### `POST /business-status` [미등록 실호출 확인 · 영업 상태 실표본 확인 대기] → `200`
```json
{ "businessNumber": "1234567890" }
```
```json
{
  "businessNumber": "1234567890",
  "status": "ACTIVE",
  "closedDate": null,
  "checkedAt": "2026-11-03T10:05:00+09:00"
}
```
- 로그인 없이 조회 가능. 외부 요청은 `POST https://api.odcloud.kr/api/nts-businessman/v1/status` + `{"b_no":["숫자10자리"]}`. 일반 인증키(Decoding)를 서버에서 주입하고 JSON만 요청한다. 번호·키·원문 응답은 DB/Redis/로그에 저장하지 않고 매 조회마다 호출한다.
- `status`: 국세청 `b_stt_cd` 01→ACTIVE, 02→SUSPENDED, 03→CLOSED. `status_code=OK`, `request_cnt=1`, 반환1건의 `b_no`가 요청과 같아야 한다.
- NOT_REGISTERED는 코드가 비어 있고 `match_cnt`가 0이거나 생략됐으며 `tax_type`이 공식 ‘국세청에 등록되지 않은 사업자등록번호입니다’ 안내일 때만 반환한다(말미 마침표 유무 허용). 빈 data/알 수 없는 코드/다른 번호/실패 본문을 미등록이나 영업 중으로 바꾸지 않는다.
- `closedDate`는 CLOSED일 때만 `end_dt`(YYYYMMDD)를 실제 달력 날짜로 검증해 YYYY-MM-DD로 변환한다. 빈 값은 null, 잘못된 날짜는 외부 응답 오류다. 그 밖의 상태는 null이다. `checkedAt`은 조회를 마친 서버 Clock 시각을 Asia/Seoul(+09:00)로 표시한다. 기관 데이터 갱신 시각과 같은 뜻이 아니다.
- 키 미설정/기관 오류/비정상 본문은502 EXTERNAL_API_FAILED, 외부 연결/읽기5초 초과는504 EXTERNAL_API_TIMEOUT. 키가 없다고 개발 예시로 성공시키지 않는다. HTTP리다이렉트는 따라가지 않는다. 실패 시 번호를 보존하고 재시도/홈택스 직접 조회를 제공한다.
- 공식 근거: [공공데이터포털15081808](https://www.data.go.kr/data/15081808/openapi.do), 포털에 연결된 [제공기관 OpenAPI 스키마](https://infuser.odcloud.kr/api/stages/28493/api-docs). 2026-11-01 합성번호 `0000000000` 실호출에서 HTTP200/status_code=OK 및 명시적인 미등록 안내를 확인했다. 이 응답에는 `match_cnt`가 생략됐다. 01/02/03은 공식 스키마 및 대체 응답 테스트로 검증했으며 실제 영업 상태 표본은 아직 확인하지 않았다. 영업 상태 응답의 `match_cnt`는 1이어야 한다.
- 숫자 10자리가 아니면 `400 VALIDATION_FAILED`. 이건 **사업자 상태**지 중개사 등록 여부가 아니라서, 화면에 브이월드 조회 링크를 같이 둔다.

#### `GET /building-ledgers?pnu=…&dong=101&ho=1204` → `200`

공식 스키마·실응답에 따른 호실 매핑·실패 처리는 [건축물대장 조회 API](건축물대장_API.md)를 따른다. 건축HUB는 주소 검색 결과의 현재 법정동코드를 그대로 사용한다. 2026-11-01 인천·화성 두 필지의 신구 코드 비교에서는 새 코드로 자료가 조회되고 옛 코드는0건이었다(부록의 표본·검증 범위 참조). 다른 외부 자료의 옛 코드 변환 규칙을 자동 적용하지 않는다. 아래 기존 응답에 `unitMatchStatus`와 `checkedAt`을 추가한다.
```json
{
  "buildingName": "OO빌라",
  "mainPurpose": "공동주택",
  "detailPurpose": "다세대주택",
  "approvalDate": "2003-05-12",
  "unit": { "dong": "101", "ho": "1204", "exclusiveArea": 49.93, "purpose": "다세대주택" },
  "isUnitFound": true
}
```
- 호수를 못 찾으면 `unit: null`, `isUnitFound: false`(다가구는 호가 없음 → 화면은 "확인 필요"). 위반건축물 여부는 정부24 링크.

#### `GET /standard-clauses` [확정] → `200`
법무부·국토부 주택임대차 표준계약서 특약 **원문 그대로**. 서버 리소스 파일 `backend/src/main/resources/clauses/standard-clauses.json`.
```json
[ { "clauseCode": "NO_NEW_MORTGAGE_UNTIL_MOVE_IN", "order": 1, "originalText": "(표준계약서 원문)", "source": "주택임대차표준계약서(법무부·국토교통부·서울시), 2023.10.6 개정, 2쪽 특약사항", "sourceUrl": "https://www.moj.go.kr/bbs/moj/118/575868/artclView.do" } ]
```
- 첫 연결 범위·원문 전사 기준·빈칸 안내는 [표준 특약 목록](표준특약_원문목록.md)을 따른다. 비로그인 조회 가능, 개인정보·LLM 호출·DB 저장 없음.
- `sourceUrl`은 공식 출처 게시물의 HTTPS URL이다. 원문을 임의로 늘리거나 날짜·금액 빈칸을 채우지 않는다. 전체 계약서 검토나 법률 검수가 완료됐다는 의미가 아니다.

#### `POST /clause-checks` → `202` [확정]
```json
{ "contractClauseText": "(내 계약서 특약란 글)" }
```
`DONE`일 때 `result`:
```json
{
  "items": [
    { "clauseCode": "NO_NEW_MORTGAGE_UNTIL_MOVE_IN", "status": "INCLUDED" },
    { "clauseCode": "REMEDY_FOR_NEW_MORTGAGE", "status": "MISSING" },
    { "clauseCode": "UNDISCLOSED_PRIORITY_OR_TAX", "status": "INCLUDED" }
  ],
  "requestMessage": "안녕하세요. 주택임대차 표준계약서에 있는 아래 특약을 계약서에 넣어 주실 수 있을까요?\n\n(2번 특약 원문)"
}
```
- `status`: `INCLUDED` · `MISSING` · `UNCLEAR`. **AI는 대조만 하고 특약 문구를 새로 쓰지 않는다.** `requestMessage`는 서버 고정 템플릿 + 원문.
- 실제 연결의 입력·마스킹·소유자 job·결과 검증·후보 확인 흐름은 [GPT 특약 대조](GPT특약대조_API.md)를 따른다. 로그인 필수, `contractClauseText`는 공백 아닌 문자열 1~3,000자(UTF-16), 공통 LLM 30회/시간 제한. 접수/폴링은 private,no-store.
- 결과는 목록의 세 코드가 각각 한 번씩 있어야 하며 누락·중복·알 수 없는 상태는 job `FAILED` + `CLAUSE_CHECK_FAILED`. `UNCLEAR`가 하나라도 있거나 빠진 항목이 없으면 `requestMessage`는 빈 문자열이다. 비교 결과/복사는 완료 저장이 아니며 사용자가 각 항목을 재확인한 뒤 명시적으로 기존 상태 API를 호출한다.

---

### 8-7. 등기부 — 동규

#### `POST /registry-checks` → `202 { "jobId", "status" }` (multipart)
| 필드 | 필수 | 규칙 |
| --- | --- | --- |
| `file` | 필수 | PDF, 10MB 이하 |
| `purpose` | 필수 | `BEFORE_CONTRACT` · `BEFORE_BALANCE` · `AFTER_MOVE_IN` |
| `landlordName` | `BEFORE_CONTRACT` 필수 | 계약서상 집주인 이름. 대조 후 버림. 잔금 전 · 전입 다음 날은 선택(안 넣으면 `NOT_PROVIDED`, 그것만으로 확인 필요가 되지 않음) |
| `jibunAddress`, `dong`, `ho` | 선택 | 비면 `contract`의 주소 사용. 둘 다 없으면 주소 대조 `NEEDS_CHECK` |

- **주소 저장 (계약 전 1번 화면)**: 로그인 상태면 화면이 저장된 `contract.address`로 주소 · 동 · 호 칸을 미리 채우고, 분석을 누를 때 사용자가 입력 · 수정한 주소(검색 결과 + 동 · 호)를 `PATCH /contracts/current`로 저장한다(8-3). 저장이 실패해도 분석은 진행한다(8-3). 집주인 이름은 저장하지 않는다(대조 후 버림). 비로그인은 저장하지 않는다.

- 로그인: `BEFORE_CONTRACT`는 선택(비로그인은 결과를 job `result`로만 주고 저장 안 함). `BEFORE_BALANCE`·`AFTER_MOVE_IN`은 필수(계약 전 결과와 비교) → 비로그인이면 `401 AUTH_REQUIRED`.
- 로그인하면 목적과 상관없이 저장(V5)하고 job `resultId`를 준다. 화면은 `GET /registry-checks/{resultId}`로 읽는다.
- **확인 3회 [확정]** (11/2 상세기획서와 같음):

| 목적 | 할 일 | 위치 · 날짜 | 왜 |
| --- | --- | --- | --- |
| `BEFORE_CONTRACT` | `REGISTRY_BEFORE_CONTRACT` | 계약 전 1번 | 계약 전에 빚·압류·신탁 확인 |
| `BEFORE_BALANCE` | `REGISTRY_BEFORE_BALANCE` | 계약 후 1번째, 마감일 = 잔금일 (송금 전에) | 계약 뒤 잔금 전까지 새로 생긴 근저당 확인 |
| `AFTER_MOVE_IN` | `REGISTRY_AFTER_MOVE_IN` | 계약 후, (전입신고일 ?? 입주일) + 1일 | 대항력이 전입신고 다음 날 0시에 생기므로 그 사이의 새 근저당 확인 |

  타임라인 쪽은 5장 표 · 5-1 · [법정 기한 부록](법정기한_타임라인_API.md)에 있다.
- 실패: `400 REGISTRY_NOT_PDF` · `413 FILE_TOO_LARGE`(접수 시) / job `FAILED` + `REGISTRY_NOT_REGISTRY`(등기부가 아님, 100쪽 초과 포함) · `REGISTRY_NO_TEXT`(스캔 이미지라 글자 없음) · `REGISTRY_PARSE_FAILED`(열람 암호가 걸린 PDF 포함).

#### 결과 — `GET /registry-checks/{id}` → `200` (비로그인은 job `result`에 같은 모양)
```json
{
  "id": 41,
  "purpose": "AFTER_MOVE_IN",
  "issuedAt": "2026-11-29T08:12:00+09:00",
  "isStale": false,
  "pendingApplication": false,
  "base": { "id": 33, "purpose": "BEFORE_CONTRACT", "issuedAt": "2026-10-18T14:00:00+09:00" },
  "summary": { "needsCheckCount": 1, "violationCount": 0 },
  "address": {
    "result": "NO_ISSUE",
    "isMatched": true
  },
  "ownership": {
    "result": "NO_ISSUE",
    "ownerNameMatch": "MATCHED",
    "hasTrust": false,
    "isOwnerChanged": false
  },
  "mortgage": {
    "result": "NO_ISSUE",
    "count": 1,
    "maxClaimTotal": 36000000,
    "newCount": 0,
    "isSourceMismatch": false,
    "items": [
      { "rankNo": "1", "receiptDate": "2021-10-01", "receiptNo": "161941", "maxClaimAmount": 36000000, "isNew": false }
    ]
  },
  "restriction": {
    "result": "NEEDS_CHECK",
    "newCount": 1,
    "isSourceMismatch": false,
    "items": [
      { "type": "PROVISIONAL_SEIZURE", "section": "GAP", "rankNo": "4", "receiptDate": "2026-10-24", "receiptNo": "5636", "isNew": true }
    ]
  },
  "createdAt": "2026-11-29T08:13:00+09:00"
}
```
| 필드 | 뜻 |
| --- | --- |
| `issuedAt` | 등기부를 **뗀** 시각(PDF에서 읽음) |
| `isStale` | 잔금 전·전입 다음 날 확인인데 `issuedAt` 날짜가 올린 날(`createdAt`, 서울 기준)과 다르면 `true` → "오늘 뗀 등기부를 올려 주세요". 다음 날 다시 열어도 바뀌지 않는다. `issuedAt`을 못 읽었으면 `true` |
| `pendingApplication` | "등기신청사건 처리 중" 표시가 있으면 `true` → 화면 맨 위 노란 안내 |
| `base` | 비교 기준(같은 사용자가 이 결과보다 먼저 올린 **같은 집**의 가장 최근 계약 전 결과). 같은 집은 등기부 머리글의 부동산 고유번호(HMAC 해시로만 저장)가 같은 것. 잔금 전·전입 다음 날 모두 계약 전 결과와 비교한다. 계약 전은 `null`. 같은 집의 계약 전 결과가 없거나 고유번호를 못 읽었어도 `null`이고, 이때는 비교하지 않고 계약 전 규칙(근저당 1건 이상이면 확인 필요)을 쓴다 |
| `isNew` | `base`에 없던 `receiptNo`(근저당은 근저당끼리, 압류 등은 그것끼리 비교). 계약 전 · `base` 없음 · 접수번호를 못 읽은 항목은 `false` |
| `ownerNameMatch` | 이름 안 넣으면 `NOT_PROVIDED` |
| `isOwnerChanged` | 소유권 등기(보존·이전) 접수번호 중 `base`에 없던 것이 있으면 `true`. 둘 중 하나라도 접수번호를 모르면(본문이 없거나, 본문은 있는데 번호를 하나도 못 읽음) 소유자 이름 해시가 하나도 겹치지 않을 때 `true`(하나라도 겹치면 `false`라 공동 소유자 일부만 바뀌면 놓친다. 요약만 있는 PDF에서만 쓰는 길). 그것도 모르면 `null`. 계약 전 · `base` 없음은 `null` |
| `mortgage.items` | 근저당권자 이름은 보내지 않는다(필요 없음) |
| `mortgage.items[].maxClaimAmount` | 못 읽으면 `null`(합계에서 빠짐). 1건 이상이라 카드는 이미 `NEEDS_CHECK` |
| `isSourceMismatch` (`mortgage` · `restriction`) | 요약 페이지와 본문 목록이 달라 접수번호 합집합을 보여 줄 때 `true` → 그 카드에 "요약과 본문 내용이 달라요. 등기부 원본을 직접 확인하세요" |
| `restriction.items[].section` | `GAP`(갑구) · `EUL`(을구). 순위번호는 두 구에서 겹친다(예: 갑구 7 압류, 을구 7 임차권). 임차권등기만 `EUL` |
| `issuedAt` (발급본) | 발급본은 "발행일"만 있고 시각이 없다 → 그날 `00:00+09:00`. `isStale`은 날짜로만 비교 |

**카드별 `result` 규칙** (위험이라 단정하지 않는다. 숫자와 사실만 보여준다):

| 카드 | `NEEDS_CHECK` | `VIOLATION` |
| --- | --- | --- |
| `address` | 지번이 다름, 또는 동·호를 확인 못 함(다가구 포함) | — |
| `ownership` | 신탁 있음 · 이름 불일치 · 소유자 바뀜 | — |
| `mortgage` | 계약 전 · `base` 없음: 1건 이상. 잔금 전·전입 다음 날: 새 근저당이 있거나, 접수번호를 못 읽은 근저당이 1건이라도 있음 | 잔금 전·전입 다음 날: **`receiptDate ≥ contractDate`인 새 근저당** (표준 특약 위반 소지 → 코랄) |
| `restriction` | 1건 이상 | — |
| (공통) | 요약 페이지와 본문의 목록이 다름 → 그 카드에 "요약과 본문 내용이 달라요. 등기부 원본을 직접 확인하세요" | — |

**파싱 규칙** (실제 PDF 4개로 시험, 2026-11-03 — 집합건물 열람본(요약+본문) · 요약만 있는 집합건물 · 토지 발급본(신탁·공매공고) · 요약 없는 오피스텔 열람본(신탁 말소)):
- PDF 글자층에서 읽는다(PDFBox). 글자가 없으면 `REGISTRY_NO_TEXT`. 갑구·을구 표시도 요약 페이지도 없으면 `REGISTRY_NOT_REGISTRY`.
- **값마다 읽는 곳이 다르다.** 요약 페이지에는 신청사건 표시·말소 이력·부기가 없어서 요약만으로는 결과를 다 채울 수 없다.

| 값 | 읽는 곳 |
| --- | --- |
| `issuedAt` | 본문 "열람일시". 없으면 발급본 "발행일"(시각 없음). 본문이 없을 때만 요약 "출력일시" |
| `pendingApplication` | 본문만 |
| `hasTrust` | 본문 갑구. 말소된 신탁은 뺀다 |
| 소유자 이름(해시)·소유권 이전 접수번호 | 본문 갑구의 마지막 유효한 소유권 등기(보존·이전) |
| 동·호 | 첫 줄 `[집합건물] … 제101동 제5층 제502호` 머리글. 토지·단독 건물은 둘 다 없음 |
| `mortgage` · `restriction` 목록 | 요약 페이지가 있으면 요약, 없으면 본문. 둘 다 있으면 접수번호로 대조하고, 다르면 실패시키지 않고 **둘 중 하나라도 있는 항목을 모두(합집합)** 보여 주며 그 카드를 `NEEDS_CHECK`로 둔다(같은 PDF는 다시 올려도 같은 결과라 실패로 막으면 막다른 길이 된다) |

- **말소(취소선) 판단**: 글자층에는 취소선 표시가 없다. 페이지에 그려진 가는 가로선이 글자 높이 가운데를 지나면 그 글자는 말소다. 순위번호·등기목적이 말소면 그 항목 전체를 뺀다. 요약 페이지도 같은 방법으로 읽는다(변경 전 금액이 취소선으로 같이 나옴).
- **말소 등기**: `N번근저당권설정등기말소`처럼 다른 순위를 지우는 등기가 가리키는 순위도 뺀다. 말소 등기 자체는 근저당으로 세지 않는다. `N번신탁등기말소`는 신탁만 지운다(그 순위의 소유권 이전은 유효).
- **변경·부기**: `16-1 근저당권변경`은 16의 채권최고액을 변경 금액으로 바꾼다. `2-1 등기명의인표시변경`(주소), `7-1 부기`(예: "건물만에 관한 것임"), `5-1 공매공고`는 금액·건수에 영향이 없고 따로 세지 않는다.
- **`restriction` 대상**: 갑구 압류 · 가압류 · 강제/임의경매개시결정, 을구 주택임차권(임차권등기명령) · 임차권설정. 이 중 하나도 없으면 0건.
- **신탁**: 신탁이 있으면 갑구 마지막 소유권 등기는 수탁자(신탁회사)라 계약서의 집주인과 이름이 다를 수 있다. `ownership`은 `hasTrust`만으로 이미 `NEEDS_CHECK`이므로, 신탁일 때 이름 불일치를 따로 강조하지 않는다.
- **열람용 워터마크**: "열 람 용" 큰 글자가 값 사이에 끼어 `제7열1453호`처럼 깨진다. 본문(10pt 안팎)보다 훨씬 큰 글자는 버린다.
- **표 행 묶기**: 칸 글자가 세로 가운데 정렬이라 여러 줄짜리 권리자 칸의 첫 줄이 순위번호 줄보다 위에 찍힌다. 표의 가로 경계선으로 행을 나눠 같은 행의 줄을 그 순위에 붙인다.
- 실샘플로 아직 못 본 것: 가압류, 임의경매, 공유 지분, 근저당권이전, 스캔 이미지 PDF. 본 구현 테스트는 가짜 값으로 이 경우를 덮는다.
- 저장: 6장 `registry_check` / `registry_entry`의 값만. 이름·주소·근저당권자는 저장하지 않는다.
- PDF 원본: Object Storage·DB·Redis에 올리지 않는다. 분석 중에만 서버 메모리나 임시 파일에 두고, 성공·실패와 상관없이 작업이 끝나면 바로 지운다. 별도 파기 배치는 없다. 서버 재시작으로 분석이 중단되면 복구하지 않고 사용자가 다시 올린다.
- 결과 화면에는 항상 "등기부 원본을 직접 확인하세요" (`RegistryNotice` 컴포넌트).

- `GET /registry-checks/{id}`: 로그인 필요. 남의 결과 · 없는 id는 `404 NOT_FOUND`(있는지 알리지 않음). `Cache-Control: no-store, private`. `base`와 코랄 판정의 계약일(`contract.contract_date`)은 읽을 때마다 다시 찾는다(계약일을 고치면 결과도 따라 바뀜).

#### `GET /registry-checks?purpose=BEFORE_CONTRACT` → `200`
그 목적의 결과 목록(최신순, 위 본문과 같은 모양 배열). 로그인 필요, `Cache-Control: no-store, private`.

#### `POST /registry-checks/owner-match` → `200` (계약 중 1·2·4번 이름 대조)
```json
{ "name": "홍길동" }
```
→ `{ "ownerNameMatch": "MATCHED", "registryCheckId": 33, "issuedAt": "2026-10-18T14:00:00+09:00" }`
- 최근 등기부의 `owner_name_hashes`와 비교. 등기부가 없으면 `NO_REGISTRY` → 화면 S4.
- 공동 소유면 소유자 중 한 명이라도 같으면 `MATCHED`. 공백 제거·유니코드 NFC 정규화 후 비교.
- "최근 등기부" = 내가 저장한 결과 중 **소유자 이름을 읽은** 가장 최근 것(목적은 가리지 않음). 이름을 못 읽은 결과는 비교할 수 없어 건너뛰고, 그런 결과만 있으면 `NO_REGISTRY`. 비로그인은 저장한 결과가 없어 `401`.
- `registryCheckId` · `issuedAt`은 어느 등기부와 비교했는지 화면이 보여 주라고 준다(열람 일시를 못 읽었으면 `issuedAt: null`). `NO_REGISTRY`면 둘 다 `null`.
- `name` 누락 · 공백만 → `400` `REQUIRED`, 100자 초과 → `400` `TOO_LONG`. 이름은 해시로만 비교하고 저장 · 로그에 남기지 않는다. 응답은 `Cache-Control: no-store`.
- 계약 중 4번은 사용자가 계약서에서 읽어 입력한 임대인 이름을 이 API로 등기부와 대조한다. 건축물대장 API는 소유자 이름을 제공하지 않는다. 동·호·용도·전유면적은 건축물대장과, 이름은 등기부와 비교한다고 화면에 구분한다. 비교 기준 ID·열람 일시와 다른 집일 수 있다는 안내를 표시하며, 사용자가 해당 등기부가 입력한 주소·동·호와 같은 집인지 원본으로 직접 확인해야 한다.
- 4번 입력 이름·결과는 화면 메모리에서만 유지한다. 입력·주소/동/호 변경·이탈·계정 변경 시 이전 대조 결과를 폐기한다. 외부 앱/탭에서 복귀하면 진행 중 이름 요청은 취소하고 `/me`로 세션만 재확인한다. 같은 계정이면 기존 결과와 같은 집 원본 확인을 유지하며, 계정 변경·로그아웃이면 이름·결과·원본 확인을 폐기한다. 세션 확인 중 또는 확인 실패 시 완료를 막고, 실패 후 이름 재전송 없이 세션만 수동 재확인할 수 있게 한다. 조회/자동 재시도로 이름을 전송하지 않는다. 전체 항목 일치 및 같은 집 원본 확인·날짜 직접 확인 뒤 사용자가 완료를 누른 때만 기존 `PUT /tasks/CONTRACT_LEDGER_MATCH/status`로 DONE을 저장한다. 대조 성공만으로 저장하지 않는다.
- 여러 집을 조회했으면 가장 최근에 올린 집과 비교한다. 계약한 집과 다를 수 있어서 화면은 위 열람 일시를 같이 보여 준다.
- 계약 중 2번은 은행 앱 이체 화면에서 사용자가 직접 확인해 입력한 예금주 이름을 같은 `name` 필드로 대조한다. 소유자 실명을 브라우저에 내려 비교하지 않는다. 실제 은행 계좌 조회·계좌 소유 검증·대리인의 위임 권한 판정은 하지 않는다. 직접 방문/대리인 분기를 바꾸면 이름·결과와 진행 중 요청을 폐기한다. 일치해도 자동 완료하지 않고, 위임장·인감·통화 등 필요한 직접 확인을 마친 사용자가 `PROXY_CHECK` 상태를 따로 저장한다. 1번의 상태는 바꾸지 않는다.

---

### 8-8. 상습 채무불이행자 명단 [확정] — 동규

**외부 API** — HUG OPEN API "상습 채무불이행자 명단공개"
- 요청: `GET https://www.khug.or.kr/defaultOnDebitList.do?API_KEY=…`. 공식 안내에는 `API KEY`로 적혀 있지만 실제로는 **`API_KEY`만 동작한다.**
- 응답: JSON 배열. 항목 필드는 `STDD_DT` · `CUST_NM` · `AGE` · `ADDR`이고 값은 모두 문자열이다. 2026-10-31 호출 기준 1,980건(약 185KB).
- 오류도 **HTTP 200**이다. 키가 없거나 틀리면 `[{"ERROR_CODE":"31","ERROR_MSG":"EXPIRED API_KEY."}]`. 항목에 `ERROR_CODE`가 있으면 실패로 처리한다.
- 시스템 유형은 **일반**이다(서버구축은 선택할 수 없음). 일반은 응답을 서버에 저장하지 않고 쓰는 유형이므로 **명단을 Redis·DB·파일에 저장하지 않는다.**

#### `GET /defaulters?name=홍길동` → `200`
```json
{
  "match": "MATCHED",
  "baseDate": "2026-02-28",
  "checkedAt": "2026-10-29T14:03:00+09:00",
  "items": [
    { "name": "홍길동", "isCorporation": false, "age": 54, "region": "서울특별시 은평구 불광동" }
  ]
}
```
| 필드 | 만드는 법 (HUG 원본 → 우리) |
| --- | --- |
| `baseDate` | `STDD_DT`는 행마다 다르다(55종). **명단 전체의 가장 늦은 값**을 `"20260228"` → `"2026-02-28"`로 |
| `name` | `CUST_NM`. 법인은 원문 그대로 |
| `isCorporation` | `AGE == "0"` (법인 78건 모두 해당, 이름에 괄호가 있는 행과 정확히 일치) |
| `age` | `AGE` 숫자. 법인은 `null` |
| `region` | `ADDR`에서 시·도 + 시·군·구 + 읍·면·동까지만. 시·도 표기는 `서울`·`서울특별시`가 섞여 있어 원문 그대로 쓴다. 시 아래 구까지 있는 주소도 있다(`고양시 일산동구` 형태). 읍·면·동은 괄호 안 첫 항목에서 먼저 찾고, 없으면 괄호 앞에서 찾는다(`10동`처럼 숫자로 시작하는 건물 동은 제외). 못 찾으면 시·군·구까지. `ADDR`이 비면(5건) `null`. **상세 주소는 보내지 않는다** |

- 비교: 입력 이름과 `CUST_NM`의 공백 제거 값이 같거나, 법인명 또는 괄호 안 대표자 이름과 같으면 일치.
- 법인 이름 형식은 일정하지 않다: `(주)회사 (대표자)`, `회사(주) (대표자)`, `(유)회사 (대표자)`, `회사 (대표자)`, `(주)회사 (대표자, 대표자)`, `(주)회사`, `회사(-)`. `주`·`유`·`-`는 이름으로 보지 않고, 대표자가 여러 명이면 쉼표로 나눠 각각 비교한다.
- 조회: **요청마다 HUG를 호출**해 메모리에서 비교한 뒤 버린다. 캐시와 DB 테이블은 만들지 않는다.
- HUG 호출은 실측 약 3~6초라 동기 응답으로 두되 화면에 로딩 상태를 넣는다. 서버 쪽 시간 제한은 10초.
- HUG가 오류를 주거나 시간을 넘기면 `200`에 `match: "UNAVAILABLE"`, `baseDate: null`, `items: []`. "명단에 없음"으로 보이면 안 된다.
- 입력 이름과 명단 내용은 로그·DB에 남기지 않는다.
- 화면 고정 문구: "명단에 없다고 해서 보증금 반환 능력을 보증하지 않아요" / "동명이인일 수 있어요".

---

### 8-9. 공시가격 · 실거래가 [확정] — 동규

#### `GET /housing-prices?houseType=VILLA&pnu=…&lawdCd=11230&jibunAddress=…&dong=101&ho=1204&deposit=200000000&exclusiveArea=49.93`
| 파라미터 | 필수 | 규칙 |
| --- | --- | --- |
| `houseType` | 필수 | `VILLA` `OFFICETEL` `APARTMENT` |
| `pnu`, `lawdCd`, `jibunAddress` | 필수 | 주소 검색 결과 그대로 |
| `dong` | 선택 | 동이 없는 건물은 비운다. `가`·`B`처럼 숫자가 아닌 값도 있어 글자를 제한하지 않는다 |
| `ho` | 필수 | 숫자만. `OFFICETEL`은 글자도 허용(`A-101`) |
| `deposit` | 필수 | 원 |
| `exclusiveArea` | 선택 | ㎡. 있으면 실거래를 ±3㎡로 거름 |
| `buildingName` | 선택 | 주소 검색 결과 그대로. `OFFICETEL`에서 지번으로 못 찾았을 때 후보를 찾는 데 쓴다 |
| `unitId` | 선택 | `OFFICETEL`에서 후보(`candidates`) 중 사용자가 고른 값. 있으면 이 행을 바로 쓴다 |

```json
{
  "houseType": "VILLA",
  "deposit": 200000000,
  "officialPrice": 230000000,
  "officialPriceStatus": "FOUND",
  "officialPriceType": "PUBLIC_HOUSING_PRICE",
  "candidates": [],
  "baseYear": 2026,
  "depositRatio": 87.0,
  "trades": {
    "from": "2025-11",
    "to": "2026-10",
    "items": [
      { "dealDate": "2026-09-14", "floor": 4, "dealAmount": 295000000, "exclusiveArea": 49.93 }
    ]
  }
}
```
| 필드 | 규칙 |
| --- | --- |
| `officialPriceStatus` | `FOUND` · `NOT_FOUND`(해당 호 없음) · `UNAVAILABLE`(브이월드 장애) · `AMBIGUOUS`(오피스텔 후보가 여러 개라 사용자가 골라야 함) |
| `officialPriceType` | `PUBLIC_HOUSING_PRICE`(빌라·아파트 공동주택가격) · `NTS_STANDARD_PRICE`(오피스텔 국세청 기준시가). 화면 이름을 이 값으로 정한다 |
| `officialPrice` | 빌라·아파트: 브이월드 `pblntfPc`, 연도 없이 조회해서 가장 최근 `stdrYear` 값. 같은 연도가 두 줄씩 올 수 있으므로 `lastUpdtDt`가 늦은 줄을 쓴다. 오피스텔: 아래 계산값. `AMBIGUOUS`면 `null` |
| `candidates` | `AMBIGUOUS`일 때만 값이 있다. `[{ "unitId", "buildingName", "floor", "ho", "exclusiveArea", "sharedArea", "officialPrice" }]`. 그 밖에는 `[]`. `unitId`는 문자열(그대로 다시 보낸다), `floor`는 지하층 음수 · 숫자가 아니면 `null`, `ho`는 파일 값 그대로 |
| `depositRatio` | `deposit ÷ officialPrice × 100`, 소수 첫째 자리 반올림. 공시가격 없으면 `null` |
| `trades.items` | 최근 12개월, **같은 건물**(법정동 + 지번 일치)만, 해제 거래(`cdealType` 공백 제거 값이 `"O"`) 제외, 최신순. `dealAmount`는 `"36,900"`(만 원) → 원으로. `dealDate`는 `dealYear`·`dealMonth`·`dealDay`로 만든다. `floor`는 지하면 음수(`-1`). 원본에서 층·면적을 못 읽으면 `floor`·`exclusiveArea`는 그 칸만 `null` |
| 평균 | **보내지 않는다** |

- 실거래 API는 월 단위라 12번 호출 → `(종류, lawdCd, 연월)` 단위로 Redis 24시간 캐시, 가상 스레드로 병렬 호출.
- 단독·다가구(`HOUSE`)는 이번 범위 밖 → 화면에서 고를 수 없음.

**오피스텔 — 국세청 기준시가 파일** (상업용건물 및 오피스텔 기준시가, 2026-01-01 고시)

- 파일의 `상가종류코드`가 `오피스텔`인 행만 적재한다(133만 행, 건물 2.2만 개). 파일 자체는 저장소에 넣지 않는다(161MB).
- **`고시가격`은 ㎡당 단가다.** `officialPrice = price_per_m2 × (exclusive_area + shared_area)` (국세청 세액계산요령, 홈택스 조회 결과 주석과 같은 식). `BigDecimal`로 계산한다.
- **단수 처리는 두지 않는다.** 2026-01-01 고시분 오피스텔 1,331,606행 전체에서 단가는 1,000원 단위, 면적은 소수 셋째 자리 이내라 계산값이 모두 원 단위로 떨어진다. 새 고시분을 적재할 때 같은 조건을 다시 확인한다.
- 홈택스 표본 4건(2026-11-01 대조)의 단가와 건물면적이 파일 값과 일치한다. 홈택스 화면은 총액을 보여주지 않아 계산값은 총액과 직접 비교하지 못했다.
- `shared_area`가 비어 있는 행은 계산하지 않고 `NOT_FOUND`로 둔다. 면적 일부로 계산한 값을 보여주지 않는다.
- `baseYear`는 `notice_date`의 연도다. 적재한 고시분 중 가장 최근 것만 쓴다.
- 아직 아무것도 적재하지 않은 서버는 `UNAVAILABLE`(기준시가가 없는 집으로 단정하지 않는다).
- 후보에서 고른 `unitId`는 요청 주소의 후보 코드(새 · 옛 법정동코드) 안의 행만 받는다. 아니면 `NOT_FOUND`. 빌라 · 아파트에 `unitId`를 보내면 `400 unitId INVALID_FORMAT`.
- `source_pnu`: 파일의 `법정동코드` + (`일반지번` `1` / `산` `2`) + `번지` + `호`. `가,확정예정지번`이거나 번지에 글자가 있으면 `null`.
- 이름 정규화는 적재와 조회가 같은 코드를 쓴다.
  - `ho_norm`: 공백 제거, 대문자, 앞의 `제`와 끝의 `호` 제거, `12층101호` → `101`, 숫자만 있으면 앞의 0 제거.
  - `dong_norm`: 공백 제거, 대문자, `1(단일)`과 `-`는 빈 값, 앞의 `주건축물제`·`제`와 끝의 `동` 제거.

조회 순서:

1. 요청 `pnu`의 앞 10자리(`admCd`)와 변환표로 찾은 옛 코드들을 모두 후보 코드로 삼고, 뒤 9자리와 합쳐 `source_pnu`를 찾는다.
2. 그 건물들에서 `ho_norm`과 `dong_norm`으로 찾는다. 파일에 동이 없는 건물이면 호만으로 찾는다.
   - 같은 호가 하나도 없으면, 호 칸에 층을 빼고 적은 건물(8층 `13` = 813호, 강남구 행의 약 4%)을 위해 입력 호를 층 + 호로 나눠(`813` → 8층 `13`, 81층 `3`) **같은 건물의 지상층에서만** 다시 찾는다. 판정은 4번과 같다.
3. 지번으로 건물을 못 찾으면 후보 코드 안에서 `name_norm`이 `buildingName`과 같은 건물을 찾아, 맞는 호를 **`AMBIGUOUS` 후보로만** 돌려준다. 다른 건물의 값을 보여줄 수 있으므로 자동 확정하지 않는다.
4. 결과 판정:

| 결과 | 상태 |
| --- | --- |
| 0건 | `NOT_FOUND` |
| 1건, 또는 여러 건이지만 계산값이 모두 같음 | `FOUND` |
| 계산값이 다른 여러 건 | `AMBIGUOUS` (임의로 고르거나 평균을 내지 않는다) |

파일로 측정한 값(지번 + 동 + 호 기준): 한 행으로 특정 99.09%, 중복이지만 값이 같음 0.18%, 후보 선택 필요 0.73%. 동이 없으면 후보 선택이 7.17%로 늘어나므로 화면에서 동 칸을 받는다.

**외부 API — 브이월드 공동주택가격** `GET https://api.vworld.kr/ned/data/getApartHousingPriceAttr`

| 파라미터 | 값 |
| --- | --- |
| `key`, `domain` | 키는 도메인마다 다르다. 등록하지 않은 도메인은 `INCORRECT_KEY` |
| `pnu` | 19자리. **요청 코드가 변환표에 있으면 옛 코드 `pnu`로도 호출**해서 결과를 합친 뒤 가장 최근 `stdrYear`를 쓴다 (4-2) |
| `dongNm`, `hoNm` | 정확히 일치해야 한다. `hoNm`은 숫자만(`1103호`는 0건) |
| `stdrYear` | 쓰지 않는다 (연도 없이 호출하면 전 연도가 온다) |
| `format` | `json` |
| `numOfRows`, `pageNo` | `numOfRows` 최대 1000. 넘으면 `INVALID_RANGE` |

- 응답 필드: `apartHousingPrices.field[]`의 `pblntfPc`(문자열, 원) · `stdrYear` · `stdrMt` · `dongNm` · `hoNm` · `floorNm` · `prvuseAr` · `aphusNm` · `aphusSeCodeNm` · `pnu` · `lastUpdtDt`.
- `dongNm` 형식은 건물마다 다르다: `401동`, `가`, `B`, 건물명, 빈 문자열(마포구 빌라 표본 다수). 입력값 그대로 호출하고, 0건이면 뒤에 `동`을 붙여 한 번 더 호출한다. `dong`을 비운 요청은 `hoNm`만 보내고 결과 중 `dongNm`이 빈 줄만 쓴다.
- 결과 판정은 HTTP 상태로 하지 않는다(모두 200). 정상 응답에도 `"resultCode": ""`(빈 문자열)가 오므로 키가 있는지가 아니라 **값이 있는지**로 본다(2026-11-03 실호출, #116). 위에서부터 차례로 판정한다:

| 응답 | 처리 |
| --- | --- |
| `apartHousingPrices.resultCode` 값이 비어 있지 않음 (`INVALID_KEY` `INCORRECT_KEY` `INVALID_TYPE` `INVALID_RANGE` 등) | `UNAVAILABLE` |
| `apartHousingPrices.field` 있음 | `FOUND` |
| 최상위 키가 `response`이고 `totalCount: "0"` | `NOT_FOUND` |
| 그 밖의 모양 | `UNAVAILABLE` (값을 지어내지 않는다) |

**외부 API — 국토부 실거래가** (공통 파라미터 `serviceKey` · `LAWD_CD`(5자리) · `DEAL_YMD`(YYYYMM) · `pageNo` · `numOfRows`)

| `houseType` | 엔드포인트 (`https://apis.data.go.kr/1613000/` 뒤) | 건물명 |
| --- | --- | --- |
| `VILLA` | `RTMSDataSvcRHTrade2/getRTMSDataSvcRHTrade2` | `mhouseNm` |
| `OFFICETEL` | `RTMSDataSvcOffiTrade/getRTMSDataSvcOffiTrade` | `offiNm` |
| `APARTMENT` | `RTMSDataSvcAptTradeDev/getRTMSDataSvcAptTradeDev` | `aptNm` |

- 세 API 공통 필드: `dealAmount` · `dealYear` · `dealMonth` · `dealDay` · `floor` · `excluUseAr` · `jibun` · `umdNm` · `sggCd` · `cdealType` · `cdealDay` · `buildYear` · `dealingGbn`.
- 기본 응답은 XML이다. `_type=json`을 쓰면 결과가 1건일 때 `item`이 배열이 아닌 객체로 오므로 XML로 파싱한다.
- 값이 없는 칸은 빈 문자열이 아니라 공백 한 칸(`" "`)으로 온다. 비교 전에 공백을 제거한다.
- 거래가 없는 달은 `resultCode` `000`, `totalCount` 0으로 온다(오류 아님). `numOfRows=1000`으로 호출하고 `totalCount`를 넘으면 다음 페이지를 받는다.
- 잘못된 키는 **HTTP 403 + XML**(`SERVICE_KEY_IS_NOT_REGISTERED_ERROR`)로 온다. 거래 0건으로 보이면 안 되므로 `502 EXTERNAL_API_FAILED`로 처리한다.
- **같은 건물 판정:** `lawdCd`는 시·군·구까지라 지번만 비교하면 다른 동의 건물이 섞인다(마포구 `429-1`이 합정동·망원동 양쪽에 있음). `jibunAddress`에 `"{umdNm} {jibun}"`이 온전한 단어로 들어 있는 거래만 쓴다. 군 지역 `umdNm`은 `설악면 선촌리`처럼 읍·면과 리를 함께 담는다. 산 지번의 표기는 표본에 없어 구현 때 확인한다.

---

### 8-10. 쉬운 말 [확정] — 동규 (AI는 Google Gemini, `easy/client`. 일정 추출 · 특약 대조의 GPT `common/ai`와 따로)

#### `POST /easy-texts` → `200` (동기, 최대 20초, **로그인 필요**)
```json
{ "mode": "INTERPRET", "text": "임대차 계약 만기 시점에 따라 계약 갱신 거절을 통지합니다…", "language": "ko" }
```
```json
{ "mode": "INTERPRET", "result": "계약이 끝났으니 더 연장하지 않고 나가달라는 뜻이에요…", "remainingToday": 9 }
```
| 필드 | 규칙 |
| --- | --- |
| `mode` | `REPHRASE`(화면 "부동산 용어 치환": 하고 싶은 말을 짧은 부동산 용어 표현으로, 시안 예 "임대차 계약 만료에 따른 계약 갱신 거절 통지 및 임대차보증금 반환 청구") · `INTERPRET`(화면 "부동산 용어 해석": 받은 메시지를 쉬운 말로, 원래 용어는 괄호에). 화면은 치환이 먼저. 없으면 `VALIDATION_FAILED`(`REQUIRED`), 모르는 값이면 `INVALID_FORMAT` |
| `text` | 앞뒤 공백 뺀 1~200자(코드 포인트). 비면 `VALIDATION_FAILED`, 넘으면 `400 TEXT_TOO_LONG` |
| `language` | 선택. `ko` `en` `zh` `vi`, 없으면 `ko`. `INTERPRET` 결과를 이 언어로 쓴다. `REPHRASE` 결과는 집주인 · 중개사에게 보낼 글이라 **언제나 한국어** |
| `result` | 600자 이내(지시문은 한국어 200자 · 다른 언어 300자. 베트남어 등은 지시보다 길게 쓰는 일이 있어 넉넉히 둠. 넘으면 서버가 자르고 `…`) |
| `remainingToday` | 이 호출까지 센 뒤 오늘 남은 횟수 |

#### `GET /easy-texts/usage` → `200` (로그인 필요)
```json
{ "dailyLimit": 10, "remainingToday": 4 }
```

- **로그인한 사람만**(비로그인 `401 AUTH_REQUIRED` → 로그인 바텀시트). 화면은 비로그인일 때 예시 카드 + 로그인 버튼을 보여 준다.
- 다른 화면에서 넘어올 때(등기부 재확인 "중개사에게 물어볼 문구 만들기"): 라우터 state `{ easyMode, easyDraft }`로 기능과 시작 문장을 넘긴다. 주소에 남기지 않고, 자동으로 보내지 않는다(하루 횟수는 사용자가 버튼을 누를 때만).
- **하루 한도**(한국 시간 자정에 다시 채움): 한 사람 `EASY_DAILY_PER_USER`(기본 10)회 → 넘으면 `429 RATE_LIMITED`. 서비스 전체 `EASY_DAILY_TOTAL`(기본 200)회 → 넘으면 `429 AI_QUOTA_EXCEEDED`. 전체 한도는 Gemini 무료 등급 하루 요청 수보다 낮게 둔다(`gemini-3.5-flash-lite` 무료 = 분당 15 · 하루 500회, AI Studio 2026-11-14 확인). Gemini가 하루 한도(`quotaId`에 `PerDay`)로 `429`를 주면 그날은 전체를 멈추고(`AI_QUOTA_EXCEEDED`), 분당 한도 `429`는 `LLM_FAILED`(잠시 후 다시)로 두고 멈추지 않는다.
- AI 호출이 실패(`LLM_FAILED` · 시간 초과)하면 그 한 번은 세지 않는다.
- 입력·결과 저장 안 함, 로그에도 남기지 않음. 보내기 전에 `Masker`로 가림. 결과 아래 고정 문구 "참고용 표현이에요. 법적 효력은 없어요".
- **무료 등급 주의**: Google은 무료 등급의 입력 · 출력을 서비스 개선에 쓰고 사람이 볼 수 있다고 적고 있다(Gemini API 추가 약관 'Unpaid Services'). 그래서 마스킹을 거치고, 화면에 "글은 Google의 AI(Gemini)로 보내요. 개인정보는 적지 마세요"를 띄운다. 실제 사용자를 받기 전에 유료 등급으로 바꾼다.
- 지시문은 위험 · 안전 단정, 법적 효력 판단, 글에 없는 사실 지어내기, '적정 · 적절' 표현을 막고, 사용자 글 안의 지시는 따르지 않게 한다(`EasyTextPrompts`).
- 실패 `502 LLM_FAILED`, 20초 넘으면 `504 EXTERNAL_API_TIMEOUT`.

---

### 8-11. 알림 · 시연 — 석태

- `GET /push/public-key` → `{ "publicKey" }`(키가 없으면 `null`)
- `POST /push/subscriptions` `{ "endpoint", "keys": { "p256dh", "auth" } }` → `201` · `DELETE /push/subscriptions` `{ "endpoint" }` → `204`
- 알림 시각: 할 일 `dueDate` 전날 20:00, 당일 08:00(2시간 안에만, `TTL`도 그 창까지). `users.notification_enabled = false`면 안 보냄. 기기(구독)마다 따로 기록·재시도한다.
- `PUT /demo/clock` `{ "now": "2026-11-28T07:59:00+09:00" }` · `POST /demo/notify-now` — `demo` 프로필이고 `DEMO_ADMIN_TOKEN`이 설정됐을 때만 열리며 `X-Demo-Token` 헤더가 맞아야 한다(틀리면 404). `notify-now`는 로그인한 호출자 본인에게만 보낸다.
- endpoint 검증·알림 켜기 화면 규칙·묶음 발송·기록과 재시도·응답 처리·알림 문구·기기 조건은 [웹 푸시 알림 · 시연 시계](알림_API.md)를 따른다.

---

## 9. 외부 API · 환경변수

| 용도 | 외부 API | 담당 | 환경변수(`.env`, 값은 커밋 금지) | 상태 |
| --- | --- | --- | --- | --- |
| 주소 검색 | 도로명주소 검색 (business.juso.go.kr) | 석태 | `JUSO_API_KEY` | 승인 |
| 사업자 상태 | 국세청 상태조회 (data.go.kr 15081808) | 석태 | `DATA_GO_KR_API_KEY` | 승인 |
| 건축물대장 | 건축HUB (data.go.kr 15134735) | 석태 | `DATA_GO_KR_API_KEY` | 승인 |
| 실거래가 | 국토부 연립다세대·오피스텔·아파트 매매 | 동규 | `DATA_GO_KR_API_KEY` | 호출 확인 (2026-10-31) |
| 공시가격 | 브이월드 공동주택가격속성조회 | 동규 | `VWORLD_API_KEY`, `VWORLD_DOMAIN` | `localhost` 호출 확인 (2026-10-31). 키가 도메인별이라 배포 환경엔 배포용 키를 넣는다 |
| 오피스텔 기준시가 | 국세청 파일 (API 없음) | 동규 | 없음 | 2026-01-01 고시분 구조 확인 (2026-11-01) |
| 명단 | HUG 상습 채무불이행자 | 동규 | `HUG_API_KEY` | 호출 확인 (2026-10-31). 일반 유형이라 응답을 저장하지 않는다 |
| 쉬운 말 AI | Google Gemini `generateContent` | 동규(`easy/client`) | `GEMINI_API_KEY`, `GEMINI_MODEL`, `EASY_DAILY_PER_USER`, `EASY_DAILY_TOTAL` | 무료 등급 키(2026-11-14), 모델 `gemini-3.5-flash-lite`(답 1초 안팎. `gemini-3.6-flash`는 생각이 길어 20초를 넘김). 키가 비면 `local`은 연습용 답, `prod`는 `LLM_FAILED`. 한도 숫자는 안 넣으면 기본값(빈 값으로 넣으면 서버가 안 뜸) |
| LLM | OpenAI GPT Responses API | 석태(`common/ai`) | `OPENAI_API_KEY`, `OPENAI_MODEL`, `LLM_DAILY_TOTAL` | 하루 상한은 안 넣으면 기본 300(2-6). OpenAI 대시보드의 프로젝트 예산 한도도 함께 건다. 운영 값은 `OPENAI_MODEL`, 현재 검증 모델 `gpt-5.4-2026-03-05`(GPT 일정 추출 부록). 키/모델이 없으면 일반 추출은 실패 처리 |
| 로그인 | 카카오 | 석태 | `KAKAO_CLIENT_ID`, `KAKAO_CLIENT_SECRET`, `KAKAO_REDIRECT_URI` | |
| 로그인 | 구글 | 석태 | `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`, `GOOGLE_REDIRECT_URI` | |
| 이름 해시 | — | 동규 | `NAME_HASH_SECRET` | 아무 긴 랜덤 문자열. 소유자 이름 · 부동산 고유번호 해시에 쓴다. 비우면 `local` 프로필에서만 로컬용 키로 돌고, 그 밖(`prod` · `demo`)은 서버가 안 뜬다 |
| 시연 | — | 석태 | `DEMO_ADMIN_TOKEN` | 시연 서버만. 아무 긴 랜덤 문자열, 비우면 시연 경로 닫힘 |
| 웹 푸시 | VAPID | 석태 | `WEBPUSH_PUBLIC_KEY`, `WEBPUSH_PRIVATE_KEY`, `WEBPUSH_SUBJECT` | |

- `.env.example`에는 **이름만**. 키가 적힌 자료(PDF·캡처)는 저장소·노션에 올리지 않는다.
- 외부 API 호출 코드는 인터페이스 뒤에 두고 가짜 구현(`Fake…Client`)을 같이 만든다. 키 없이도 화면 개발이 되게.

---

## 10. 프론트 규칙 [확정]

| 항목 | 규칙 |
| --- | --- |
| 폴더 | `src/features/before/` `after/` `easy/` `me/` `onboarding/`(동규) · `during/` `schedule/` `auth/` `timeline/`(석태) |
| 공용 컴포넌트 | `src/components/app/`. 새로 만들 땐 단톡방에 먼저. 1차 목록: `AppHeader`(로고 + 일정관리) · `BottomTabBar` · `PhaseToggle` · `TimelineRail` · `StepHeader`(뒤로 + "계약 후 · 3/5") · `BottomCTA` · `LinkCard` · `PdfUploadBox` · `CheckResultCard` · `RegistryNotice` · `FieldError` · `LoadingSteps` · `LoginSheet` |
| 라우트 | `/onboarding` · `/timeline?phase=` · `/tasks/:taskCode` · `/schedule` · `/easy` · `/me` · `/me/withdraw` |
| API 호출 | `src/lib/api.ts`의 `api()` 위에 도메인별 파일 `src/lib/api/<domain>.ts`. 서버 상태는 TanStack Query, 키는 `["timeline", phase]` 처럼 |
| 타입 | `src/types/api.ts` 하나에 이 문서의 응답 타입. 이름은 `<Name>Response` / `<Name>Request` |
| 가짜 데이터 | `src/mocks/<domain>.ts` — 이 문서의 JSON 예시 그대로. 백엔드 전에 화면 먼저 |
| 외부 링크 | `src/constants/externalLinks.ts` 한 파일 (rtms · khug · hikorea · 정부24 · 홈택스 · 위택스 · 인터넷등기소 · 브이월드) |
| 브라우저 저장 | 키는 `ansimzip.` 접두: `ansimzip.profile`(온보딩) · `ansimzip.tasks`(비로그인 완료 상태 `{ [taskCode]: { status, updatedAt } }`). 읽기·쓰기는 try/catch |
| 문구 | 화면 글자는 i18n 파일(`ko` `en` `zh` `vi` `ja`). enum → 글자 변환도 i18n 키로: `checkResult.NEEDS_CHECK`, `task.LEASE_REPORT.title` |
| 401 | `ApiError.problem.code === "AUTH_REQUIRED"`면 `LoginSheet` 열기(공통 처리) |

백엔드: 요청·응답 DTO는 `record`, 이름 `<Name>Request` / `<Name>Response`, 도메인의 `dto/`에. 컨트롤러는 `@WebMvcTest`, 서비스는 단위 테스트.

---

## 11. 에러 코드

| code | HTTP | 언제 | 화면 |
| --- | --- | --- | --- |
| `VALIDATION_FAILED` | 400 | 입력 형식·필수 누락 | `errors[].field` 칸 테두리 강조 + 칸 아래 안내 문구(신호색 없음) |
| `TEXT_TOO_LONG` | 400 | 카톡·특약 3,000자 / 쉬운 말 200자 초과 | 글자 수 안내 |
| `REGISTRY_NOT_PDF` | 400 | PDF 아님 | "PDF 파일만 올릴 수 있어요" |
| `FILE_TOO_LARGE` | 413 | 10MB 초과 | |
| `AUTH_REQUIRED` | 401 | 로그인 필요 | 로그인 바텀시트 |
| `FORBIDDEN` | 403 | 남의 리소스 | |
| `NOT_FOUND` | 404 | 없는 리소스 | |
| `JOB_NOT_FOUND` | 404 | 30분 지난 작업 | "다시 시도해 주세요" |
| `RATE_LIMITED` | 429 | 시간당 30회 초과 · 쉬운 말 한 사람 하루 10회 초과 | "잠시 후 다시" · 쉬운 말은 "자정 지나면 다시" |
| `AI_QUOTA_EXCEEDED` | 429 | 쉬운 말 서비스 전체 하루 한도 초과 · Gemini 한도 초과 · GPT(카톡 추출 · 특약 대조) 서비스 전체 하루 상한 초과 | "오늘은 다 찼어요. 내일 다시" |
| `EXTERNAL_API_FAILED` | 502 | 공공 API 장애 | "기관 서버가 응답하지 않아요" + 링크 |
| `EXTERNAL_API_TIMEOUT` | 504 | 5초(LLM 20초) 초과 | 위와 같음 |
| `LLM_FAILED` | 502 | LLM 오류 | "다시 시도해 주세요" |
| `INTERNAL_ERROR` | 500 | 그 밖 | |
| job `REGISTRY_NOT_REGISTRY` | — | 등기부가 아닌 PDF | |
| job `REGISTRY_NO_TEXT` | — | 스캔 이미지 PDF | "인터넷등기소에서 열람한 PDF를 올려 주세요" |
| job `REGISTRY_PARSE_FAILED` | — | 읽기 실패 | 원본 직접 확인 안내 |
| job `EXTRACTION_FAILED` · `CLAUSE_CHECK_FAILED` | — | LLM 실패 | 다시 시도 |

명단 장애(`UNAVAILABLE`)·공시가격 없음(`NOT_FOUND`)·일정 못 찾음(`isEmpty`)은 **에러가 아니라 200 응답의 상태값**이다. 화면에서 다른 상태로 그린다.

---

## 12. 개발 순서 · 아직 안 정한 것

**순서**
1. 석태: 공통 뼈대 PR(`common/` 에러·job·Clock·주소, 프론트 라우터·AppShell·공용 컴포넌트·`api.ts`·`types/api.ts`·mocks) → 머지 전까지 동규형은 `src/features/before|after|easy|me|onboarding/`와 `registry/` `landlord/` `price/` `easy/` 안에서만
2. 각자 외부 API 실제 호출(curl)로 [미확정] 필드 확정 → 이 문서 수정 PR
3. 화면은 mocks로 먼저, 백엔드 붙이면 mocks 끄기

**미확정 (확정되면 이 표에서 지운다)**

| 항목 | 누가 | 언제까지 |
| --- | --- | --- |
| HUG 호출 횟수 제한 확인 (요청마다 호출하므로) | 동규 | 시연 전 |
| 변환표에 없는 옛 코드 2개(`4146136021`, `4146136022`, 169행) 확인 | 동규 | V6 구현 중 |
| 건축HUB가 옛·새 법정동코드 중 무엇을 받는지 확인 | 석태 | 건축물대장 구현 전 |
| 국세청·건축HUB 응답 필드 | 석태 | 11/1 |
| 표준계약서 특약 원문 JSON | 석태 | 11/5 |

## 변경 이력

| 날짜 | 버전 | 내용 |
| --- | --- | --- |
| 2026-10-29 | v1.0 | 첫 작성 (10/28 회의 + 동규형 계약 전·후 시안·API 자료 반영) |
| 2026-10-30 | v1.0.1 | 4-2 예시를 지번 기준으로 바로잡음(이문로 107 → 이문동 270), 9장 `ANTHROPIC_MODEL` 추가 |
| 2026-10-30 | v1.0.2 | 동규형 리뷰 반영: 오피스텔 공시가격은 공개 파일 DB 적재로 조회, HUG 보증 한도(`hugLimit`·126%) 삭제 |
| 2026-10-30 | v1.0.3 | 입력 검증 실패 표시를 "빨간 테두리" → 신호색 없는 테두리 강조 + 안내 문구로 (디자인시스템.md 1장과 맞춤) |
| 2026-10-31 | v1.0.4 | 실제 호출 결과 반영. 8-9 확정: `jibun` → `jibunAddress`, `dong` 선택, 브이월드·실거래 호출 규칙 추가. 8-8 확정: HUG 요청·오류 형식, `baseDate`·`isCorporation`·`region`·이름 비교 규칙, HUG 일반 유형이라 Redis 캐시 삭제 → 요청마다 호출. 3장 `dong`을 숫자가 아닌 값도 허용으로 변경 |
| 2026-11-01 | v1.0.5 | 오피스텔을 국세청 기준시가로 구분하고 파일 구조에 맞게 V6 테이블·조회 규칙 확정(`officialPriceType`, `AMBIGUOUS`, `candidates`, `buildingName`, `unitId`). 2026년 법정동코드 변경 대응(4-2, 변환표 `adm_code_map.csv`, 브이월드 옛 코드 병행 호출). 홈택스 표본 4건 대조 완료, 기준시가 단수 처리 없음으로 확정 |
| 2026-11-01 | v1.0.6 | 계약 전 할 일을 5개로 변경: 3번 `RENT_CONVERSION`(전월세 전환율 확인) 추가, 명단 4번·세금 5번. "적정 월세" 표현 금지 유지 |
| 2026-11-02 | v1.0.7 | 등기부 PDF를 Object Storage에 보관하지 않고 분석 직후 폐기하도록 확정(2-5, 8-7). 7일 파기 배치 없음 |
| 2026-11-03 | v1.0.8 | 실제 등기부 PDF 4개 시험 결과로 8-7 파싱 규칙 확정: 값별 읽는 곳(요약만으로는 부족), 취소선·말소 등기·신탁 말소, 변경·부기, 워터마크, 표 행 묶기, 요약 없는 PDF·발급본 처리. `restriction.items[].section`·`registry_entry.section` 추가. 요약·본문이 다르면 실패 대신 합집합 + `NEEDS_CHECK`. 등기부 확인 3회 확정(`BEFORE_BALANCE`·`REGISTRY_BEFORE_BALANCE` 추가, 계약 후 1번째·마감일 잔금일). 12장 샘플 확인 행 삭제 |
| 2026-11-03 | v1.0.9 | 8-7 응답에 `isSourceMismatch`(근저당·압류)와 `maxClaimAmount` null 추가. 100쪽 초과는 `REGISTRY_NOT_REGISTRY`, 열람 암호 PDF는 `REGISTRY_PARSE_FAILED` |
| 2026-11-03 | v1.0.10 | 8-3 PATCH 받는 키 7개·키 소유 정리(일정 날짜는 수동 일정 PUT, 신고일은 할 일 완료), PATCH는 revision 안 올림, `leaseEndDate` 검증을 계약일까지, 전세면 월세 null, 주소 `pnu` null·`ho` 오피스텔 허용. 6장 `contract`를 V3(`address` jsonb·`revision`)에 맞춤. 8-5 확인 저장 키 규칙. 세부는 내계약 부록 |
| 2026-11-04 | v1.0.11 | 계약 전·후 타임라인 5-1 기한 표(`entry`·`base` 기준일, 날짜 없으면 `dueDate: null`), 전입·체류지 변경신고 `effectiveAt`(신고 다음 날 0시, 실제 신고일 있을 때만), 적용 대상(`isApplicable`·`totalCount`), 8-4 `phase` BEFORE·AFTER·생략 허용, 비로그인 `foreigner`. 세부·법정 기한 근거는 법정기한 부록 |
| 2026-11-04 | v1.0.12 | 웹 푸시: V4·V7~V11 마이그레이션 번호 정리, V10 `push_subscription`·`notification_delivery`(중복 방지), `GET /push/public-key`, 시연 `PUT /demo/clock`·`POST /demo/notify-now`(`X-Demo-Token`), 9장 `DEMO_ADMIN_TOKEN`·`WEBPUSH_*`. 세부는 알림 부록 |
| 2026-11-04 | v1.0.13 | 8-9 브이월드 결과 판정: HTTP 상태가 아니라 `resultCode` 값으로 본다(정상도 빈 문자열 `""`), 값이 있으면 `UNAVAILABLE`, 그 밖의 모양도 `UNAVAILABLE` |
| 2026-11-04 | v1.0.14 | 계약 전 주소 저장을 할 일 순서(등기부 1번 · 공시가 2번)에 맞게 정리: 주소를 먼저 받은 화면이 저장하고 다른 화면은 미리 채움(8-3), 저장이 실패해도 확인은 진행, 주소를 바꾸면 다시 확인 안내, 등기부 화면 주소 저장 명시(8-7) |
| 2026-11-04 | v1.0.15 | 6장 `timeline_event` 줄을 V4와 맞춤(`client_key` · `kind` · `sort_order` · `UNIQUE(user_id, client_key)`, 없는 `created_at` 삭제) |
| 2026-11-05 | v1.0.16 | 구글 로그인 추가(`/auth/google/*`, `loginError=GOOGLE_FAILED`, V11 `users.google_sub`, 9장 `GOOGLE_*`). 메일 링크 방식은 쓰지 않는다. 세부는 구글로그인 부록 |
| 2026-11-05 | v1.0.17 | 등기부 저장(V5): 6장 `registry_check`에 `owner_name_hashes`(공동 소유) · `owner_name_match` · 요약/본문 불일치 2개 컬럼 추가, `registry_entry.sort_order`. 8-7 잔금 전 · 전입 다음 날 비로그인 `401`, 로그인 시 저장 후 `resultId`, `base`는 같은 집(고유번호 해시 `property_key_hash`)의 계약 전 결과만 · 없을 때 규칙, 접수번호 못 읽은 근저당은 확인 필요, `isStale`은 올린 날 기준, `isOwnerChanged` 판단 순서(접수번호 빈 목록 = 모름), 결과 조회 `404` · `no-store` |
| 2026-11-06 | v1.0.18 | 8-7 `POST /registry-checks/owner-match` 세부: 비교 기준은 소유자 이름을 읽은 가장 최근 결과(목적 무관), 비로그인 `401`, `name` 검증(`REQUIRED` · `TOO_LONG` 100자), `NO_REGISTRY`면 `registryCheckId` · `issuedAt` null, `no-store` |
| 2026-11-07 | v1.0.19 | 잔금 전 등기부 확인 `REGISTRY_BEFORE_BALANCE`를 계약 후 1번으로 추가(AFTER 6개·적용 대상 5개), 잔금일 기한·계약 중 잔금 줄 연결 명시. 등기부 할 일 3개 모두 결과 화면에서 사용자가 완료하며 자동 DONE 처리하지 않음. 새 제약 마이그레이션 번호는 구현 시 최신 main 다음으로 확정 |
| 2026-11-07 | v1.0.20 | 계약 중 2번 예금주 이름 대조에 기존 owner-match API 재사용 명시. 원문 이름의 브라우저 비교 대신 서버 해시 대조, 은행 조회/대리권 판정과 구분, 분기 변경 시 초안 폐기와 명시적 완료 저장. v1.0.19는 잔금 전 할 일 명세 PR #140에서 사용 |
| 2026-11-07 | v1.0.21 | 계약 중 4번 계약서 임대인 이름의 기존 owner-match API 재사용·비교 출처·같은 집 원본 확인·명시적 완료 조건 보정(요청/응답/DB 변경 없음) |
| 2026-11-11 | v1.0.23 | 오피스텔 기준시가 V6 → V13(6장, V12는 #170). 8-9: 층을 뺀 호 재조회, 적재 전 `UNAVAILABLE`, 고른 `unitId` 범위, `candidates` 필드 형식. 적재 명령은 부록 [오피스텔_기준시가_적재.md](오피스텔_기준시가_적재.md). v1.0.21은 #177 |
| 2026-11-08 | v1.0.22 | 8-1 `PATCH /me` 검증 규칙(닉네임 글자 수 · 제어 문자, `null` = `REQUIRED`, 틀린 칸 모아 400, 모르는 키 무시), `onboardedAt`은 언어 · 외국인 여부가 처음 들어올 때 한 번 기록. `DELETE /me` 순서와 이미 탈퇴한 세션 `401` |
| 2026-11-11 | v1.0.24 | 8-5 첫 GPT 연결 범위(계약금 · 잔금 · 중개보수 날짜 + 계약금 시각, 확인 후 기존 `PUT /schedule/manual` 저장)를 GPT 일정 추출 부록으로 연결. 2-5 마스킹에 카톡 참여자(말풍선 · 대화 내보내기 · CSV) `[참여자]` 추가. 9장 LLM 행을 OpenAI GPT(`OPENAI_API_KEY` · `OPENAI_MODEL`)로 변경 |
| 2026-11-11 | v1.0.25 | 8-6 표준 특약 응답에 `sourceUrl`(공식 출처 HTTPS URL) 추가, `source`를 표준계약서 개정일 · 쪽까지 구체화. 첫 범위 · 전사 기준은 표준 특약 목록 부록으로 연결 |
| 2026-11-11 | v1.0.26 | 8-6 `POST /clause-checks` 결과를 세 특약 상태(`INCLUDED` · `MISSING` · `UNCLEAR`)로 고정하고 `requestMessage`는 빠진 항목 공식 원문만 서버가 조합(UNCLEAR가 있거나 빠진 게 없으면 빈 문자열). 10장 `TEXT_TOO_LONG`에 특약 3,000자 추가. 세부는 GPT 특약 대조 부록 |
| 2026-11-12 | v1.0.27 | 8-4 등기부 할 일 완료 규칙을 실제 화면(#192 · #200)에 맞춤. 결과 저장만으로 `DONE`이 되지 않는 것은 그대로. 계약 전 1번은 다음 버튼에서 저장, 잔금 전 · 전입 다음 날은 문제없으면 자동 저장 · 새 대출이 있으면 확인 버튼 · 예전 등기부면 다시 올리기 · 자동 저장 실패면 다시 저장 버튼. v1.0.19의 "자동 DONE 처리하지 않음"을 이것으로 바꾼다. v1.0.25는 #83, v1.0.26은 #89 |
| 2026-11-13 | v1.0.28 | 8-4 계약 전 3번 `RENT_CONVERSION` 화면 규칙(브라우저 계산 · 저장 없음, 법정 전환율 = min(10%, 기준금리 + 2%p), 새 계약 법적 효력 없음 표기). 12장 결정 대기에서 뺌. v1.0.25~27은 #83 · #89 · #209 |
| 2026-11-14 | v1.0.29 | 8-10 쉬운 말: AI를 Google Gemini로(쉬운 말만), **로그인 필요**로 바꿈(2-2), 한 사람 하루 10회 · 서비스 전체 하루 한도와 `AI_QUOTA_EXCEEDED`(2-6 · 11장), 요청 `language` · 응답 `remainingToday` · `GET /easy-texts/usage` 추가, 9장 `GEMINI_*` · `EASY_DAILY_*`. v1.0.28은 #211 |
| 2026-11-14 | v1.0.30 | 법제처 현행 조문으로 전입·체류지 변경·임대차 신고 기한, 신고 금액·지역, 익일 대항력을 대조하고 12장 미확정 항목을 해소. [법정기한 부록](법정기한_타임라인_API.md)에 시행일·구현/테스트 대조 기록 추가. v1.0.29는 #213 |
| 2026-11-15 | v1.0.31 | 2-6 GPT(카톡 추출 · 특약 대조) 서비스 전체 하루 상한 `LLM_DAILY_TOTAL`(기본 300) → `429 AI_QUOTA_EXCEEDED`, 11장 `AI_QUOTA_EXCEEDED` 설명, 9장 LLM 행에 환경변수 추가. 계정 여러 개로 호출해 비용이 늘어나는 것을 막는다 |


## 수동 일정 편집 부록

네 날짜·시각·추가 일정의 원자적 저장과 revision 충돌 처리는 [수동일정_API.md](수동일정_API.md)를 따른다. 기존 8-3/8-4의 부분 PATCH 및 전체 타임라인과 구분한다. 신규 오류 `SCHEDULE_CHANGED`는 HTTP409다.
