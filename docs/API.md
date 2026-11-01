# 안심집 API 명세서 v1.0

---

## 0. 먼저 읽기 — 화면 시안과 달라진 점

| 화면                  | 시안                            | 이 명세서                                                            | 이유                                                                          |
| --------------------- | ------------------------------- | -------------------------------------------------------------------- | ----------------------------------------------------------------------------- |
| 계약 전 목록          | 5개(전월세 전환율 포함)         | **4개**. 전월세 전환율 화면 제외, 기획서엔 "추후 확장"               | 법정 전환율은 기존 계약을 바꿀 때만 적용. 신규 계약 "적정 월세"로 쓰면 오안내 |
| 공시가격 결과         | 실거래 평균가                   | **평균가 삭제**, 같은 건물 거래 목록만                               | 가격 추정 금지 규칙                                                           |
| 공시가격 결과         | 보증금 비율 없음                | **`depositRatio`(보증금 ÷ 공시가격 %) 맨 위에 추가**                 | 화면 제목이 묻는 값                                                           |
| 공시가격 · 오피스텔   | 공시가격 표시                   | 오피스텔은 **공개 파일을 DB에 적재**해서 조회                        | 오피스텔 공시가격은 API가 없고 파일로만 공개(매년 1월 1일 갱신)               |
| 주소 입력 (전 화면)   | 카카오 지도 검색                | **도로명주소 API 하나로 통일** (`GET /addresses`)                    | 주소 필드가 갈라지지 않게. 키 승인 완료                                       |
| 명단 조회 결과        | 미반환 채무액 표시              | **채무액 칸 삭제**. 같은 이름 여러 명이면 목록                       | HUG 응답에 채무액 필드 없음                                                   |
| 등기부 입력           | 상세주소 직접 입력/검색 두 버전 | 주소 검색 + 동·호 입력 하나로. 이미 넣은 주소가 있으면 채워서 보여줌 | —                                                                             |
| 등기부 결과 · 계약 전 | "새로 생긴 근저당", 비교 기준   | 계약 전(첫 업로드)은 **"기록된 것"만**. "새로"는 전입 다음 날에만    | 첫 업로드엔 비교 대상이 없음                                                  |
| 등기부 결과 버튼      | 중개사 문구 만들기              | **프론트 고정 문구 템플릿**(API 없음)                                | —                                                                             |
| 상세 상단 번호        | 2/5, 4/6, 5/5 뒤섞임            | **목록 순서로 자동 계산**                                            | —                                                                             |
| 내 정보               | 이름                            | **닉네임**(카카오에서 받음, 수정 가능)                               | 실명 불필요                                                                   |

---

## 1. 담당과 패키지

| 패키지 (`kr.ansimzip.*`) | 내용                                                                 | 담당 |
| ------------------------ | -------------------------------------------------------------------- | ---- |
| `auth/`                  | 카카오 로그인 · 로그아웃 · `GET /me` · users 테이블                  | 석태 |
| `user/`                  | `PATCH /me` · `DELETE /me` (내 정보 · 탈퇴)                          | 동규 |
| `contract/`              | 내 계약(주소·금액·날짜)                                              | 석태 |
| `timeline/`              | 계약 전·중·후 할 일, 내 일정, D-Day, 완료 상태, 카톡 일정 추출, 알림 | 석태 |
| `check/`                 | 계약 중 외부 조회: 사업자 상태(국세청), 건축물대장(건축HUB)          | 석태 |
| `clause/`                | 표준 특약 대조                                                       | 석태 |
| `registry/`              | 등기부 PDF 분석 · 비교 · 소유자 이름 대조                            | 동규 |
| `landlord/`              | HUG 상습 채무불이행자 명단 조회                                      | 동규 |
| `price/`                 | 공시가격 · 실거래가 · 보증금 비율                                    | 동규 |
| `easy/`                  | 쉬운 말 (해석 · 치환)                                                | 동규 |
| `common/`                | 에러 형식, `Clock`, 작업(job), 주소 검색, LLM 클라이언트, 마스킹     | 석태 |

- 다른 사람 패키지의 코드는 **호출만** 하고 고치지 않는다. 필요하면 상대에게 요청.
- 공통(`common/`)은 석태가 첫 PR(뼈대)로 올린다. 동규형은 그 위에서 시작.

---

## 2. 공통 규칙 [확정]

### 2-1. 기본

| 항목      | 규칙                                                                                                                        |
| --------- | --------------------------------------------------------------------------------------------------------------------------- |
| 경로      | `/api/v1/` + 복수형 명사, kebab-case. 예 `/registry-checks`, `/easy-texts`                                                  |
| 형식      | 요청·응답 `application/json; charset=UTF-8`. 파일만 `multipart/form-data`                                                   |
| JSON 키   | camelCase. 불리언은 `is`·`has` 접두 (`isForeigner`, `hasAddress`). 단 enum으로 충분하면 enum                                |
| ID        | 숫자 `Long`. 작업 ID(`jobId`)만 문자열 UUID                                                                                 |
| 날짜      | `"2026-11-06"` (LocalDate)                                                                                                  |
| 시각      | `"2026-11-06T09:30:00+09:00"` (OffsetDateTime, Asia/Seoul)                                                                  |
| 시각만    | `"09:30"` (LocalTime)                                                                                                       |
| 금액      | **원 단위 정수(Long)**. 화면 "만 원" ↔ 원 변환은 프론트 `src/lib/money.ts`의 `toWon` · `toManwon`에서만                     |
| 면적      | ㎡, 소수 둘째 자리까지 숫자. 평 → ㎡ 변환(× 3.3058)은 프론트에서                                                            |
| 비율      | % 숫자, 소수 첫째 자리. 예 `87.0`                                                                                           |
| enum      | `UPPER_SNAKE` 문자열. **화면 글자는 프론트 i18n이 고른다**(서버는 한국어 문구를 보내지 않음. 예외: 쉬운 말 결과, 외부 원문) |
| 빈 값     | 키는 항상 보내고 값은 `null`. 빈 목록은 `[]`                                                                                |
| 성공      | 리소스를 그대로 반환(감싸는 `data` 없음). 목록은 배열 또는 `{ totalCount, items }`(페이지가 있을 때만)                      |
| 생성      | `201` + 생성된 리소스 · 삭제 `204` · 비동기 접수 `202`                                                                      |
| 오늘 날짜 | 서버 `Clock` 빈 기준. 프론트는 D-Day를 **계산하지 않고** 서버 값(`today`, `dDay`)을 쓴다 (시연 때 날짜 조작)                |
| 타임아웃  | 외부 API 호출 5초, LLM 20초                                                                                                 |

### 2-2. 로그인 (세션 쿠키)

- 카카오 로그인만. 서버 세션(Spring Session + Redis), 쿠키 이름 `SESSION`, httpOnly · Secure · SameSite=Lax, 30일.
- 프론트는 토큰을 다루지 않는다. `fetch`에 `credentials: "include"` 불필요(같은 도메인).
- 로그인이 필요한 API에 로그인 없이 오면 `401` + `code: "AUTH_REQUIRED"` → 프론트가 **로그인 바텀시트**를 띄운다.
- 로그인 없이 되는 것: 할 일 목록(템플릿), 주소 검색, 공시가격, 명단 조회, 쉬운 말, 계약 전 등기부 분석(결과만 보고 저장 안 함), 사업자 상태, 건축물대장.
- 로그인이 필요한 것: 내 계약·일정 저장, 완료 상태 저장, 카톡 일정 추출, 전입 다음 날 등기부(비교하려면 이전 결과가 저장돼 있어야 함), 표준 특약 대조, 알림.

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

| 필드       | 값                                                                         |
| ---------- | -------------------------------------------------------------------------- |
| `type`     | `REGISTRY_CHECK` · `SCHEDULE_EXTRACTION` · `CLAUSE_CHECK`                  |
| `status`   | `PENDING` · `RUNNING` · `DONE` · `FAILED`                                  |
| `steps`    | 등기부만 4단계(로딩 화면 체크리스트). 나머지는 `[]`                        |
| `resultId` | 저장되는 결과면 그 ID (등기부 `registryCheckId`)                           |
| `result`   | 저장 안 되는 결과면 결과 본문 (카톡 추출 후보, 특약 대조, 비로그인 등기부) |
| `error`    | `FAILED`일 때 `{ "code": "REGISTRY_PARSE_FAILED" }`                        |

- 작업은 Redis에 30분 보관 후 삭제. 지난 jobId → `404 JOB_NOT_FOUND`.
- 로그인 사용자의 작업은 본인만 조회. 비로그인 작업은 jobId를 아는 사람만(UUID).

### 2-5. 개인정보 [확정]

- LLM으로 가는 모든 글은 `common/privacy/Masker`를 거친다: 전화번호 → `[전화]`, 이메일 → `[이메일]`, 주민번호 → `[주민번호]`, 계좌번호 → `[계좌]`. 사람 이름은 "○○님/씨" 패턴만 `[이름]`.
- **저장하지 않는 것**: 카톡 원문, 쉬운 말 입력·결과, 등기부 PDF(분석 직후 삭제), 등기부의 이름·주소, 명단 조회한 이름, 송금 통장 예금주.
- 등기부 소유자 이름은 HMAC-SHA256(서버 비밀키 `NAME_HASH_SECRET`)으로만 저장해서 계약 중 1번 대조에 쓴다.
- 로그에 요청 본문을 남기지 않는다(이름·주소가 섞임).

### 2-6. 호출 횟수 제한

LLM을 쓰는 API(쉬운 말, 카톡 추출, 특약 대조)는 사용자(비로그인은 IP)당 **시간당 30회**. 넘으면 `429 RATE_LIMITED`.

---

## 3. 이름 사전 [확정]

Java 필드 · JSON 키 · TS 타입 · DB 컬럼(snake_case로)이 모두 이 이름을 쓴다.

| 한글                                                | 코드                                                                           | 비고                                                                                                                                |
| --------------------------------------------------- | ------------------------------------------------------------------------------ | ----------------------------------------------------------------------------------------------------------------------------------- |
| 계약 / 집주인 / 중개사 / 대리인                     | `contract` / `landlord` / `agent` / `proxy`                                    | `broker`·`owner`(집주인 뜻으로) 쓰지 않기                                                                                           |
| 등기부상 소유자                                     | `owner`                                                                        | 등기부 맥락에서만                                                                                                                   |
| 계약 단계                                           | `phase`: `BEFORE` `DURING` `AFTER`                                             |                                                                                                                                     |
| 집 유형                                             | `houseType`: `VILLA`(연립·다세대) `OFFICETEL` `APARTMENT` `HOUSE`(단독·다가구) |                                                                                                                                     |
| 계약 형태                                           | `leaseType`: `JEONSE` `MONTHLY`                                                | 반전세 = `MONTHLY`                                                                                                                  |
| 보증금 / 월세                                       | `deposit` / `monthlyRent`                                                      | 원                                                                                                                                  |
| 계약일                                              | `contractDate`                                                                 |                                                                                                                                     |
| 계약금 낸 날 / 중도금 / 잔금일                      | `downPaymentDate` / `interimPaymentDate` / `balanceDate`                       |                                                                                                                                     |
| 이사일(입주)                                        | `moveInDate`                                                                   | 비어 있으면 잔금일로 계산                                                                                                           |
| 전입신고 한 날                                      | `moveInReportDate`                                                             | 실제로 한 날                                                                                                                        |
| 중개보수 내는 날                                    | `brokerFeeDate`                                                                |                                                                                                                                     |
| 계약 끝나는 날                                      | `leaseEndDate`                                                                 |                                                                                                                                     |
| 확정일자 / 임대차 신고 / 체류지 변경신고 / 반환보증 | `fixedDate` / `leaseReport` / `residenceChangeReport` / `depositGuarantee`     |                                                                                                                                     |
| 외국인 / 언어                                       | `isForeigner` / `language`: `ko` `en` `zh` `vi` `ja`                           | 온보딩 화면 4개 언어 + 한국어                                                                                                       |
| 닉네임                                              | `nickname`                                                                     | 실명 아님                                                                                                                           |
| 도로명주소 / 지번주소                               | `roadAddress` / `jibunAddress`                                                 |                                                                                                                                     |
| 동 / 호                                             | `dong` / `ho`                                                                  | `dong`은 문자열이고 숫자가 아닌 값도 허용(`"101"`, `"가"`, `"B"`). `ho`는 숫자만 문자열로(`"1204"`). "동"·"호" 글자는 프론트가 붙임 |
| 행정코드 · 필지번호                                 | `admCd`(10자리) · `pnu`(19자리)                                                | 4-2                                                                                                                                 |
| 공시가격 / 보증금 비율                              | `officialPrice` / `depositRatio`                                               |                                                                                                                                     |
| 실거래                                              | `trade`                                                                        | 매매 실거래                                                                                                                         |
| 등기부 확인 1회                                     | `registryCheck`                                                                |                                                                                                                                     |
| 열람 일시                                           | `issuedAt`                                                                     | 등기부를 뗀 시각                                                                                                                    |
| 근저당 / 채권최고액                                 | `mortgage` / `maxClaimAmount`                                                  |                                                                                                                                     |
| 압류 / 가압류 / 경매개시결정 / 임차권등기           | `SEIZURE` / `PROVISIONAL_SEIZURE` / `AUCTION` / `LEASEHOLD_REGISTRATION`       | `restriction.type`                                                                                                                  |
| 접수일 / 접수번호                                   | `receiptDate` / `receiptNo`                                                    | 등기 비교의 기준                                                                                                                    |
| 신탁                                                | `trust`                                                                        |                                                                                                                                     |
| 처리 중인 등기신청                                  | `pendingApplication`                                                           |                                                                                                                                     |
| 상습 채무불이행자 명단                              | `defaulter`                                                                    | "악성 임대인"은 코드에 쓰지 않기                                                                                                    |
| 표준 특약                                           | `standardClause`                                                               |                                                                                                                                     |
| 할 일 / 내 일정                                     | `task` / `event`                                                               |                                                                                                                                     |

---

## 4. 공통 값

### 4-1. 상태 enum

| 이름                   | 값                                                                                                                                | 화면                                                                                               |
| ---------------------- | --------------------------------------------------------------------------------------------------------------------------------- | -------------------------------------------------------------------------------------------------- |
| `checkResult`          | `NO_ISSUE` · `NEEDS_CHECK` · `VIOLATION`                                                                                          | 특이사항 없음(회색) · 확인 필요(노랑 amber) · 특약 위반(코랄). **`SAFE`·`DANGER`는 만들지 않는다** |
| `taskStatus`           | `TODO` · `DONE` · `SKIPPED`                                                                                                       | 회색 동그라미 · 라임 체크 · 회색 점선(나중에 할게요)                                               |
| `eventSource`          | `CONTRACT` · `USER` · `EXTRACTED`                                                                                                 | 계약 날짜에서 · 직접 추가 · 카톡에서 (셋 다 타임라인 왼쪽 핑크)                                    |
| `eventType`            | `CONTRACT` · `DOWN_PAYMENT` · `INTERIM_PAYMENT` · `BALANCE` · `MOVE_IN` · `MOVE_IN_REPORT` · `BROKER_FEE` · `LEASE_END` · `OTHER` | `OTHER`만 사용자가 제목을 씀                                                                       |
| `registryCheckPurpose` | `BEFORE_CONTRACT` · `AFTER_MOVE_IN`                                                                                               | 계약 전 · 전입 다음 날 (2회)                                                                       |
| `defaulterMatch`       | `MATCHED` · `NOT_MATCHED` · `UNAVAILABLE`                                                                                         | 명단 API 장애를 "없음"으로 보여주면 안 됨                                                          |
| `ownerNameMatch`       | `MATCHED` · `NOT_MATCHED` · `NOT_PROVIDED` · `NO_REGISTRY`                                                                        | 이름 안 넣음 · 등기부 없음                                                                         |
| `flagCode`             | `LEGAL_DEADLINE_EXCEEDED` · `DATE_ORDER` · `PAST_DATE`                                                                            | 노란 "확인 필요"의 이유                                                                            |

### 4-2. 주소 키 (공시가·실거래·건축물대장·등기부 공통)

도로명주소 API 결과에서 서버가 만든다. 프론트는 받은 그대로 다시 보낸다.

| 키                       | 만드는 법                                                                                | 예                    |
| ------------------------ | ---------------------------------------------------------------------------------------- | --------------------- |
| `admCd`                  | 도로명주소 `admCd`                                                                       | `1123011000`          |
| `sigunguCd` / `bjdongCd` | `admCd` 앞 5 / 뒤 5                                                                      | `11230` / `11000`     |
| `mainNo` / `subNo`       | `lnbrMnnm` / `lnbrSlno` (**지번** 본번·부번, 문자열). 도로명 건물번호(`buldMnnm`)가 아님 | `"270"` / `"0"`       |
| `isMountain`             | `mtYn == "1"`                                                                            | `false`               |
| `pnu`                    | `admCd` + (산 `2` / 일반 `1`) + 본번 4자리 + 부번 4자리                                  | `1123011000102700000` |
| `lawdCd` (실거래 요청용) | `admCd` 앞 5                                                                             | `11230`               |

---

## 5. 할 일 코드 (`taskCode`) [확정]

제목·설명은 프론트 i18n 키 `task.<taskCode>.title` / `.desc`. 순서는 서버가 `order`로 보낸다. 상세 화면 상단 "계약 후 · 3/5"의 숫자는 `order` / 단계별 개수.

| phase  | order | taskCode                   | 화면 이름                       | 담당 | 상세에서 쓰는 API                   |
| ------ | ----- | -------------------------- | ------------------------------- | ---- | ----------------------------------- |
| BEFORE | 1     | `REGISTRY_BEFORE_CONTRACT` | 등기부 올려서 주소·빚 확인      | 동규 | `POST /registry-checks`             |
| BEFORE | 2     | `DEPOSIT_RATIO`            | 보증금이 공시가격의 몇 %인지    | 동규 | `GET /housing-prices`               |
| BEFORE | 3     | `DEFAULTER_LIST`           | 집주인 이름 공개 명단 조회      | 동규 | `GET /defaulters`                   |
| BEFORE | 4     | `LANDLORD_TAX`             | 집주인 밀린 세금 확인           | 동규 | 없음(안내 + 링크)                   |
| DURING | 1     | `LANDLORD_IDENTITY`        | 집주인 본인 확인                | 석태 | `POST /registry-checks/owner-match` |
| DURING | 2     | `PROXY_CHECK`              | 대리인 위임 확인                | 석태 | 없음(예금주 비교는 브라우저에서)    |
| DURING | 3     | `AGENT_LICENSE`            | 중개사 등록·영업 확인           | 석태 | `POST /business-status`             |
| DURING | 4     | `CONTRACT_LEDGER_MATCH`    | 계약서·건축물대장 대조          | 석태 | `GET /building-ledgers`             |
| DURING | 5     | `STANDARD_CLAUSE`          | 표준 특약 대조                  | 석태 | `POST /clause-checks`               |
| AFTER  | 1     | `MOVE_IN_REPORT`           | 잔금 송금 후 전입신고           | 동규 | 없음(링크)                          |
| AFTER  | 2     | `LEASE_REPORT`             | 주택 임대차 신고(확정일자 자동) | 동규 | 없음(링크)                          |
| AFTER  | 3     | `REGISTRY_AFTER_MOVE_IN`   | 전입 다음 날 등기부 확인        | 동규 | `POST /registry-checks`             |
| AFTER  | 4     | `DEPOSIT_GUARANTEE`        | 반환보증 가입                   | 동규 | 없음(링크)                          |
| AFTER  | 5     | `RESIDENCE_CHANGE_REPORT`  | 체류지 변경신고 (외국인만)      | 동규 | 없음(링크)                          |

- AFTER는 동규형 시안대로 5개. 내국인이면 `RESIDENCE_CHANGE_REPORT`는 `isApplicable: false`(목록 표시 방식은 동규형이 정함), 외국인이면 `MOVE_IN_REPORT`가 `isApplicable: false`.

### 5-1. 할 일 날짜 규칙 (서버 `timeline/` 계산)

| taskCode                  | `dueDate` (하라고 띄울 날)                  | `deadline` (법정 기한, 화면 보조 문구)                       | 필요한 값                     |
| ------------------------- | ------------------------------------------- | ------------------------------------------------------------ | ----------------------------- |
| BEFORE 4개                | `contractDate`                              | 없음                                                         | `contractDate`                |
| DURING 5개                | `contractDate`                              | 없음                                                         | `contractDate`                |
| `MOVE_IN_REPORT`          | `balanceDate`                               | `moveInDate` + 14일                                          | `balanceDate`, `moveInDate`   |
| `LEASE_REPORT`            | `balanceDate`                               | `contractDate` + 30일                                        | `contractDate`, `balanceDate` |
| `REGISTRY_AFTER_MOVE_IN`  | (`moveInReportDate` ?? `balanceDate`) + 1일 | 없음                                                         |                               |
| `DEPOSIT_GUARANTEE`       | (`moveInReportDate` ?? `balanceDate`) + 1일 | 계약기간 절반 지나기 전 (`contractDate`~`leaseEndDate` 중간) | `leaseEndDate`                |
| `RESIDENCE_CHANGE_REPORT` | `balanceDate`                               | `moveInDate` + 15일                                          | `moveInDate`                  |

- 필요한 날짜가 없으면 `dueDate: null` → 화면 "날짜 미정".
- `MOVE_IN_REPORT`·`RESIDENCE_CHANGE_REPORT`에는 `effectiveAt`(신고한 다음 날 0시, 예 `"2026-11-07T00:00:00+09:00"`)을 같이 보낸다. **"효력은 다음 날 0시부터" 안내가 이 서비스의 핵심이라 반드시 표시.**
- 법정 기한 일수는 구현 전 법령 원문 한 번 확인(석태). `LEASE_REPORT`는 보증금 6천만 원 초과 또는 월세 30만 원 초과일 때만 대상 → 아니면 `status: SKIPPED`, `isApplicable: false`.
- **D-Day 단위 테스트 필수**(익일 0시 케이스 포함, CLAUDE.md 규칙).

---

## 6. DB 테이블 · 마이그레이션 번호 [확정]

| 번호 | 테이블                                     | 담당 | 비고                                                       |
| ---- | ------------------------------------------ | ---- | ---------------------------------------------------------- |
| V2   | `users`                                    | 석태 |                                                            |
| V3   | `contract`                                 | 석태 | 사용자당 1건(시연 범위)                                    |
| V4   | `timeline_event`, `task_status`            | 석태 |                                                            |
| V5   | `registry_check`, `registry_entry`         | 동규 | 원본·실명 없음                                             |
| V6   | `officetel_price` (오피스텔 공시가격 적재) | 동규 | 매년 1월 1일 파일 갱신                                     |
| V7   | `push_subscription`                        | 석태 |                                                            |
| V8~  | 단톡방에 선언 후                           |      | 머지 순서와 번호가 어긋나면 늦게 머지하는 쪽이 번호 올리기 |

```
users            id, kakao_id(unique), nickname, is_foreigner, language, notification_enabled,
                 onboarded_at, created_at, updated_at
contract         id, user_id(unique, FK), house_type, lease_type, deposit, monthly_rent,
                 road_address, jibun_address, dong, ho, adm_cd, pnu,
                 contract_date, down_payment_date, interim_payment_date, balance_date,
                 move_in_date, move_in_report_date, broker_fee_date, lease_end_date,
                 created_at, updated_at
timeline_event   id, user_id, event_type(OTHER만), title, date, time, source(USER|EXTRACTED), created_at
task_status      user_id, task_code, status, updated_at        PK(user_id, task_code)
registry_check   id, user_id, purpose, issued_at, pending_application, has_trust,
                 owner_name_hash, owner_transfer_receipt_nos(text[]),
                 mortgage_count, max_claim_total, address_matched, created_at
registry_entry   id, registry_check_id, kind(MORTGAGE|SEIZURE|PROVISIONAL_SEIZURE|AUCTION|LEASEHOLD_REGISTRATION),
                 rank_no, receipt_date, receipt_no, max_claim_amount(근저당만)
push_subscription id, user_id, endpoint, p256dh, auth, created_at
```

- 사용자를 지우면(`DELETE /me`) 위 행을 전부 지운다(FK `on delete cascade`).
- 금액 컬럼은 `bigint`, 날짜는 `date`, 시각은 `timestamptz`.

---

## 7. API 한눈에 보기

| 메서드 | 경로                                    | 로그인 | 담당 | 화면                                  |
| ------ | --------------------------------------- | ------ | ---- | ------------------------------------- |
| GET    | `/auth/kakao/login?redirect=`           | —      | 석태 | 로그인 바텀시트                       |
| GET    | `/auth/kakao/callback`                  | —      | 석태 | (카카오가 호출)                       |
| POST   | `/auth/logout`                          | 필요   | 석태 | 내 정보                               |
| POST   | `/auth/dev-login`                       | —      | 석태 | local 프로필 전용                     |
| GET    | `/me`                                   | 필요   | 석태 | 앱 시작, 내 정보                      |
| PATCH  | `/me`                                   | 필요   | 동규 | 내 정보, 온보딩 반영                  |
| DELETE | `/me`                                   | 필요   | 동규 | 회원 탈퇴                             |
| GET    | `/addresses?keyword=`                   | —      | 석태 | 모든 주소 검색                        |
| GET    | `/contracts/current`                    | 필요   | 석태 | 일정관리                              |
| PATCH  | `/contracts/current`                    | 필요   | 석태 | 일정관리 수동 · 공시가 화면 주소 저장 |
| GET    | `/timeline?phase=`                      | 선택   | 석태 | 타임라인 세 토글                      |
| PUT    | `/tasks/{taskCode}/status`              | 필요   | 석태 | 상세 "다 했어요" / "나중에 할게요"    |
| POST   | `/tasks/sync`                           | 필요   | 석태 | 로그인 직후                           |
| POST   | `/events` · PATCH/DELETE `/events/{id}` | 필요   | 석태 | 다른 일정 추가                        |
| POST   | `/schedule-extractions`                 | 필요   | 석태 | 카톡 붙여넣기                         |
| POST   | `/schedule-extractions/{jobId}/confirm` | 필요   | 석태 | 찾은 일정 확인                        |
| GET    | `/jobs/{jobId}`                         | 선택   | 석태 | 모든 로딩 화면                        |
| POST   | `/business-status`                      | —      | 석태 | 계약 중 3                             |
| GET    | `/building-ledgers`                     | —      | 석태 | 계약 중 4                             |
| GET    | `/standard-clauses`                     | —      | 석태 | 계약 중 5                             |
| POST   | `/clause-checks`                        | 필요   | 석태 | 계약 중 5                             |
| POST   | `/registry-checks`                      | 목적별 | 동규 | 등기부 2회                            |
| GET    | `/registry-checks/{id}`                 | 필요   | 동규 | 등기부 결과                           |
| GET    | `/registry-checks?purpose=`             | 필요   | 동규 | 타임라인 완료 표시                    |
| POST   | `/registry-checks/owner-match`          | 필요   | 동규 | 계약 중 1                             |
| GET    | `/defaulters?name=`                     | —      | 동규 | 계약 전 3                             |
| GET    | `/housing-prices`                       | —      | 동규 | 계약 전 2                             |
| POST   | `/easy-texts`                           | —      | 동규 | 쉬운 말                               |
| POST   | `/push/subscriptions` · DELETE          | 필요   | 석태 | 알림 켜기                             |
| PUT    | `/demo/clock` · POST `/demo/notify-now` | —      | 석태 | demo 프로필 전용                      |

모든 경로 앞에 `/api/v1`.

---

## 8. API 상세

### 8-1. 로그인 · 내 정보

#### `GET /auth/kakao/login?redirect=/timeline` [확정]

카카오 로그인 화면으로 `302`. `redirect`는 로그인 후 돌아올 앱 경로(같은 도메인 경로만 허용, 아니면 `/timeline`).

#### `GET /auth/kakao/callback?code=…&state=…`

카카오가 부른다. 가입 또는 로그인 처리 → `SESSION` 쿠키 → `redirect` 경로로 `302`.
실패하면 `/timeline?loginError=KAKAO_FAILED`로 `302`(프론트가 토스트).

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
{
    "nickname": "석태",
    "isForeigner": true,
    "language": "en",
    "notificationEnabled": false
}
```

| 필드       | 규칙                     |
| ---------- | ------------------------ |
| `nickname` | 1~20자                   |
| `language` | `ko` `en` `zh` `vi` `ja` |

- **온보딩 연결**: 로그인 전 온보딩 선택은 브라우저 `localStorage["ansimzip.profile"] = {"isForeigner":true,"language":"en"}`. 로그인 직후 `GET /me`의 `onboardedAt`이 `null`이면 이 값으로 `PATCH /me` 한 번(서버가 `onboardedAt` 기록).

#### `DELETE /me` → `204`

계약·일정·완료 상태·등기부 결과·알림 구독·세션 전부 삭제. 프론트는 `localStorage`의 `ansimzip.*`도 지우고 온보딩으로.

---

### 8-2. 주소 검색 [확정] — 석태 (`common/address`)

#### `GET /addresses?keyword=이문로 107&page=1&size=10`

| 파라미터        | 규칙                             |
| --------------- | -------------------------------- |
| `keyword`       | 2자 이상. 특수문자 제거는 서버가 |
| `page` / `size` | 기본 1 / 10, `size` 최대 20      |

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

- 검증: `balanceDate ≥ contractDate`, `leaseEndDate > balanceDate`, 금액 ≥ 0 → 어기면 `400 VALIDATION_FAILED`(`reason: OUT_OF_RANGE`).
- **날짜가 바뀌면 타임라인·알림이 다시 계산된다**(서버가 처리, 프론트는 `GET /timeline` 다시 부르기).
- `currentPhase` 자동 판단: 계약일 전 `BEFORE`, 계약일 ~ 잔금일 전 `DURING`, 잔금일부터 `AFTER`, 날짜 없으면 `BEFORE`.
- 동규형 공시가 화면: 로그인 상태면 조회할 때 입력한 `houseType` · `deposit` · `address`를 이 API로 저장해 둔다(등기부 화면에서 다시 안 묻게).

---

### 8-4. 타임라인 [확정] — 석태 (세 토글 공통, 동규형 화면도 이 API를 씀)

#### `GET /timeline?phase=AFTER&foreigner=true`

계약 중 조회의 응답 보완·첫 구현 범위는 [계약 중 타임라인 API](계약중타임라인_API.md)를 따른다. `contract`·`balance` 날짜 요약을 추가하며, 첫 연결은 `phase=DURING`을 명시해 호출한다. 계약 전·후 조회와 phase 생략 시 자동 선택은 후속 구현이며, 첫 구현에서 미지원 phase·생략은 `400 VALIDATION_FAILED`로 응답한다. 아래 세 단계 공통 규칙은 전체 연결의 목표 명세다.
| 파라미터 | 규칙 |
| --- | --- |
| `phase` | 없으면 `currentPhase` |
| `foreigner` | **비로그인일 때만** 씀(온보딩 값). 로그인 상태면 무시하고 `users.is_foreigner` |

```json
{
    "today": "2026-11-27",
    "currentPhase": "DURING",
    "phase": "AFTER",
    "doneCount": 1,
    "totalCount": 5,
    "nextTask": { "taskCode": "MOVE_IN_REPORT", "phase": "AFTER", "dDay": 1 },
    "tasks": [
        {
            "taskCode": "MOVE_IN_REPORT",
            "order": 1,
            "status": "TODO",
            "isApplicable": true,
            "dueDate": "2026-11-28",
            "dDay": 1,
            "deadline": "2026-12-12",
            "effectiveAt": "2026-11-29T00:00:00+09:00",
            "registryCheckId": null
        },
        {
            "taskCode": "REGISTRY_AFTER_MOVE_IN",
            "order": 3,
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

| 필드              | 뜻                                                                                                                                   |
| ----------------- | ------------------------------------------------------------------------------------------------------------------------------------ |
| `dDay`            | `dueDate − today` (일). `3` → "D-3", `0` → "D-Day", `-2` → "D+2". 날짜 없으면 `null`                                                 |
| `status`          | 비로그인이면 서버는 항상 `TODO` → 프론트가 `localStorage["ansimzip.tasks"]` 값으로 덮어 그린다                                       |
| `events`          | 해당 phase 기간의 내 일정(타임라인 왼쪽 핑크). `title: null`이면 프론트가 `eventType`으로 이름 표시                                  |
| `events[].id`     | `CONTRACT:<eventType>`(계약 날짜에서 나온 것, 수정은 `PATCH /contracts/current`) 또는 `EVENT:<id>`(직접 추가, 수정은 `/events/{id}`) |
| `registryCheckId` | 등기부 할 일이면 그 목적의 최근 결과 ID(완료 표시·결과 다시 보기용)                                                                  |
| `flag`            | 노란 "확인 필요". 붉은색 쓰지 않음                                                                                                   |

- 비로그인 · 계약 없음: `tasks`는 템플릿 그대로(`dueDate: null`), `events: []`.
- phase 경계: BEFORE는 `contractDate` 전, DURING은 `contractDate`~`balanceDate` 전, AFTER는 그 뒤 일정.

#### `PUT /tasks/{taskCode}/status` → `200`

```json
{ "status": "DONE" }
```

→ `{ "taskCode": "MOVE_IN_REPORT", "status": "DONE", "updatedAt": "…" }`

- 로그인 필수. 세션 사용자와 `taskCode`의 조합으로 저장하며 사용자 ID를 본문에서 받지 않는다.
- `taskCode`는 5장의 코드만, `status`는 `TODO`·`DONE`·`SKIPPED`만 허용한다. 누락·잘못된 값은 `400 VALIDATION_FAILED`다. 임의의 조회 성공이나 화면 이동으로 상태를 바꾸지 않는다.
- 같은 상태·같은 전입신고일로 재요청하면 저장된 `updatedAt`을 그대로 반환한다. 처음 `TODO`를 명시한 요청도 저장한다. 서로 다른 요청은 사용자별로 직렬화하고 마지막으로 처리한 요청을 반영한다. 요청 시각은 서버 `Clock`의 KST 시각이며 클라이언트 시각은 받지 않는다(`POST /tasks/sync`의 병합 규칙과 별개).
- `MOVE_IN_REPORT`를 `DONE`으로 하면서 실제 한 날을 같이 보낼 수 있다: `{ "status": "DONE", "doneDate": "2026-11-28" }` → 서버가 `contract.moveInReportDate`에 저장하고 `REGISTRY_AFTER_MOVE_IN` 날짜를 다시 계산.
- `doneDate`는 위 조합에서만 허용하는 선택 필드다. 생략·`null`은 기존 날짜 유지, 값이 있으면 연도 0001~9999의 유효한 `YYYY-MM-DD`여야 한다. 다른 할 일이나 `TODO`·`SKIPPED`와 함께 값이 오면 `400 VALIDATION_FAILED`다. 상태를 되돌려도 기존 신고일은 지우지 않는다.
- 상태·신고일은 한 트랜잭션으로 저장한다. 신고일이 실제로 바뀌면 계약 `revision`도 올려 기존 수동 일정 화면의 오래된 저장을 `409 SCHEDULE_CHANGED`로 막는다([수동 일정 API 명세 PR #45](https://github.com/seoktae-lee/ansimzip/pull/45)). 계약이 없으면 신고일을 담는 계약을 만들되 다른 날짜는 채우지 않는다. 상태만 바꾸면 계약을 만들거나 `revision`을 올리지 않는다.
- 조회 API는 저장된 날짜를 기준으로 다시 계산하고, 이 요청에서 알림 발송·기관 조회·AI 호출은 하지 않는다. `task_status`는 사용자당 코드별 한 행이며 탈퇴 시 함께 삭제한다. 신규 마이그레이션 번호는 구현 시 최신 main과 부모 브랜치를 확인해 정하고, 기존 V4는 수정하지 않는다.
- 등기부 할 일은 결과가 저장되면 서버가 자동으로 `DONE` 처리(프론트가 따로 부를 필요 없음).

#### `POST /tasks/sync` → `200` (`GET /timeline`과 같은 본문, `phase` = 현재 단계)

로그인 직후 한 번. 브라우저에 쌓인 완료 상태를 서버로 합친다(같은 항목은 `updatedAt`이 늦은 쪽).

```json
{
    "statuses": [
        {
            "taskCode": "DEPOSIT_RATIO",
            "status": "DONE",
            "updatedAt": "2026-11-01T20:00:00+09:00"
        }
    ]
}
```

성공하면 프론트는 `localStorage["ansimzip.tasks"]`를 지운다.

#### `POST /events` → `201` · `PATCH /events/{id}` → `200` · `DELETE /events/{id}` → `204`

```json
{ "title": "이사 업체 견적", "date": "2026-11-20", "time": "14:00" }
```

`title` 1~30자, `time` 선택. 응답은 `events[]` 한 개와 같은 모양.

---

### 8-5. 카톡 일정 추출 [확정] — 석태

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
{
    "items": [
        {
            "tempId": "c1",
            "eventType": "BALANCE",
            "title": null,
            "date": "2026-11-28",
            "time": "10:00"
        }
    ]
}
```

- `eventType`이 `OTHER`가 아니면 계약 날짜(`contract`)에 쓰고, `OTHER`는 `timeline_event`에 `source: EXTRACTED`로 저장.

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

#### `GET /building-ledgers?pnu=…&dong=101&ho=1204` [미확정: 건축HUB 응답 확인 후] → `200`

```json
{
    "buildingName": "OO빌라",
    "mainPurpose": "공동주택",
    "detailPurpose": "다세대주택",
    "approvalDate": "2003-05-12",
    "unit": {
        "dong": "101",
        "ho": "1204",
        "exclusiveArea": 49.93,
        "purpose": "다세대주택"
    },
    "isUnitFound": true
}
```

- 호수를 못 찾으면 `unit: null`, `isUnitFound: false`(다가구는 호가 없음 → 화면은 "확인 필요"). 위반건축물 여부는 정부24 링크.

#### `GET /standard-clauses` [확정] → `200`

법무부·국토부 주택임대차 표준계약서 특약 **원문 그대로**. 서버 리소스 파일 `backend/src/main/resources/clauses/standard-clauses.json`.

```json
[
    {
        "clauseCode": "NO_NEW_MORTGAGE_UNTIL_MOVE_IN",
        "order": 1,
        "originalText": "(표준계약서 원문)",
        "source": "주택임대차표준계약서(법무부·국토교통부)"
    }
]
```

#### `POST /clause-checks` → `202` [확정]

```json
{ "contractClauseText": "(내 계약서 특약란 글)" }
```

`DONE`일 때 `result`:

```json
{
    "items": [
        { "clauseCode": "NO_NEW_MORTGAGE_UNTIL_MOVE_IN", "status": "MISSING" }
    ],
    "requestMessage": "안녕하세요. 계약서 특약에 아래 표준계약서 특약을 넣어 주실 수 있을까요?\n\n1. (원문)"
}
```

- `status`: `INCLUDED` · `MISSING` · `UNCLEAR`. **AI는 대조만 하고 특약 문구를 새로 쓰지 않는다.** `requestMessage`는 서버 고정 템플릿 + 원문.

---

### 8-7. 등기부 — 동규

#### `POST /registry-checks` → `202 { "jobId", "status" }` (multipart)

| 필드                         | 필수                   | 규칙                                                              |
| ---------------------------- | ---------------------- | ----------------------------------------------------------------- |
| `file`                       | 필수                   | PDF, 10MB 이하                                                    |
| `purpose`                    | 필수                   | `BEFORE_CONTRACT` · `AFTER_MOVE_IN`                               |
| `landlordName`               | `BEFORE_CONTRACT` 필수 | 계약서상 집주인 이름. 대조 후 버림                                |
| `jibunAddress`, `dong`, `ho` | 선택                   | 비면 `contract`의 주소 사용. 둘 다 없으면 주소 대조 `NEEDS_CHECK` |

- 로그인: `BEFORE_CONTRACT`는 선택(비로그인은 결과를 job `result`로만 주고 저장 안 함). `AFTER_MOVE_IN`은 필수(계약 전 결과와 비교).
- 실패: `400 REGISTRY_NOT_PDF` · `413 FILE_TOO_LARGE`(접수 시) / job `FAILED` + `REGISTRY_NOT_REGISTRY`(등기부가 아님) · `REGISTRY_NO_TEXT`(스캔 이미지라 글자 없음) · `REGISTRY_PARSE_FAILED`.

#### 결과 — `GET /registry-checks/{id}` → `200` (비로그인은 job `result`에 같은 모양)

```json
{
    "id": 41,
    "purpose": "AFTER_MOVE_IN",
    "issuedAt": "2026-11-29T08:12:00+09:00",
    "isStale": false,
    "pendingApplication": false,
    "base": {
        "id": 33,
        "purpose": "BEFORE_CONTRACT",
        "issuedAt": "2026-10-18T14:00:00+09:00"
    },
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
        "items": [
            {
                "rankNo": "1",
                "receiptDate": "2021-10-01",
                "receiptNo": "161941",
                "maxClaimAmount": 36000000,
                "isNew": false
            }
        ]
    },
    "restriction": {
        "result": "NEEDS_CHECK",
        "newCount": 1,
        "items": [
            {
                "type": "PROVISIONAL_SEIZURE",
                "rankNo": "4",
                "receiptDate": "2026-10-24",
                "receiptNo": "5636",
                "isNew": true
            }
        ]
    },
    "createdAt": "2026-11-29T08:13:00+09:00"
}
```

| 필드                 | 뜻                                                                                                     |
| -------------------- | ------------------------------------------------------------------------------------------------------ |
| `issuedAt`           | 등기부를 **뗀** 시각(PDF에서 읽음)                                                                     |
| `isStale`            | 전입 다음 날 확인인데 `issuedAt`이 오늘(서버 `Clock`)이 아니면 `true` → "오늘 뗀 등기부를 올려 주세요" |
| `pendingApplication` | "등기신청사건 처리 중" 표시가 있으면 `true` → 화면 맨 위 노란 안내                                     |
| `base`               | 비교 기준(같은 사용자의 계약 전 결과). 계약 전은 `null`                                                |
| `isNew`              | `base`에 없던 `receiptNo`. 계약 전은 항상 `false`                                                      |
| `ownerNameMatch`     | 이름 안 넣으면 `NOT_PROVIDED`                                                                          |
| `isOwnerChanged`     | 소유권 이전 접수번호가 `base`보다 늘었으면 `true`. 계약 전은 `null`                                    |
| `mortgage.items`     | 근저당권자 이름은 보내지 않는다(필요 없음)                                                             |

**카드별 `result` 규칙** (위험이라 단정하지 않는다. 숫자와 사실만 보여준다):

| 카드          | `NEEDS_CHECK`                                     | `VIOLATION`                                                                             |
| ------------- | ------------------------------------------------- | --------------------------------------------------------------------------------------- |
| `address`     | 지번이 다름, 또는 동·호를 확인 못 함(다가구 포함) | —                                                                                       |
| `ownership`   | 신탁 있음 · 이름 불일치 · 소유자 바뀜             | —                                                                                       |
| `mortgage`    | 계약 전: 1건 이상                                 | 전입 다음 날: **`receiptDate ≥ contractDate`인 새 근저당** (표준 특약 위반 소지 → 코랄) |
| `restriction` | 1건 이상                                          | —                                                                                       |

**파싱 규칙** (동규형 샘플 기준):

- PDF 글자층에서 읽는다(PDFBox). 글자가 없으면 `REGISTRY_NO_TEXT`.
- **"주요 등기사항 요약" 페이지가 있으면 그것부터** 쓴다. 말소된 줄(취소선)은 글자로 뽑으면 일반 글자처럼 나와서, 전부증명서 본문만으로 세면 틀린다.
- `16-1 근저당권변경`처럼 변경 등기가 있으면 원래 줄(16)의 채권최고액을 변경 금액으로 바꾼다.
- 저장: 6장 `registry_check` / `registry_entry`의 값만. 이름·주소·근저당권자는 저장하지 않는다.
- 결과 화면에는 항상 "등기부 원본을 직접 확인하세요" (`RegistryNotice` 컴포넌트).

#### `GET /registry-checks?purpose=BEFORE_CONTRACT` → `200`

그 목적의 결과 목록(최신순, 위 본문과 같은 모양 배열).

#### `POST /registry-checks/owner-match` → `200` (계약 중 1번: 신분증 이름 대조)

```json
{ "name": "홍길동" }
```

→ `{ "ownerNameMatch": "MATCHED", "registryCheckId": 33, "issuedAt": "2026-10-18T14:00:00+09:00" }`

- 최근 등기부의 `owner_name_hash`와 비교. 등기부가 없으면 `NO_REGISTRY` → 화면 S4.
- 공동 소유면 소유자 중 한 명이라도 같으면 `MATCHED`. 공백 제거·유니코드 NFC 정규화 후 비교.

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
        {
            "name": "홍길동",
            "isCorporation": false,
            "age": 54,
            "region": "서울특별시 은평구 불광동"
        }
    ]
}
```

| 필드            | 만드는 법 (HUG 원본 → 우리)                                                                                                                                                                                                                                                                                                                                            |
| --------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `baseDate`      | `STDD_DT`는 행마다 다르다(55종). **명단 전체의 가장 늦은 값**을 `"20260228"` → `"2026-02-28"`로                                                                                                                                                                                                                                                                        |
| `name`          | `CUST_NM`. 법인은 원문 그대로                                                                                                                                                                                                                                                                                                                                          |
| `isCorporation` | `AGE == "0"` (법인 78건 모두 해당, 이름에 괄호가 있는 행과 정확히 일치)                                                                                                                                                                                                                                                                                                |
| `age`           | `AGE` 숫자. 법인은 `null`                                                                                                                                                                                                                                                                                                                                              |
| `region`        | `ADDR`에서 시·도 + 시·군·구 + 읍·면·동까지만. 시·도 표기는 `서울`·`서울특별시`가 섞여 있어 원문 그대로 쓴다. 시 아래 구까지 있는 주소도 있다(`고양시 일산동구` 형태). 읍·면·동은 괄호 안 첫 항목에서 먼저 찾고, 없으면 괄호 앞에서 찾는다(`10동`처럼 숫자로 시작하는 건물 동은 제외). 못 찾으면 시·군·구까지. `ADDR`이 비면(5건) `null`. **상세 주소는 보내지 않는다** |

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

| 파라미터                        | 필수 | 규칙                                                                               |
| ------------------------------- | ---- | ---------------------------------------------------------------------------------- |
| `houseType`                     | 필수 | `VILLA` `OFFICETEL` `APARTMENT`                                                    |
| `pnu`, `lawdCd`, `jibunAddress` | 필수 | 주소 검색 결과 그대로                                                              |
| `dong`                          | 선택 | 동이 없는 건물은 비운다. `가`·`B`처럼 숫자가 아닌 값도 있어 글자를 제한하지 않는다 |
| `ho`                            | 필수 | 숫자만                                                                             |
| `deposit`                       | 필수 | 원                                                                                 |
| `exclusiveArea`                 | 선택 | ㎡. 있으면 실거래를 ±3㎡로 거름                                                    |

```json
{
    "houseType": "VILLA",
    "deposit": 200000000,
    "officialPrice": 230000000,
    "officialPriceStatus": "FOUND",
    "baseYear": 2026,
    "depositRatio": 87.0,
    "trades": {
        "from": "2025-11",
        "to": "2026-10",
        "items": [
            {
                "dealDate": "2026-09-14",
                "floor": 4,
                "dealAmount": 295000000,
                "exclusiveArea": 49.93
            }
        ]
    }
}
```

| 필드                  | 규칙                                                                                                                                                                                                                                       |
| --------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| `officialPriceStatus` | `FOUND` · `NOT_FOUND`(해당 호 없음) · `UNAVAILABLE`(브이월드 장애)                                                                                                                                                                         |
| `officialPrice`       | 빌라·아파트: 브이월드 `pblntfPc`, 연도 없이 조회해서 가장 최근 `stdrYear` 값. 같은 연도가 두 줄씩 올 수 있으므로 `lastUpdtDt`가 늦은 줄을 쓴다. 오피스텔: 매년 1월 1일 공개 파일을 DB에 적재한 값 (테이블·마이그레이션은 동규 V6)          |
| `depositRatio`        | `deposit ÷ officialPrice × 100`, 소수 첫째 자리 반올림. 공시가격 없으면 `null`                                                                                                                                                             |
| `trades.items`        | 최근 12개월, **같은 건물**(법정동 + 지번 일치)만, 해제 거래(`cdealType` 공백 제거 값이 `"O"`) 제외, 최신순. `dealAmount`는 `"36,900"`(만 원) → 원으로. `dealDate`는 `dealYear`·`dealMonth`·`dealDay`로 만든다. `floor`는 지하면 음수(`-1`) |
| 평균                  | **보내지 않는다**                                                                                                                                                                                                                          |

- 실거래 API는 월 단위라 12번 호출 → `(종류, lawdCd, 연월)` 단위로 Redis 24시간 캐시, 가상 스레드로 병렬 호출.
- 단독·다가구(`HOUSE`)는 이번 범위 밖 → 화면에서 고를 수 없음.

**외부 API — 브이월드 공동주택가격** `GET https://api.vworld.kr/ned/data/getApartHousingPriceAttr`

| 파라미터              | 값                                                             |
| --------------------- | -------------------------------------------------------------- |
| `key`, `domain`       | 키는 도메인마다 다르다. 등록하지 않은 도메인은 `INCORRECT_KEY` |
| `pnu`                 | 19자리                                                         |
| `dongNm`, `hoNm`      | 정확히 일치해야 한다. `hoNm`은 숫자만(`1103호`는 0건)          |
| `stdrYear`            | 쓰지 않는다 (연도 없이 호출하면 전 연도가 온다)                |
| `format`              | `json`                                                         |
| `numOfRows`, `pageNo` | `numOfRows` 최대 1000. 넘으면 `INVALID_RANGE`                  |

- 응답 필드: `apartHousingPrices.field[]`의 `pblntfPc`(문자열, 원) · `stdrYear` · `stdrMt` · `dongNm` · `hoNm` · `floorNm` · `prvuseAr` · `aphusNm` · `aphusSeCodeNm` · `pnu` · `lastUpdtDt`.
- `dongNm` 형식은 건물마다 다르다: `401동`, `가`, `B`, 건물명, 빈 문자열(마포구 빌라 표본 다수). 입력값 그대로 호출하고, 0건이면 뒤에 `동`을 붙여 한 번 더 호출한다. `dong`을 비운 요청은 `hoNm`만 보내고 결과 중 `dongNm`이 빈 줄만 쓴다.
- 결과 판정은 HTTP 상태로 하지 않는다(모두 200):

| 응답                                                                                                   | 처리          |
| ------------------------------------------------------------------------------------------------------ | ------------- |
| `apartHousingPrices.field` 있음                                                                        | `FOUND`       |
| 최상위 키가 `response`이고 `totalCount: "0"`                                                           | `NOT_FOUND`   |
| `apartHousingPrices.resultCode` 있음 (`INVALID_KEY` `INCORRECT_KEY` `INVALID_TYPE` `INVALID_RANGE` 등) | `UNAVAILABLE` |

**외부 API — 국토부 실거래가** (공통 파라미터 `serviceKey` · `LAWD_CD`(5자리) · `DEAL_YMD`(YYYYMM) · `pageNo` · `numOfRows`)

| `houseType` | 엔드포인트 (`https://apis.data.go.kr/1613000/` 뒤) | 건물명     |
| ----------- | -------------------------------------------------- | ---------- |
| `VILLA`     | `RTMSDataSvcRHTrade2/getRTMSDataSvcRHTrade2`       | `mhouseNm` |
| `OFFICETEL` | `RTMSDataSvcOffiTrade/getRTMSDataSvcOffiTrade`     | `offiNm`   |
| `APARTMENT` | `RTMSDataSvcAptTradeDev/getRTMSDataSvcAptTradeDev` | `aptNm`    |

- 세 API 공통 필드: `dealAmount` · `dealYear` · `dealMonth` · `dealDay` · `floor` · `excluUseAr` · `jibun` · `umdNm` · `sggCd` · `cdealType` · `cdealDay` · `buildYear` · `dealingGbn`.
- 기본 응답은 XML이다. `_type=json`을 쓰면 결과가 1건일 때 `item`이 배열이 아닌 객체로 오므로 XML로 파싱한다.
- 값이 없는 칸은 빈 문자열이 아니라 공백 한 칸(`" "`)으로 온다. 비교 전에 공백을 제거한다.
- 거래가 없는 달은 `resultCode` `000`, `totalCount` 0으로 온다(오류 아님). `numOfRows=1000`으로 호출하고 `totalCount`를 넘으면 다음 페이지를 받는다.
- 잘못된 키는 **HTTP 403 + XML**(`SERVICE_KEY_IS_NOT_REGISTERED_ERROR`)로 온다. 거래 0건으로 보이면 안 되므로 `502 EXTERNAL_API_FAILED`로 처리한다.
- **같은 건물 판정:** `lawdCd`는 시·군·구까지라 지번만 비교하면 다른 동의 건물이 섞인다(마포구 `429-1`이 합정동·망원동 양쪽에 있음). `jibunAddress`에 `"{umdNm} {jibun}"`이 온전한 단어로 들어 있는 거래만 쓴다. 군 지역 `umdNm`은 `설악면 선촌리`처럼 읍·면과 리를 함께 담는다. 산 지번의 표기는 표본에 없어 구현 때 확인한다.

---

### 8-10. 쉬운 말 [확정] — 동규 (LLM 클라이언트는 `common/ai`, 석태)

#### `POST /easy-texts` → `200` (동기, 최대 20초)

```json
{
    "mode": "INTERPRET",
    "text": "임대차 계약 만기 시점에 따라 계약 갱신 거절을 통지합니다…"
}
```

```json
{
    "mode": "INTERPRET",
    "result": "계약이 끝났으니 더 연장하지 않고 나가달라는 뜻이에요…"
}
```

| 필드     | 규칙                                                                     |
| -------- | ------------------------------------------------------------------------ |
| `mode`   | `INTERPRET`(받은 메시지 해석) · `REPHRASE`(하고 싶은 말을 부동산 용어로) |
| `text`   | 1~200자, 넘으면 `400 TEXT_TOO_LONG`                                      |
| `result` | 250자 이내(넘으면 서버가 자름)                                           |

- 입력·결과 저장 안 함. 마스킹 거침. 결과 아래 고정 문구 "참고용 표현이에요. 법적 효력은 없어요".
- 실패 `502 LLM_FAILED`, 20초 넘으면 `504 EXTERNAL_API_TIMEOUT`.

---

### 8-11. 알림 · 시연 — 석태

- `POST /push/subscriptions` `{ "endpoint", "keys": { "p256dh", "auth" } }` → `201` · `DELETE /push/subscriptions` `{ "endpoint" }` → `204`
- 알림 시각: 할 일 `dueDate` 전날 20:00, 당일 08:00. `users.notification_enabled = false`면 안 보냄.
- `PUT /demo/clock` `{ "now": "2026-11-28T07:59:00+09:00" }` · `POST /demo/notify-now` — `demo` 프로필에서만 열림.

---

## 9. 외부 API · 환경변수

| 용도        | 외부 API                               | 담당              | 환경변수(`.env`, 값은 커밋 금지)                               | 상태                                                                                 |
| ----------- | -------------------------------------- | ----------------- | -------------------------------------------------------------- | ------------------------------------------------------------------------------------ |
| 주소 검색   | 도로명주소 검색 (business.juso.go.kr)  | 석태              | `JUSO_API_KEY`                                                 | 승인                                                                                 |
| 사업자 상태 | 국세청 상태조회 (data.go.kr 15081808)  | 석태              | `DATA_GO_KR_API_KEY`                                           | 승인                                                                                 |
| 건축물대장  | 건축HUB (data.go.kr 15134735)          | 석태              | `DATA_GO_KR_API_KEY`                                           | 승인                                                                                 |
| 실거래가    | 국토부 연립다세대·오피스텔·아파트 매매 | 동규              | `DATA_GO_KR_API_KEY`                                           | 호출 확인 (2026-10-31)                                                               |
| 공시가격    | 브이월드 공동주택가격속성조회          | 동규              | `VWORLD_API_KEY`, `VWORLD_DOMAIN`                              | `localhost` 호출 확인 (2026-10-31). 키가 도메인별이라 배포 환경엔 배포용 키를 넣는다 |
| 명단        | HUG 상습 채무불이행자                  | 동규              | `HUG_API_KEY`                                                  | 호출 확인 (2026-10-31). 일반 유형이라 응답을 저장하지 않는다                         |
| LLM         | Claude API                             | 석태(`common/ai`) | `ANTHROPIC_API_KEY`, `ANTHROPIC_MODEL`                         | 모델은 비우면 서버 기본값                                                            |
| 로그인      | 카카오                                 | 석태              | `KAKAO_CLIENT_ID`, `KAKAO_CLIENT_SECRET`, `KAKAO_REDIRECT_URI` |                                                                                      |
| 이름 해시   | —                                      | 동규              | `NAME_HASH_SECRET`                                             | 아무 긴 랜덤 문자열                                                                  |
| 웹 푸시     | VAPID                                  | 석태              | `WEBPUSH_PUBLIC_KEY`, `WEBPUSH_PRIVATE_KEY`                    |                                                                                      |

- `.env.example`에는 **이름만**. 키가 적힌 자료(PDF·캡처)는 저장소·노션에 올리지 않는다.
- 외부 API 호출 코드는 인터페이스 뒤에 두고 가짜 구현(`Fake…Client`)을 같이 만든다. 키 없이도 화면 개발이 되게.

---

## 10. 프론트 규칙 [확정]

| 항목          | 규칙                                                                                                                                                                                                                                                                                                                 |
| ------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 폴더          | `src/features/before/` `after/` `easy/` `me/` `onboarding/`(동규) · `during/` `schedule/` `auth/` `timeline/`(석태)                                                                                                                                                                                                  |
| 공용 컴포넌트 | `src/components/app/`. 새로 만들 땐 단톡방에 먼저. 1차 목록: `AppHeader`(로고 + 일정관리) · `BottomTabBar` · `PhaseToggle` · `TimelineRail` · `StepHeader`(뒤로 + "계약 후 · 3/5") · `BottomCTA` · `LinkCard` · `PdfUploadBox` · `CheckResultCard` · `RegistryNotice` · `FieldError` · `LoadingSteps` · `LoginSheet` |
| 라우트        | `/onboarding` · `/timeline?phase=` · `/tasks/:taskCode` · `/schedule` · `/easy` · `/me` · `/me/withdraw`                                                                                                                                                                                                             |
| API 호출      | `src/lib/api.ts`의 `api()` 위에 도메인별 파일 `src/lib/api/<domain>.ts`. 서버 상태는 TanStack Query, 키는 `["timeline", phase]` 처럼                                                                                                                                                                                 |
| 타입          | `src/types/api.ts` 하나에 이 문서의 응답 타입. 이름은 `<Name>Response` / `<Name>Request`                                                                                                                                                                                                                             |
| 가짜 데이터   | `src/mocks/<domain>.ts` — 이 문서의 JSON 예시 그대로. 백엔드 전에 화면 먼저                                                                                                                                                                                                                                          |
| 외부 링크     | `src/constants/externalLinks.ts` 한 파일 (rtms · khug · hikorea · 정부24 · 홈택스 · 위택스 · 인터넷등기소 · 브이월드)                                                                                                                                                                                                |
| 브라우저 저장 | 키는 `ansimzip.` 접두: `ansimzip.profile`(온보딩) · `ansimzip.tasks`(비로그인 완료 상태 `{ [taskCode]: { status, updatedAt } }`). 읽기·쓰기는 try/catch                                                                                                                                                              |
| 문구          | 화면 글자는 i18n 파일(`ko` `en` `zh` `vi` `ja`). enum → 글자 변환도 i18n 키로: `checkResult.NEEDS_CHECK`, `task.LEASE_REPORT.title`                                                                                                                                                                                  |
| 401           | `ApiError.problem.code === "AUTH_REQUIRED"`면 `LoginSheet` 열기(공통 처리)                                                                                                                                                                                                                                           |

백엔드: 요청·응답 DTO는 `record`, 이름 `<Name>Request` / `<Name>Response`, 도메인의 `dto/`에. 컨트롤러는 `@WebMvcTest`, 서비스는 단위 테스트.

---

## 11. 에러 코드

| code                                            | HTTP | 언제                              | 화면                                                             |
| ----------------------------------------------- | ---- | --------------------------------- | ---------------------------------------------------------------- |
| `VALIDATION_FAILED`                             | 400  | 입력 형식·필수 누락               | `errors[].field` 칸 테두리 강조 + 칸 아래 안내 문구(신호색 없음) |
| `TEXT_TOO_LONG`                                 | 400  | 카톡 3,000자 / 쉬운 말 200자 초과 | 글자 수 안내                                                     |
| `REGISTRY_NOT_PDF`                              | 400  | PDF 아님                          | "PDF 파일만 올릴 수 있어요"                                      |
| `FILE_TOO_LARGE`                                | 413  | 10MB 초과                         |                                                                  |
| `AUTH_REQUIRED`                                 | 401  | 로그인 필요                       | 로그인 바텀시트                                                  |
| `FORBIDDEN`                                     | 403  | 남의 리소스                       |                                                                  |
| `NOT_FOUND`                                     | 404  | 없는 리소스                       |                                                                  |
| `JOB_NOT_FOUND`                                 | 404  | 30분 지난 작업                    | "다시 시도해 주세요"                                             |
| `RATE_LIMITED`                                  | 429  | 시간당 30회 초과                  | "잠시 후 다시"                                                   |
| `EXTERNAL_API_FAILED`                           | 502  | 공공 API 장애                     | "기관 서버가 응답하지 않아요" + 링크                             |
| `EXTERNAL_API_TIMEOUT`                          | 504  | 5초(LLM 20초) 초과                | 위와 같음                                                        |
| `LLM_FAILED`                                    | 502  | LLM 오류                          | "다시 시도해 주세요"                                             |
| `INTERNAL_ERROR`                                | 500  | 그 밖                             |                                                                  |
| job `REGISTRY_NOT_REGISTRY`                     | —    | 등기부가 아닌 PDF                 |                                                                  |
| job `REGISTRY_NO_TEXT`                          | —    | 스캔 이미지 PDF                   | "인터넷등기소에서 열람한 PDF를 올려 주세요"                      |
| job `REGISTRY_PARSE_FAILED`                     | —    | 읽기 실패                         | 원본 직접 확인 안내                                              |
| job `EXTRACTION_FAILED` · `CLAUSE_CHECK_FAILED` | —    | LLM 실패                          | 다시 시도                                                        |

명단 장애(`UNAVAILABLE`)·공시가격 없음(`NOT_FOUND`)·일정 못 찾음(`isEmpty`)은 **에러가 아니라 200 응답의 상태값**이다. 화면에서 다른 상태로 그린다.

---

## 12. 개발 순서 · 아직 안 정한 것

**순서**

1. 석태: 공통 뼈대 PR(`common/` 에러·job·Clock·주소, 프론트 라우터·AppShell·공용 컴포넌트·`api.ts`·`types/api.ts`·mocks) → 머지 전까지 동규형은 `src/features/before|after|easy|me|onboarding/`와 `registry/` `landlord/` `price/` `easy/` 안에서만
2. 각자 외부 API 실제 호출(curl)로 [미확정] 필드 확정 → 이 문서 수정 PR
3. 화면은 mocks로 먼저, 백엔드 붙이면 mocks 끄기

**미확정 (확정되면 이 표에서 지운다)**

| 항목                                          | 누가             | 언제까지 |
| --------------------------------------------- | ---------------- | -------- |
| HUG 호출 횟수 제한 확인 (요청마다 호출하므로) | 동규             | 시연 전  |
| 빌라(집합건물) 등기부 샘플로 파싱 규칙 확인   | 석태 샘플 → 동규 | 11/2     |
| 국세청·건축HUB 응답 필드                      | 석태             | 11/1     |
| 법정 기한 일수(14·30·15일) 법령 원문 확인     | 석태             | 11/2     |
| 표준계약서 특약 원문 JSON                     | 석태             | 11/5     |

## 변경 이력

| 날짜       | 버전   | 내용                                                                                                                                                                                                                                                                                   |
| ---------- | ------ | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 2026-10-29 | v1.0   | 첫 작성 (10/28 회의 + 동규형 계약 전·후 시안·API 자료 반영)                                                                                                                                                                                                                            |
| 2026-10-30 | v1.0.1 | 4-2 예시를 지번 기준으로 바로잡음(이문로 107 → 이문동 270), 9장 `ANTHROPIC_MODEL` 추가                                                                                                                                                                                                 |
| 2026-10-30 | v1.0.2 | 동규형 리뷰 반영: 오피스텔 공시가격은 공개 파일 DB 적재로 조회, HUG 보증 한도(`hugLimit`·126%) 삭제                                                                                                                                                                                    |
| 2026-10-30 | v1.0.3 | 입력 검증 실패 표시를 "빨간 테두리" → 신호색 없는 테두리 강조 + 안내 문구로 (디자인시스템.md 1장과 맞춤)                                                                                                                                                                               |
| 2026-10-31 | v1.0.4 | 실제 호출 결과 반영. 8-9 확정: `jibun` → `jibunAddress`, `dong` 선택, 브이월드·실거래 호출 규칙 추가. 8-8 확정: HUG 요청·오류 형식, `baseDate`·`isCorporation`·`region`·이름 비교 규칙, HUG 일반 유형이라 Redis 캐시 삭제 → 요청마다 호출. 3장 `dong`을 숫자가 아닌 값도 허용으로 변경 |

## 수동 일정 편집 부록

네 날짜·시각·추가 일정의 원자적 저장과 revision 충돌 처리는 [수동일정_API.md](수동일정_API.md)를 따른다. 기존 8-3/8-4의 부분 PATCH 및 전체 타임라인과 구분한다. 신규 오류 `SCHEDULE_CHANGED`는 HTTP409다.
