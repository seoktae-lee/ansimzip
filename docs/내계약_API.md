# 내 계약 조회·수정 첫 구현

API.md 8-3의 부록이다. 경로·응답 모양은 8-3 그대로이고, 수동일정 부록이 요구한 "계약 PATCH도 같은 사용자 잠금과 revision 증가"와 편집 경로가 겹치는 키의 소유를 정한다. 프론트 입력 화면은 별도 PR이다.

## GET /api/v1/contracts/current · 로그인 필요

- 8-3 본문 그대로. 계약 행이 없으면 모든 값이 null인 본문으로 200(404 아님). `currentPhase`는 8-3 판정(날짜 없으면 BEFORE), `updatedAt`은 마지막 저장 시각이며 없으면 null.
- 응답은 `Cache-Control: private, no-store`. 조회로 행을 만들지 않는다.

## PATCH /api/v1/contracts/current · 로그인 필요

본문은 JSON 객체. 보낸 키만 바꾸고 `null`이면 지운다. 빈 객체 `{}`는 아무것도 바꾸지 않고 현재 본문을 200으로 돌려준다.

| 키 | 형식 | 검증 |
| --- | --- | --- |
| `houseType` | `VILLA` `OFFICETEL` `APARTMENT` `HOUSE` | 그 밖은 `INVALID_FORMAT` |
| `leaseType` | `JEONSE` `MONTHLY` | 그 밖은 `INVALID_FORMAT` |
| `deposit` · `monthlyRent` | 정수(원) | 문자열·소수·불리언은 `INVALID_FORMAT`, 0 미만 또는 1,000억 초과는 `OUT_OF_RANGE` |
| `moveInDate` | `YYYY-MM-DD` | 형식만 검사(이사일이 잔금일 앞서도 저장, 법정기한 부록대로 그대로 계산) |
| `leaseEndDate` | `YYYY-MM-DD` | 저장 후 값 기준 `balanceDate`가 있으면 그보다 뒤(`OUT_OF_RANGE`) |
| `address` | 객체 통째로 교체 | 아래 |

- **다른 API가 소유한 키는 받지 않는다**: `contractDate` `downPaymentDate` `balanceDate` `brokerFeeDate`(수동 일정 PUT, revision 충돌 검사 포함), `moveInReportDate`(할 일 완료 `doneDate`), `interimPaymentDate`(입력 화면 없음). 이 키나 모르는 키가 오면 `400 VALIDATION_FAILED`, `errors[].field`=그 키, `reason: INVALID_FORMAT`. 8-3의 "날짜 수정은 PATCH"는 이 부록으로 대체한다.
- `address`: `roadAddress`·`jibunAddress`(필수, 공백 제외 1~200자), `admCd`(숫자 10자리, 필수), `pnu`(숫자 19자리, 필수), `dong`(선택, 1~20자), `ho`(선택, 숫자 1~10자리). 주소 검색(8-2) 결과 항목을 프론트가 그대로 보내도 되므로 8-2의 나머지 키(`zipCode` `buildingName` `sigunguCd` `bjdongCd` `isMountain` `mainNo` `subNo` `lawdCd` `isMultiUnitHousing`)는 받되 저장하지 않는다(`admCd`·`pnu`에서 다시 만들 수 있음). 그 밖의 하위 키는 `INVALID_FORMAT`(`field: address.<키>`). 저장·응답하는 키는 8-3의 6개뿐이며 서버가 주소를 다시 조회하지 않는다.
- 여러 칸이 틀리면 `errors[]`에 모두 담고 아무것도 저장하지 않는다.

## 잠금·저장

- 수동 일정 PUT·할 일 상태 저장과 같은 사용자 행 잠금(`users ... for update`) 안에서 읽고 쓴다. 계약 행이 없으면 이때 만든다.
- 값이 실제로 바뀐 경우에만 `revision`을 1 올리고 `updatedAt`을 서버 Clock(Asia/Seoul)으로 기록한다. 같은 값 재전송은 revision을 올리지 않는다(재시도 안전). revision이 오르면 열어 둔 수동 일정 화면의 PUT은 기존대로 `409 SCHEDULE_CHANGED`가 된다.
- PATCH 자체는 revision을 받지 않는다. 키 단위 부분 수정이라 마지막 요청이 그 키를 이긴다.
- 성공 응답은 GET과 같은 본문, `private, no-store`. 프론트는 성공 뒤 `GET /timeline`을 다시 부른다(법정 기한·적용 대상이 바뀜). 알림 재예약은 알림 구현(8-11) 때 이 저장 지점에 붙인다.
- 401 `AUTH_REQUIRED`(세션 없음·탈퇴한 사용자). 남의 계약은 경로상 접근할 수 없다.

## 테스트

- 부분 수정·null 삭제·빈 객체, 같은 값 재전송 시 revision 유지, 바뀌면 +1.
- 소유하지 않은 키·모르는 키·잘못된 enum·소수 금액·음수·상한 초과·주소 하위 키 오류가 400이고 아무것도 저장하지 않음.
- `leaseEndDate` ≤ `balanceDate` 거절, PATCH 뒤 수동 일정의 이전 revision PUT이 409.
- 비로그인 401, GET 빈 본문 200.
- 신규 마이그레이션 없음(V3 `contract` 컬럼 사용, `address`는 jsonb).
