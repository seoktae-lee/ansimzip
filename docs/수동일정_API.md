# 수동 일정 일괄 저장 · API 부록 (2026-11-01)

시안6의 네 날짜·계약금 시각·추가 일정을 한 트랜잭션으로 저장한다. 기존 계약 PATCH + 여러 이벤트 요청의 부분 성공을 피하기 위한 전용 편집 API다. 실제 AI, 할 일 완료, 법정 기한, 알림 예약, GET /timeline 전체 구현은 이 단위에 포함하지 않는다.

## GET /api/v1/schedule/manual · 로그인 필요

미저장 상태도 200, revision=0, 날짜/updatedAt=null, extras/events=[]다.

```json
{
  "revision": 1, "today": "2026-11-01", "updatedAt": "2026-11-01T12:00:00+09:00",
  "downPaymentDate": "2026-11-10", "downPaymentTime": "14:00",
  "balanceDate": "2026-11-20", "brokerFeeDate": "2026-11-20", "registryCheckDate": "2026-11-10",
  "extras": [{"id":"extra-1","kind":"MOVE_IN","title":"이사","date":"2026-11-21","time":null}],
  "contract": {"date":"2026-11-10","dDay":9},
  "balance": {"date":"2026-11-20","dDay":19},
  "events": [{"id":"CONTRACT:DOWN_PAYMENT","eventType":"DOWN_PAYMENT","source":"CONTRACT","title":null,"date":"2026-11-10","time":"14:00","dDay":9,"flag":null}]
}
```

`events`는 편집 대상 전체 일정으로, 위 예시 외에 잔금·중개보수·등기부 확인과 추가 일정도 각각 반환한다. **phase 기간 필터를 적용한 GET /timeline 응답이 아니다.** 프론트는 서버 D-Day만 표시하며 할 일 완료 상태를 저장했다고 표시하지 않는다.

## PUT /api/v1/schedule/manual · 로그인 필요

위 리소스 중 `revision`, 네 날짜, `downPaymentTime`, `extras`를 **전체 스냅샷**으로 보낸다. 모두 보내야 하며 비운 날짜/시각은 null, extras는 []다. today/updatedAt/contract/balance/events는 응답 전용이다.

- 날짜는 YYYY-MM-DD, 시각은 HH:mm. 기본 날짜는 선택이다. 계약금 시각에는 날짜가 필요하고 잔금일은 계약금 날짜와 같거나 뒤다. 기존 leaseEndDate가 있으면 balanceDate보다 뒤여야 한다.
- extras 최대100개. 각 항목은 id/kind/title/date/time을 가진다. id는 화면의 안정적인 행 식별자(ASCII 영숫자·`:_-`, 1~100자), 사용자 안에서 중복 불가다. title은 공백 제거 후 1~30 유니코드 문자, date 필수, time 선택.
- kind는 MOVE_IN / MOVE_IN_REPORT / FIXED_DATE / INTERIM_PAYMENT / CUSTOM. 이사·전입·중도금은 해당 eventType, 확정일자/직접 쓰기는 OTHER로 저장한다. 이 종류는 이번 단위에서 계약의 moveInDate/moveInReportDate를 변경하지 않으며 법정 기한·효력 발생을 계산하지 않는다.
- 계약의 contractDate/downPaymentDate를 첫 날짜로 함께 갱신한다(시안의 ‘계약서를 쓰는 날’). 시각·등기부 날짜도 보존한다. 주소·유형·금액·그 밖의 계약 날짜는 변경하지 않는다.
- USER 출처의 직접 입력 extras만 교체한다. 다른 사용자와 EXTRACTED 일정은 건드리지 않는다. 요청을 검증한 뒤 전체 반영 또는 전체 롤백한다.
- revision은 GET의 값을 보낸다. 같은 사용자의 요청은 직렬 처리하며 처음 저장은 0→1, 이후 저장마다 +1. 불일치면 **409 SCHEDULE_CHANGED**: 덮어쓰지 않으며 사용자가 새로 불러온 뒤 다시 편집한다.
- 성공은 200 + 최신 GET과 같은 본문. 실패는 기존 problem+json. 인증 실패401 AUTH_REQUIRED, 입력 오류400 VALIDATION_FAILED. 알림을 예약했다는 응답이나 성공 문구를 만들지 않는다.

## 저장·표시 규칙

V3는 contract(기존 명세의 계약 메타데이터 포함), V4는 timeline_event를 새로 만든다. 기존 마이그레이션은 변경하지 않는다. 계약 행의 revision과 저장 시각은 서버에서 정하며 사용자를 삭제하면 관련 행도 cascade 삭제한다.

계약 날짜 일정 id는 CONTRACT:DOWN_PAYMENT/BALANCE/BROKER_FEE이고, 수동 등기부 확인은 CONTRACT:REGISTRY_CHECK(eventType=OTHER, title=등기부 확인)다. 추가 일정은 EVENT:<id>. `dDay`는 Clock의 Asia/Seoul 날짜와 해당 일정 날짜의 일수 차이로 GET마다 계산한다. 오늘 이전이면 flag=PAST_DATE, 오늘/이후면 null이다. 이 날짜 차이는 법정 기한 계산이나 알림 예약을 뜻하지 않는다.

시연과 테스트는 별도 DB를 쓰고, production의 dev-login은 계속 닫혀 있어야 한다. 저장 후 프론트는 이 리소스를 다시 조회한다. PUT 응답을 캐시에 반영한 뒤 재조회에 실패해도 이미 성공한 PUT을 실패로 표시하거나 자동 재전송하지 않는다.

추가 일정의 client id가 유지되면 기존 EVENT의 DB id도 유지한다. 계약 PATCH와 할 일 완료 `doneDate`도 같은 사용자 잠금을 쓴다. 계약 PATCH는 이 스냅샷에 없는 키(입주일·계약 종료일·금액·주소)만 바꾸므로 revision을 올리지 않는다. 신고일 변경은 8-4 상태 저장 규칙대로 revision을 올린다([내계약 부록](내계약_API.md) 키 소유 표). 메타데이터만 바꾸는 별도 구현은 수동 일정 날짜를 덮어쓰지 않는다.
