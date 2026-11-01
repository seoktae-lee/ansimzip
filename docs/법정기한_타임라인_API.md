# 계약 전·후 타임라인과 법정 기한 계산

API.md 5-1·8-4의 후속 부록이다. 계약 중 부록([계약중타임라인_API.md](계약중타임라인_API.md))이 막아 둔 `phase=BEFORE|AFTER`와 phase 생략을 열고, 날짜 계산이 모호한 곳을 정한다. 경로·응답 모양은 8-4 그대로이고 필드는 추가하지 않는다. 알림 발송(8-11)·방문자 상태 동기화는 후속이다.

## 법정 기한 근거 (구현 전 원문 확인 기록)

| 항목 | 기한 | 근거 | 확인 |
| --- | --- | --- | --- |
| 전입신고 | 전입한 날부터 14일 이내 | 주민등록법 제16조 제1항 | 조문 원문 확인(2026-11-02, 법령 원문 전사 사이트): "신거주지에 전입한 날부터 14일 이내" |
| 체류지 변경신고(등록외국인) | 전입한 날부터 15일 이내 | 출입국관리법 제36조 | 조문 원문 확인(2026-11-02, 시행 2026-01-23 현행본): "제31조에 따라 등록을 한 외국인이 … 전입한 날부터 15일 이내에". 2016년 개정본은 14일이었으므로 14일로 적힌 옛 안내는 따르지 않음. 외국국적동포 국내거소신고는 14일이라는 안내가 있어 이번 범위에서는 등록외국인만 다룸 |
| 주택 임대차 신고 | 계약 체결일부터 30일 이내 | 부동산 거래신고법 제6조의2 | 조문 원문 확인(2026-11-02): 법 제6조의2 제1항 "체결일부터 30일 이내 … 공동으로 신고", 시행령 제4조의3 "보증금 6천만원 초과 **또는** 월 차임 30만원 초과"이며 "보증금·차임 증감 없이 기간만 연장하는 갱신"은 제외 |
| 대항력 | 전입신고 **다음 날 0시** | 주택임대차보호법 제3조 제1항 | 서비스 핵심 서사 |

- 14·30·15일 모두 조문 원문으로 확인했다(API.md 12장 미확정 표의 해당 행은 이 PR 머지로 해소). 법이 개정되면 5-1 표와 구현을 함께 바꾼다. 확인에 쓴 사이트는 법령 전사본이라 개정 시행일은 법제처 현행 기준으로 최종 확인한다.
- 서비스는 법정 기한을 "안내"한다. 기한을 넘겼다고 위법·과태료를 단정하지 않는다(CLAUDE.md 표현 수위).

## 조회 범위

- `phase`는 BEFORE·DURING·AFTER 모두 지원한다. 생략하면 `currentPhase`(8-3 판정)로 조회한다. 그 밖의 값만 `400 VALIDATION_FAILED`, `errors[].field: phase`.
- BEFORE tasks는 5장의 BEFORE 전부, AFTER tasks는 5장의 AFTER 5개를 order 순서로 낸다. 응답의 `phase`는 요청한(또는 자동 선택된) 단계다.
- events 기간: BEFORE는 계약일 **미만**(계약일이 없으면 제한 없음), DURING은 기존대로 계약일 이상·잔금일 미만, AFTER는 잔금일 **이상**(잔금일이 없으면 빈 목록). 계약일·잔금일이 모두 있으면 한 일정은 한 단계에만 나온다. 계약일이 없으면 BEFORE와 DURING(계약 중 부록의 기존 규칙)이 같은 일정을 함께 보여 줄 수 있다. 원본 일정은 지우지 않는다.
- 비로그인·계약 없음: 날짜가 필요한 항목은 `dueDate: null`, `deadline: null`, `effectiveAt: null`. `foreigner` 쿼리는 비로그인일 때만 쓰고, 로그인이면 users.is_foreigner를 쓴다(8-4).

## 날짜 계산

`today`와 모든 날짜는 요청당 한 번 얻은 Clock의 Asia/Seoul 기준이다. 브라우저가 다시 계산하지 않는다.

| 값 | 규칙 |
| --- | --- |
| 입주일 `entry` | `moveInDate`가 있으면 그 값, 없으면 `balanceDate`(8-3). 둘 다 없으면 null |
| 전입 기준일 `base` | `moveInReportDate`가 있으면 그 값, 없으면 `balanceDate` |
| `MOVE_IN_REPORT` | dueDate=`balanceDate`, deadline=`entry`+14일 |
| `LEASE_REPORT` | dueDate=`balanceDate`, deadline=`contractDate`+30일 |
| `RESIDENCE_CHANGE_REPORT` | dueDate=`balanceDate`, deadline=`entry`+15일 |
| `REGISTRY_AFTER_MOVE_IN` | dueDate=`base`+1일, deadline=null |
| `DEPOSIT_GUARANTEE` | dueDate=`base`+1일, deadline=`contractDate`와 `leaseEndDate`의 중간 날짜(일수 차이를 2로 나눈 몫을 `contractDate`에 더함) |
| BEFORE·DURING 항목 | dueDate=`contractDate`, deadline=null (5-1 그대로) |

- `dDay` = `dueDate` − `today`(일). 필요한 날짜가 하나라도 없으면 해당 값은 null이며 다른 값으로 대신 채우지 않는다. `deadline`이 지났는지는 서버가 판정하지 않고 화면이 `deadline`과 오늘을 비교해 보조 문구로만 쓴다(단정 금지).
- 날짜 오류(`entry`가 `balanceDate`보다 앞서는 등 PATCH가 허용한 값)도 계산은 그대로 하고 에러로 만들지 않는다.

## effectiveAt (익일 0시)

- `MOVE_IN_REPORT`·`RESIDENCE_CHANGE_REPORT`만 값을 낸다. 나머지는 null.
- 값 = (신고한 날 + 1일)의 0시, 오프셋 `+09:00`. 예: 11-28 신고 → `2026-11-29T00:00:00+09:00`.
- 신고한 날: `MOVE_IN_REPORT`는 `moveInReportDate`가 있으면 그 값, 없으면 `dueDate`. `RESIDENCE_CHANGE_REPORT`는 `dueDate`. `dueDate`가 null이면 `effectiveAt`도 null.
- 신고 당일 안에는 효력이 없다는 뜻이다. 월말·연말 경계(11-30→12-01, 12-31→01-01)와 윤일(2028-02-28→02-29)도 날짜 덧셈으로 처리하고 시각을 직접 더하지 않는다.
- 은행 근저당은 당일 효력이라는 "법의 틈"을 설명하는 근거 값이므로 값이 없을 때 임의로 추정하지 않는다.

## 적용 대상 (`isApplicable`)

- `MOVE_IN_REPORT`: 외국인이면 false. `RESIDENCE_CHANGE_REPORT`: 내국인이면 false(5장).
- `LEASE_REPORT`: `deposit`이 null이면 판단할 수 없으므로 true로 두고 화면이 "대상인지 확인" 안내를 낸다. `deposit`이 있으면 `deposit` > 60,000,000 **또는** `monthlyRent`(null은 0) > 300,000일 때만 true. 갱신 계약 제외 조건은 입력 값이 없어 서버가 판정하지 않고 상세 안내 문구로만 알린다.
- `isApplicable: false`이면 `status: SKIPPED`로 내고 `dueDate`·`deadline`·`effectiveAt`은 null, 저장된 사용자 상태를 덮어쓰지 않는다. 상태 저장 API 규칙은 바꾸지 않고, 비대상 항목은 집계에서만 제외한다.

## 집계

- `totalCount` = 그 단계 tasks 중 `isApplicable: true`인 개수. `doneCount` = 그중 DONE. SKIPPED(사용자가 나중에 하기를 고른 것)는 doneCount에 넣지 않는다.
- `nextTask` = 적용 대상이면서 TODO인 것 중 order가 가장 빠른 것. 없으면 null. 비대상은 후보가 아니다.
- 화면의 "계약 후 · 3/5"는 `order` / 해당 단계 전체 개수이며 비대상이 있어도 order는 바꾸지 않는다.

## 필수 단위 테스트

D-Day 계산은 CLAUDE.md 규칙상 테스트가 필수다. 아래를 순수 계산 함수로 떼어 Clock 고정으로 검증한다.

1. 익일 0시: 11-28 → `2026-11-29T00:00:00+09:00`, 11-30 → 12-01, 12-31 → 다음 해 01-01, 2028-02-28 → 02-29.
2. Clock이 23:59:59 KST와 00:00:00 KST일 때 `today`와 `dDay`가 하루 바뀐다(UTC 기준 아님).
3. `moveInDate` 없음 → `balanceDate`로 deadline 계산, 둘 다 없음 → null, 있으면 그 값 우선.
4. `moveInReportDate` 입력 → `REGISTRY_AFTER_MOVE_IN`·`DEPOSIT_GUARANTEE`가 그 +1일로 이동, 지우면 `balanceDate`+1일로 복귀.
5. 임대차 신고 대상 경계: 보증금 60,000,000(비대상)·60,000,001(대상), 월세 300,000(비대상)·300,001(대상), 한쪽만 초과, `deposit` null, 월세 null.
6. 외국인/내국인에 따라 `MOVE_IN_REPORT`·`RESIDENCE_CHANGE_REPORT`의 `isApplicable`·SKIPPED가 갈린다.
7. `totalCount`·`doneCount`·`nextTask`가 비대상 항목을 제외한다.
8. 계약일·잔금일이 같은 날일 때 phase·events 경계(BEFORE <, DURING [계약, 잔금), AFTER ≥)에 일정이 한 번만 나온다.
9. `DEPOSIT_GUARANTEE` 중간 날짜: 홀수·짝수 일수, `leaseEndDate` 없음 → null.
10. 컨트롤러: phase 생략·BEFORE·AFTER 200, 알 수 없는 값 400, 비로그인 `dueDate: null`.

## 영향 범위

- `contract` 엔티티에 `move_in_date`·`deposit`·`monthly_rent` 읽기 매핑이 필요하다(V3 컬럼은 이미 있음). 값을 쓰는 입력 경로(`PATCH /contracts/current`)는 이번 범위가 아니라서 첫 구현에서 `moveInDate`는 항상 null일 수 있다 → 위 규칙대로 `balanceDate`로 계산된다.
- 신규 마이그레이션은 필요하지 않다. 프론트는 BEFORE/AFTER 화면(동규)이 8-4 응답을 그대로 쓰며 이 부록으로 응답 모양이 바뀌지 않는다.
- 구현 선행: 계약 중 조회·상태 저장 스택(#65 → #71). 그 위에 올리고 머지 순서를 PR 본문에 적는다.
