# 계약 전·후 타임라인과 법정 기한 계산

API.md 5-1·8-4의 후속 부록이다. 계약 중 부록([계약중타임라인_API.md](계약중타임라인_API.md))이 막아 둔 `phase=BEFORE|AFTER`와 phase 생략을 열고, 날짜 계산이 모호한 곳을 정한다. 경로·응답 모양은 8-4 그대로이고 필드는 추가하지 않는다. 날짜 표의 원본은 API.md 5-1이며 이 부록은 그 표의 세부 규칙이다. 알림 발송(8-11)·방문자 상태 동기화는 후속이다.

## 법정 기한 근거 (원문 확인 기록)

| 항목 | 기한 | 근거 | 확인 |
| --- | --- | --- | --- |
| 전입신고 | 전입한 날부터 14일 이내 | 주민등록법 제16조 제1항 | 조문 원문 확인(2026-11-02, 법령 원문 전사 사이트): "신거주지에 전입한 날부터 14일 이내" |
| 체류지 변경신고(등록외국인) | 전입한 날부터 15일 이내 | 출입국관리법 제36조 제1항 | 법제처 현행본 시행 2026-10-02: "제31조에 따라 등록을 한 외국인이 … 전입한 날부터 15일 이내에". 14일로 적힌 옛 안내는 따르지 않음. 외국국적동포 국내거소신고는 이번 범위에서 제외 |
| 주택 임대차 신고 | 계약 체결일부터 30일 이내 | 부동산 거래신고법 제6조의2 | 조문 원문 확인(2026-11-02·11-03): 법 제6조의2 제1항 "체결일부터 30일 이내 … 공동으로 신고". 시행령 제4조의3 제1항 "보증금 6천만원 초과 **또는** 월 차임 30만원 초과", "보증금·차임 증감 없이 기간만 연장하는 갱신"은 제외. 제2항 대상 지역은 "특별자치시·특별자치도·시·군(광역시 및 경기도의 관할구역에 있는 군으로 한정)·구(자치구)" |
| 전세보증금반환보증 | 잔금지급일과 전입신고일 중 늦은 날부터 전세계약기간의 1/2 경과 전까지 신청 | 주택도시보증공사 상품 안내(법령 기한이 아니라 보증 상품 조건) | HUG 페이지 검색 결과로 확인(2026-11-06). 기간 시작을 몇 일로 재는지는 안내에 없어 **잔금일~종료일의 중간**으로 계산한다. 갱신 계약 기준은 다르고 이번 범위 밖이다. 화면은 HUG 확인을 함께 안내한다 |
| 대항력 | 전입신고 **다음 날 0시** | 주택임대차보호법 제3조 제1항 | 서비스 핵심 서사 |
| 외국인 대항력 | 체류지 변경신고가 전입신고를 갈음 | 출입국관리법 제88조의2 제2항 | 그래서 외국인은 체류지 변경신고한 날을 전입신고한 날과 같은 칸에 저장한다(아래 "신고한 날") |

- 2026-11-14 법제처 국가법령정보센터의 현행 조문과 대조했다. 아래 법령 링크의 시행일은 확인 당시 기준이다. 법이 개정되면 5-1 표와 구현을 함께 바꾼다.

| 확인 항목 | 법제처 현행 근거·시행일 | 계산 코드·테스트 대조 |
| --- | --- | --- |
| 전입신고: 전입한 날부터 14일 이내 | [주민등록법 제16조 제1항](https://www.law.go.kr/lsLinkCommonInfo.do?chrClsCd=010202&lsJoLnkSeq=1026227099), 시행 2025-07-22 | `TaskDates.MOVE_IN_REPORT_DAYS=14`, `entry + 14일`. `TaskDatesTest`에서 잔금일 대체·입주일 우선·기한을 확인 |
| 등록외국인 체류지 변경신고: 전입한 날부터 15일 이내 | [출입국관리법 제36조 제1항](https://www.law.go.kr/lsLinkCommonInfo.do?chrClsCd=010202&lsJoLnkSeq=1033007889), 시행 2026-10-02 | `TaskDates.RESIDENCE_CHANGE_DAYS=15`, `entry + 15일`. `TaskDatesTest`에서 외국인 대상·기한·실제 신고일을 확인 |
| 주택 임대차 신고: 계약 체결일부터 30일 이내 | [부동산 거래신고 등에 관한 법률 제6조의2 제1항·제2항](https://www.law.go.kr/lsLinkCommonInfo.do?chrClsCd=010202&lsJoLnkSeq=1032931251), 시행 2024-05-17 | `TaskDates.LEASE_REPORT_DAYS=30`, `contractDate + 30일`. 잔금일과 법정 기한 중 빠른 날을 `dueDate`로 안내하는 것은 서비스 선택이며 법정 기한은 `deadline`에 별도 표시. `TaskDatesTest`에서 두 날짜의 순서를 확인 |
| 임대차 신고 금액·지역 | [같은 법 시행령 제4조의3 제1항·제2항](https://www.law.go.kr/LSW/lsInfoP.do?chrClsCd=010202&efYd=20261001&lsId=012790&lsiSeq=290839&urlMode=lsEfInfoR), 시행 2026-10-01 | 보증금 **6천만 원 초과 또는** 월 차임 **30만 원 초과**. 특별자치시·특별자치도·시·자치구와 **광역시·경기도 관할 군**이 대상이다. `TaskDates.leaseAmountCovered`·`leaseRegionCovered` 및 금액 경계·도 지역 군/광역시 군/경기도 군 테스트가 일치. 금액을 모르면 대상 여부를 숨기지 않고 확인 안내. 보증금·차임 증감 없이 기간만 연장하는 갱신은 입력 정보가 없어 자동 판정하지 않음 |
| 대항력: 주택 인도와 주민등록을 마친 다음 날부터 | [주택임대차보호법 제3조 제1항](https://www.law.go.kr/LSW/lsLinkCommonInfo.do?lsJoLnkSeq=1018577211&chrClsCd=010202), 시행 2026-01-02 | `TimelineService`가 완료된 신고일만 `TaskDates`에 전달하고 `effectiveAt`은 그 **다음 날 서울 시각 00:00**으로 계산. `TaskDatesTest`의 일반일·월말·연말·윤일, `TimelineDatesTest`의 서울 자정 경계와 미신고 null 테스트가 일치. 인도 여부를 서버가 확인하지 않으므로 이 시각은 신고일 기반 안내 값이다 |
- 기한이 주말 · 공휴일이면 민법 제161조로 다음 날까지 늘어나지만 반영하지 않는다. 빠른 날로 안내하는 쪽이 안전하다.
- 서비스는 법정 기한을 "안내"한다. 기한을 넘겼다고 위법·과태료를 단정하지 않는다(CLAUDE.md 표현 수위).

## 조회 범위

- `phase`는 BEFORE·DURING·AFTER 모두 지원한다. 생략하면 `currentPhase`(8-3 판정)로 조회한다. 그 밖의 값만 `400 VALIDATION_FAILED`, `errors[].field: phase`.
- BEFORE tasks는 5장의 BEFORE 5개, AFTER tasks는 5장의 AFTER 6개를 order 순서로 낸다. 비대상 항목도 응답에는 넣는다(`isApplicable: false`). 응답의 `phase`는 요청한(또는 자동 선택된) 단계다.

### events 기간

| 단계 | 기간 | 경계 날짜가 없을 때 |
| --- | --- | --- |
| BEFORE | 일정 날짜 < `contractDate` | `contractDate`가 없으면 < `balanceDate`, 둘 다 없으면 제한 없음 |
| DURING | `contractDate` ≤ 일정 날짜 < `balanceDate` | 계약 중 부록 그대로: 없는 쪽 방향은 제한하지 않음 |
| AFTER | 일정 날짜 ≥ `balanceDate` | `balanceDate`가 없으면 빈 목록 |

- 계약일·잔금일이 모두 있으면 한 일정은 한 단계에만 나온다.
- BEFORE와 AFTER는 어떤 경우에도 겹치지 않는다(BEFORE 상한이 잔금일을 넘지 않음). 계약일이 없을 때만 BEFORE와 DURING이 같은 일정을 함께 보여 줄 수 있다. 이때 `currentPhase`는 BEFORE라 기본 화면에는 한 번만 보인다.
- 계약(`contract` 행)이 없으면 로그인 여부와 관계없이 `events: []`(8-4). 계약 행이 있고 날짜만 비었으면 위 표를 따른다.
- 필터는 조회에만 적용하며 원본 일정을 지우지 않는다.

### 비로그인

- 계약이 없으므로 날짜가 필요한 값(`dueDate`·`dDay`·`deadline`·`effectiveAt`)은 모두 null.
- 외국인 여부는 `foreigner` 쿼리로 정한다. 생략하거나 `false`이면 내국인으로 본다. `true`·`false` 외 값은 `400 VALIDATION_FAILED`, `errors[].field: foreigner`. 로그인이면 쿼리를 무시하고 `users.is_foreigner`를 쓴다.
- `isApplicable`은 로그인과 같은 규칙(아래)으로 정한다. 금액·주소가 없으므로 `LEASE_REPORT`는 true.
- `status`: 적용 대상은 `TODO`, 비대상은 `SKIPPED`. 프론트는 적용 대상 항목만 `localStorage["ansimzip.tasks"]` 값으로 덮어 그린다.
- `totalCount`·`doneCount`·`nextTask`는 서버 응답 기준(doneCount 0, nextTask는 적용 대상 중 order가 가장 빠른 것, `dDay: null`). 브라우저 상태를 반영한 개수는 프론트가 다시 센다.

## 날짜 계산

`today`와 모든 날짜는 요청당 한 번 얻은 Clock의 Asia/Seoul 기준이다. 브라우저가 다시 계산하지 않는다.

| 값 | 규칙 |
| --- | --- |
| 입주일 `entry` | `moveInDate ?? balanceDate`. 둘 다 없으면 null |
| 신고한 날 `reported` | `moveInReportDate`(아래 "신고한 날 저장"). 없으면 null |
| 전입 기준일 `base` | `reported ?? entry` |
| `MOVE_IN_REPORT` | dueDate=`entry`, deadline=`entry`+14일 |
| `RESIDENCE_CHANGE_REPORT` | dueDate=`entry`, deadline=`entry`+15일 |
| `LEASE_REPORT` | deadline=`contractDate`+30일, dueDate=`balanceDate`와 deadline 중 **빠른 날**(한쪽만 있으면 그 값) |
| `REGISTRY_BEFORE_BALANCE` | dueDate=`balanceDate`, deadline=null |
| `REGISTRY_AFTER_MOVE_IN` | dueDate=`base`+1일, deadline=null |
| `DEPOSIT_GUARANTEE` | dueDate=`base`+1일, deadline=`contractDate`와 `leaseEndDate`의 중간 날짜(일수 차이를 2로 나눈 몫을 `contractDate`에 더함). `leaseEndDate`가 `contractDate` 이하이면(일정 PUT으로 계약일이 뒤로 간 경우) null |
| BEFORE·DURING 항목 | dueDate=`contractDate`, deadline=null (5-1 그대로) |

- `dDay` = `dueDate` − `today`(일). 필요한 날짜가 하나라도 없으면 해당 값은 null이며 다른 값으로 대신 채우지 않는다. `deadline`이 지났는지는 서버가 판정하지 않고 화면이 `deadline`과 오늘을 비교해 보조 문구로만 쓴다(단정 금지).
- 잔금 뒤에 입주하는 경우(잔금 11-28, 입주 12-05): 전입신고 dueDate 12-05, deadline 12-19, 등기부 재확인 12-06. 입주 전에 신고·재확인을 안내하지 않는다.
- `LEASE_REPORT`는 계약 후 단계 항목이지만 기한이 잔금일보다 먼저 올 수 있다(계약 11-01, 잔금 12-20 → dueDate 12-01). 단계는 옮기지 않는다. 대신 알림(8-11)이 dueDate 기준이라 잔금 전에도 그날 알림이 가고, 알림을 누르면 `/timeline?phase=AFTER`가 열린다.
- 날짜 오류(`entry`가 `balanceDate`보다 앞서는 등 PATCH가 허용한 값)도 계산은 그대로 하고 에러로 만들지 않는다.

### 신고한 날 저장

- `PUT /tasks/MOVE_IN_REPORT/status`와 `PUT /tasks/RESIDENCE_CHANGE_REPORT/status`는 `{ "status": "DONE", "doneDate": "YYYY-MM-DD" }`를 받는다. 둘 다 `contract.move_in_report_date`에 저장한다. 외국인의 체류지 변경신고가 전입신고를 갈음하고(출입국관리법 제88조의2), 한 사람에게 둘 중 하나는 늘 비대상이라 칸이 겹치지 않는다. 신규 마이그레이션은 없다.
- 그 밖의 검증(형식, 미래 날짜 · 다른 할 일 · `TODO` · `SKIPPED`와 함께 오면 400, 상태를 되돌려도 날짜 유지)은 API.md 8-4 상태 저장 규칙 그대로다.
- 비대상 할 일(내국인의 `RESIDENCE_CHANGE_REPORT`, 외국인의 `MOVE_IN_REPORT`)에 `doneDate`가 오면 `400 VALIDATION_FAILED`, `errors[].field: doneDate`. 다른 사람 몫의 칸을 덮지 않게 한다.

## effectiveAt (익일 0시)

- `MOVE_IN_REPORT`·`RESIDENCE_CHANGE_REPORT` 중 적용 대상인 쪽만 값을 낸다. 나머지는 null.
- 값 = (`reported` + 1일)의 0시, 오프셋 `+09:00`. 예: 11-28 신고 → `2026-11-29T00:00:00+09:00`.
- **그 할 일이 `DONE`이고 실제 신고한 날이 있을 때만** 낸다. 실수로 완료했다가 되돌리면 신고일은 남아도 신고 안 한 것으로 계산해서 `effectiveAt`은 null이고 `base`는 `entry`로 돌아간다. `reported`가 null이면 `effectiveAt`도 null이다. 예정일(`dueDate`)로 미리 계산하지 않는다. 신고 전 화면은 고정 문구 "신고한 다음 날 0시부터 효력"을 쓰고, 효력 시각 숫자는 신고 후에만 보인다.
- 신고 당일 안에는 효력이 없다는 뜻이다. 월말·연말 경계(11-30→12-01, 12-31→01-01)와 윤일(2028-02-28→02-29)도 날짜 덧셈으로 처리하고 시각을 직접 더하지 않는다.
- 은행 근저당은 당일 효력이라는 "법의 틈"을 설명하는 근거 값이므로 값이 없을 때 임의로 추정하지 않는다.

## 적용 대상 (`isApplicable`)

- `MOVE_IN_REPORT`: 외국인이면 false. `RESIDENCE_CHANGE_REPORT`: 내국인이면 false(5장). 계약 후 단계에서는 둘 중 하나가 늘 비대상이라 AFTER의 적용 대상은 최대 5개다. `REGISTRY_BEFORE_BALANCE`는 항상 적용 대상이다.
- `RESIDENCE_CHANGE_REPORT` 상세 화면에는 "등록외국인 기준 15일입니다. 외국국적동포 국내거소신고는 기한이 다를 수 있어 출입국·외국인관서에 확인하세요" 안내를 넣는다. 입력이 `is_foreigner` 하나뿐이라 체류 자격을 나누지 않기 때문이다.
- `LEASE_REPORT`는 금액과 지역을 모두 본다. 하나라도 "대상 아님"이면 false.
  - 금액: `deposit`이 null이면 판단할 수 없으므로 통과(true 쪽). `deposit`이 있으면 `deposit` > 60,000,000 **또는** `monthlyRent`(null은 0, `leaseType`이 `JEONSE`면 0) > 300,000일 때만 통과.
  - 지역: `address.roadAddress`의 첫 단어(시도)가 "광역시"로 끝나지 않고 "경기도"도 아니면서, 둘째 단어(시군구)가 "군"으로 끝나면 대상 아님. 예: "충청남도 예산군 …" → false, "부산광역시 기장군 …"·"경기도 양평군 …" → 통과. 주소가 없으면 통과. 시행령 문언대로 강원·전북특별자치도의 군도 대상 아님으로 본다.
  - 판단할 수 없어 true가 된 경우(금액 null)는 화면이 "대상인지 확인" 안내를 낸다. 갱신 계약 제외 조건은 입력 값이 없어 서버가 판정하지 않고 상세 안내 문구로만 알린다.
- `isApplicable: false`이면 `status: SKIPPED`로 내고 `dueDate`·`dDay`·`deadline`·`effectiveAt`은 null, 저장된 사용자 상태를 덮어쓰지 않는다. 상태 저장 API 규칙은 바꾸지 않고, 비대상 항목은 집계에서만 제외한다.

## 집계와 화면 표기

- `totalCount` = 그 단계 tasks 중 `isApplicable: true`인 개수. `doneCount` = 그중 DONE. SKIPPED(사용자가 나중에 하기를 고른 것)는 doneCount에 넣지 않는다.
- `nextTask` = 적용 대상이면서 TODO인 것 중 order가 가장 빠른 것. 없으면 null. 비대상은 후보가 아니다.
- 화면은 `isApplicable: false` 항목을 목록에서 숨긴다. "계약 후 · 2/5"의 앞 숫자는 적용 대상 안에서의 순번(order 순), 뒤 숫자는 `totalCount`다. 한 화면에서 6 기준과 5 기준을 섞지 않는다. 응답 필드는 추가하지 않고 프론트가 계산한다. `order` 값 자체는 바꾸지 않는다.

## 잔금 전 등기부 확인 (`REGISTRY_BEFORE_BALANCE`)

8-7의 확인 3회 중 두 번째다. 계약 뒤 잔금 전까지 새로 생긴 근저당을 돈을 보내기 전에 보게 한다.

- **단계와 순서**: 계약 후 1번이다. 단계 경계(잔금일부터 AFTER)는 바꾸지 않는다. 잔금 전에도 `/timeline?phase=AFTER`에서 보이고 눌러서 할 수 있다.
- **계약 중 화면 연결**: 잔금일 전에는 계약 중 탭이 먼저 열리고, 알림을 안 켠 사람은 이 할 일을 못 본다. 그래서 계약 중 화면의 잔금 줄에 "잔금 보내기 전에 등기부를 다시 확인하세요"와 `/tasks/REGISTRY_BEFORE_BALANCE` 연결을 둔다(구현 석태).
- **날짜**: `dueDate`는 잔금일이다. 잔금일이 없으면 `null`이고 화면은 "날짜 미정"이다. 다른 날짜로 대신 채우지 않는다.
- **알림**: 별도 규칙이 없다. `dueDate` 기준이라 잔금 전날 20:00과 당일 08:00에 가고, 대표 할 일은 단계 · `order` 순서라 이 할 일이 된다([알림 부록](알림_API.md)). 잔금 뒤 할 일이 같은 슬롯에 묶여도 알림을 누르면 이 할 일이 맨 위에 있다.
- **상태**: 다른 할 일과 같다. 등기부 화면(동규)이 `BEFORE_BALANCE` 결과를 저장해도 자동으로 완료되지 않고, 결과를 본 사용자가 "다 했어요"를 눌러야 `DONE`이다(8-4). 응답의 `registryCheckId`는 `REGISTRY_AFTER_MOVE_IN`과 같은 규칙으로 그 목적의 최근 결과 id다. 최근 결과가 계약한 집이 아닐 수 있지만 다시 열어 보는 용도라 이대로 두고, 문제가 되면 계약 주소와 맞는 결과로 좁힌다.
- **재확인 안내**: 잔금일이 바뀌면 `dueDate`와 알림이 따라간다. 이미 `DONE`이면 자동으로 되돌리지 않는다.

## 필수 단위 테스트

D-Day 계산은 CLAUDE.md 규칙상 테스트가 필수다. 아래를 순수 계산 함수로 떼어 Clock 고정으로 검증한다.

1. 익일 0시: 11-28 신고 → `2026-11-29T00:00:00+09:00`, 11-30 → 12-01, 12-31 → 다음 해 01-01, 2028-02-28 → 02-29. 신고한 날이 없으면(TODO, 잔금일 있음) `effectiveAt` null.
2. Clock이 23:59:59 KST와 00:00:00 KST일 때 `today`와 `dDay`가 하루 바뀐다(UTC 기준 아님).
3. `entry`: `moveInDate` 없음 → `balanceDate`, 둘 다 없음 → null, 있으면 그 값 우선. 잔금 11-28·입주 12-05 → 전입신고 dueDate 12-05, deadline 12-19.
4. `REGISTRY_BEFORE_BALANCE`: 내국인 · 외국인 모두 `isApplicable: true`, `dueDate`는 잔금일, 잔금일 없으면 `null`, 잔금일을 고치면 따라간다. AFTER 첫 항목이고 `nextTask`가 된다. 저장값이 없으면 TODO, `PUT /tasks/REGISTRY_BEFORE_BALANCE/status`로 DONE 저장.
4-1. `base`: 신고일 입력 → `REGISTRY_AFTER_MOVE_IN`·`DEPOSIT_GUARANTEE`가 그 +1일로 이동, 지우면 `entry`+1일로 복귀. 잔금 11-28·입주 12-05·신고 전 → 12-06.
5. 외국인: `RESIDENCE_CHANGE_REPORT` DONE + doneDate 12-05 → `effectiveAt` 12-06 0시, 등기부 재확인 dueDate 12-06. 같은 사용자의 `MOVE_IN_REPORT`에 doneDate → 400. 내국인의 `RESIDENCE_CHANGE_REPORT`에 doneDate → 400.
6. 임대차 신고 금액 경계: 보증금 60,000,000(비대상)·60,000,001(대상), 월세 300,000(비대상)·300,001(대상), 한쪽만 초과, `deposit` null, 월세 null.
7. 임대차 신고 지역: "충청남도 예산군"(비대상), "부산광역시 기장군"·"경기도 양평군"(대상), "충청남도 천안시 동남구"(대상), "세종특별자치시 …"(대상), 주소 없음(통과). 금액은 대상이고 지역이 비대상이면 false.
8. 임대차 신고 dueDate: 계약 11-01·잔금 12-20 → 12-01, 계약 11-01·잔금 11-20 → 11-20, 계약일 없음 → 잔금일, 잔금일 없음 → deadline.
9. 외국인/내국인에 따라 `MOVE_IN_REPORT`·`RESIDENCE_CHANGE_REPORT`의 `isApplicable`·SKIPPED가 갈리고, `totalCount`·`doneCount`·`nextTask`가 비대상 항목을 제외한다(AFTER 최대 5).
10. events 경계: 계약일·잔금일이 같은 날 일정이 한 단계에만 나온다(BEFORE <, DURING [계약, 잔금), AFTER ≥). 계약일 null·잔금 12-01이면 12-01 일정은 AFTER에만, 11-30 일정은 BEFORE(와 DURING)에만. 두 날짜 모두 null이면 AFTER 빈 목록. 계약 행 없음 → `events: []`.
11. `DEPOSIT_GUARANTEE` 중간 날짜: 홀수·짝수 일수, `leaseEndDate` 없음 → null.
12. 컨트롤러: phase 생략·BEFORE·AFTER 200, 알 수 없는 phase 400. 비로그인: `dueDate`·`effectiveAt` null, `foreigner` 생략 → 내국인(`RESIDENCE_CHANGE_REPORT` SKIPPED), `foreigner=true` → `MOVE_IN_REPORT` SKIPPED, `foreigner=abc` → 400.

## 영향 범위

- `contract` 엔티티에 `move_in_date`·`deposit`·`monthly_rent`·`lease_type`·`address`(jsonb의 `roadAddress`) 읽기 매핑이 필요하다. 이 컬럼은 V3(#77)에 있으므로 **구현 선행 조건에 #77을 포함**한다. 값을 쓰는 입력 경로(`PATCH /contracts/current`, #97·#99)가 머지되기 전에는 `moveInDate`가 null일 수 있다 → 위 규칙대로 `balanceDate`로 계산된다.
- 신규 마이그레이션은 필요하지 않다. 상태 저장 API는 `RESIDENCE_CHANGE_REPORT`의 `doneDate` 허용만 늘어난다(8-4).
- 스키마: `task_status`의 `task_code` 제약에 `REGISTRY_BEFORE_BALANCE`를 넣는 새 마이그레이션(V12 제안). V8 · V9를 고치지 않는다. 구현은 V9가 있는 #95 위에서 하고, 번호는 머지 직전 main에 맞춘다.
- 프론트: 응답 모양은 그대로다. BEFORE/AFTER 화면(동규)은 비대상 숨김과 "순번/totalCount" 표기를 적용한다. `frontend/src/mocks/timeline.ts`의 예시는 8-4 예시와 같이 맞춘다.
- 구현 선행: #77 → 계약 중 조회·상태 저장 스택(#65 → #71). 그 위에 올리고 머지 순서를 PR 본문에 적는다.
