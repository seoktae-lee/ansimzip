# 계약 중 타임라인 실제 조회·상태 저장 연결

API.md 8-4의 계약 중 첫 연결 부록이다. 경로는 `/api/v1/timeline?phase=DURING`. 계약 전·후 법정기한/등기부 자동 완료/알림/방문자 상태 동기화는 후속이며 이번 응답에 구현한 것처럼 섞지 않는다. `phase` 생략·DURING 이외 값은 첫 구현에서 `400 VALIDATION_FAILED`, `errors[].field: phase`다. `foreigner`는 기존 공통 계약대로 선택 불리언이지만 DURING 5개에는 적용 차이가 없다.

## 조회

- 비로그인 접근 가능. 방문자는 날짜 미정·5개 TODO·events 빈 목록이며 조회로 DB나 localStorage에 쓰지 않는다. 로그인 사용자는 세션 사용자 데이터만 조회한다. 계약이 없어도 저장된 상태는 읽는다.
- 기존 TimelineResponse 필드는 그대로다. `phase`는 DURING, `currentPhase`는 API.md 8-3의 날짜 판정을 따른다. 계약일이 없으면 BEFORE, 잔금일이 있고 오늘이 잔금일 이상이면 AFTER, 그 외 계약일부터 DURING이다. 조회 단계와 현재 단계는 다를 수 있다.
- 다음 두 필드를 추가한다. 날짜가 없으면 객체를 생략하지 않고 두 값 모두 null이다.

```json
{
  "contract": { "date": "2026-11-01", "dDay": 0 },
  "balance": { "date": "2026-11-20", "dDay": 19 }
}
```

- `today`와 모든 D-Day는 요청당 한 번 얻은 Clock의 Asia/Seoul 날짜 기준이다. 브라우저가 재계산하지 않는다. summary의 contract.date는 계약일이고 계약금 날짜와 혼동하지 않는다.
- tasks는 API.md 5장의 DURING 5개를 order 1~5로 반환한다. isApplicable=true, dueDate=contractDate, deadline/effectiveAt/registryCheckId=null. 저장된 status가 없으면 TODO. DONE만 doneCount에 포함하며 SKIPPED는 포함하지 않는다. totalCount=5, nextTask는 TODO 중 order가 가장 빠른 것, TODO가 없으면 null이다. SKIPPED만 남았다고 전체 완료로 표시하지 않는다.
- 내 일정은 수동 일정 API가 지원하는 계약 날짜 항목(계약금·잔금·중개보수·기존 등기부 확인)과 timeline_event의 USER·EXTRACTED를 모두 읽는다. 기존 EVENT ID·source·title·time을 유지하며 새로 저장하거나 복제하지 않는다. 기존 수동 일정의 계약 날짜 항목/구식 registryCheckDate도 삭제하지 않는다. 정렬은 date → time(null 먼저) → id 순이다.
- DURING 기간은 계약일 이상·잔금일 미만이다. 없는 경계는 해당 방향을 제한하지 않는다(두 날짜 모두 없으면 모든 저장 일정). 잔금 당일 일정은 DURING events에 중복 표시하지 않고 balance 요약으로 경계를 표시한다. 날짜가 과거이면 기존 PAST_DATE flag를 쓴다. 필터는 조회에만 적용하며 원본 일정을 지우지 않는다.
- 읽기는 계약·상태·일정이 하나의 DB 스냅샷에서 나오게 한다. 응답은 private/no-store로 중간 캐시·공용 캐시에 저장하지 않는다.

## 화면 저장

- 기존 PUT /tasks/{taskCode}/status(#66) 사용. 사용자 직접 클릭으로만 DONE/SKIPPED를 보낸다. 조회 성공·화면 이동은 완료 저장이 아니다.
- 기존 5개 상세의 확인 조건은 유지한다. 등기부·대조 데이터가 아직 없는 항목은 DONE을 열지 않는다. 나중에 하기는 미확인 상태에서도 명시적으로 선택 가능하다. 사업자 ACTIVE는 기존 조건이며 등록·보증을 확인한 결과로 표현하지 않는다.
- 방문자는 저장 순간 로그인 시트를 연다. 로그인 후 돌아와도 저장 요청을 자동 재생하지 않고 다시 누르게 한다. 방문자 localStorage 저장·POST /tasks/sync는 후속이다.
- 저장 중 중복 클릭과 입력 변경을 막는다. 성공 응답 후에만 타임라인으로 이동하고 해당 사용자 타임라인 캐시를 무효화한다. PUT 성공 뒤 GET 실패는 재조회 안내를 표시하며 저장 실패나 중복 PUT으로 취급하지 않는다.
- 실패하면 상세 입력과 화면을 유지하고 실패 안내를 보여 준다. 401은 로그인 시트와 재로그인 안내를 표시한다. 저장 오류 원문에 사용자 입력/키를 넣지 않는다.
- 캐시 키에 사용자 ID를 포함한다. 계정 변경 시 이전 상세 입력·진행 중 응답을 다음 계정 화면에 적용하지 않는다. 완료 저장 응답 유실 후 재시도는 #66의 멱등 규칙을 따른다.

시안: 계약 중 타임라인 1·7·7-1, 상세 8~12/S4~S7. 기존 디자인 토큰·완료 조건·신호색 유지. 명세 #45·#66 선행, 구현은 별도 PR. 신규 마이그레이션은 필요하지 않다.
