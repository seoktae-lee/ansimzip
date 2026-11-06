# 내 계약 조회·수정 첫 구현

API.md 8-3의 부록이다. 경로·응답 모양은 8-3 그대로이고, 편집 경로가 겹치는 키의 소유와 수동 일정 revision과의 관계를 정한다. 프론트 입력 화면은 별도 PR이다.

## 키 소유 (편집 경로)

계약 행 한 줄을 여러 화면이 고친다. 한 키는 한 경로만 고친다.

| 키 | 고치는 경로 | revision |
| --- | --- | --- |
| `contractDate` `downPaymentDate`(+시각) `balanceDate` `brokerFeeDate` | 수동 일정 `PUT /schedule/manual`(수동일정 부록), 추출 확인 저장(8-5) | +1 |
| `houseType` `leaseType` `deposit` `monthlyRent` `moveInDate` `leaseEndDate` `address` | `PATCH /contracts/current`(이 부록), 추출 확인 저장의 `MOVE_IN`·`LEASE_END`(8-5) | 바꾸지 않음 |
| `moveInReportDate` | 할 일 완료 `doneDate`(8-4, 법정기한 부록) | 신고일이 실제로 바뀌면 +1(8-4 상태 저장 규칙 그대로) |
| `interimPaymentDate` | 없음(입력 화면 없음, 시연 범위 밖) | — |

- revision은 수동 일정 화면이 들고 있는 **전체 스냅샷**(네 날짜·시각·추가 일정)을 지키는 값이다. 그 스냅샷에 없는 키는 PUT이 덮어쓰지 않으므로, 그런 키만 바꾸는 저장은 revision을 올리지 않는다. 공시가 화면이 조회마다 PATCH해도 열어 둔 일정 화면이 `409 SCHEDULE_CHANGED`가 되지 않는다.
- 어느 경로든 같은 사용자 행 잠금(`users ... for update`) 안에서 읽고 쓴다.

## GET /api/v1/contracts/current · 로그인 필요

- 8-3 본문 그대로. 계약 행이 없으면 모든 값이 null인 본문으로 200(404 아님). `currentPhase`는 8-3 판정(날짜 없으면 BEFORE), `updatedAt`은 마지막 저장 시각이며 없으면 null.
- 응답은 `Cache-Control: private, no-store`. 조회로 행을 만들지 않는다.

## PATCH /api/v1/contracts/current · 로그인 필요

본문은 JSON 객체. 보낸 키만 바꾸고 `null`이면 지운다. 빈 객체 `{}`는 아무것도 바꾸지 않고 현재 본문을 200으로 돌려준다.

| 키 | 형식 | 검증 |
| --- | --- | --- |
| `houseType` | `VILLA` `OFFICETEL` `APARTMENT` `HOUSE` | 그 밖은 `INVALID_FORMAT` |
| `leaseType` | `JEONSE` `MONTHLY` | 그 밖은 `INVALID_FORMAT`. 아래 "전세와 월세" |
| `deposit` · `monthlyRent` | 정수(원) | 문자열·소수·불리언은 `INVALID_FORMAT`, 0 미만 또는 1,000억 초과는 `OUT_OF_RANGE` |
| `moveInDate` | `YYYY-MM-DD` | 형식만 검사(이사일이 잔금일 앞서도 저장, 법정기한 부록대로 그대로 계산) |
| `leaseEndDate` | `YYYY-MM-DD` | 저장 후 값 기준 `contractDate`·`balanceDate` 중 있는 날짜보다 모두 뒤여야 한다(`OUT_OF_RANGE`). 둘 다 없으면 형식만 |
| `address` | 객체 통째로 교체 | 아래 |

- **다른 경로가 소유한 키는 받지 않는다**(위 표). 그 키나 모르는 키가 오면 `400 VALIDATION_FAILED`, `errors[].field`=그 키, `reason: INVALID_FORMAT`.
- 여러 칸이 틀리면 `errors[]`에 모두 담고 아무것도 저장하지 않는다.

### address

| 하위 키 | 필수 | 검증 |
| --- | --- | --- |
| `roadAddress` · `jibunAddress` | 필수 | 공백 제외 1~200자 |
| `admCd` | 필수 | 숫자 10자리 |
| `pnu` | 선택(null 허용) | 값이 있으면 숫자 19자리. 주소 검색(8-2)이 지번 형식 때문에 null을 줄 수 있다. null이면 pnu가 필요한 조회(건축물대장·공시가격)만 그 화면에서 조회 불가로 처리하고 저장은 한다 |
| `dong` | 선택 | 1~20자(숫자 아닌 값 허용, 3장) |
| `ho` | 선택 | 1~20자, 한글·영문·숫자·하이픈. 오피스텔 `A-101`을 받기 위해 숫자만으로 제한하지 않는다(3장·8-9). 숫자만인지는 조회 API가 각자 검사한다 |

- 주소 검색(8-2) 결과 항목을 프론트가 그대로 넣어 보내도 된다. 8-2의 나머지 키(`zipCode` `buildingName` `sigunguCd` `bjdongCd` `isMountain` `mainNo` `subNo` `lawdCd` `isMultiUnitHousing`)는 받되 저장하지 않는다. 8-3 응답의 6개 키만 저장·응답하며, 나머지는 계약 저장 이후 쓰는 곳이 없다(`sigunguCd`·`bjdongCd`·`lawdCd`는 `admCd`에서, 본번·부번은 `pnu`에서 다시 만들 수 있고, `zipCode`·`buildingName`·`isMultiUnitHousing`은 다시 만들 수 없지만 표시·대조에 쓰지 않는다). 그 밖의 하위 키는 `INVALID_FORMAT`(`field: address.<키>`). 서버가 주소를 다시 조회하지 않는다.
- **8-2 항목에는 `dong`·`ho`가 없다.** `address`는 통째로 바뀌므로, 프론트는 사용자가 입력한 동·호(또는 이미 저장된 값)를 항목에 합쳐 보낸다. 합치지 않고 보내면 동·호는 지워진다(서버는 이전 값을 이어 붙이지 않는다).

### 전세와 월세

- 저장 후 값 기준 `leaseType`이 `JEONSE`이면 `monthlyRent`는 null로 저장한다. 요청에서 `leaseType`을 `JEONSE`로 바꾸면 서버가 기존 월세를 지운다. `JEONSE`인데 요청에 0보다 큰 `monthlyRent`가 같이 오면 `400 VALIDATION_FAILED`(`field: monthlyRent`, `OUT_OF_RANGE`).
- 타임라인(임대차 신고 대상 판정)도 `JEONSE`이면 `monthlyRent`를 0으로 본다. 이 규칙 전에 저장된 행을 위한 이중 방어다.

## 잠금·저장

- 잠금 안에서 저장 후 값을 만들어 기존 값과 비교한다. **바뀐 값이 하나도 없으면 아무것도 쓰지 않는다**: 계약 행이 없을 때 `{}`·`{"deposit": null}`처럼 바뀌는 게 없는 요청은 행을 만들지 않고 빈 본문 200, 행이 있으면 `updatedAt`도 그대로다(재시도 안전).
- 바뀐 값이 있으면 `updatedAt`을 서버 Clock(Asia/Seoul)으로 기록한다. `revision`은 그대로다.
- 계약 행이 없고 바뀐 값이 있으면 행을 `revision = 1`로 만든다(V3 `revision >= 1`·`updated_at not null` 제약). 이때만 revision이 0 → 1이 되므로, 행이 없을 때 열어 둔 수동 일정 화면은 한 번 `409 SCHEDULE_CHANGED`를 받고 새로 불러온다. 덮어쓰지 않는 안전한 쪽이라 받아들인다.
- PATCH는 revision을 받지 않는다. 키 단위 부분 수정이라 마지막 요청이 그 키를 이긴다.
- 성공 응답은 GET과 같은 본문, `private, no-store`. 프론트는 성공 뒤 `GET /timeline`을 다시 부른다(법정 기한·적용 대상이 바뀜). 알림은 1분마다 그때 값으로 계산하므로(8-11) 다시 예약할 것이 없다.
- 401 `AUTH_REQUIRED`(세션 없음·탈퇴한 사용자). 남의 계약은 경로상 접근할 수 없다.

## 추출 확인 저장(8-5)의 키

`POST /schedule-extractions/{jobId}/confirm`은 후속 구현이다(첫 연결은 GPT 일정 추출 부록대로 수동 일정 PUT으로 저장). 구현할 때 `eventType`별로 위 소유 표를 따른다.

| `eventType` | 저장 | 규칙 |
| --- | --- | --- |
| `CONTRACT` `DOWN_PAYMENT` `BALANCE` `BROKER_FEE` | 해당 계약 날짜 | 수동 일정 PUT과 같은 검증·잠금, 바뀌면 revision +1 |
| `MOVE_IN` `LEASE_END` | `moveInDate`·`leaseEndDate` | 이 부록 PATCH와 같은 검증(`leaseEndDate` 범위 포함)·잠금, revision 그대로 |
| `OTHER` | `timeline_event`(`source: EXTRACTED`) | 기존 |
| `MOVE_IN_REPORT` `INTERIM_PAYMENT` | 저장하지 않음 | 후보 화면에서 법정 기한 "확인 필요" 표시용으로만 보여 준다. 신고한 날은 할 일 완료로만 기록한다. confirm에 오면 `400 VALIDATION_FAILED`(`field: items[i].eventType`) |

- 한 요청의 항목은 한 트랜잭션이다. 하나라도 검증에 걸리면 아무것도 저장하지 않는다.

## 테스트

- 부분 수정·null 삭제·빈 객체. 같은 값 재전송은 `updatedAt` 유지, 바뀌면 `updatedAt` 갱신. 어떤 PATCH도 기존 행의 revision을 바꾸지 않는다.
- 계약 행 없음 + `{}`·`{"deposit": null}` → 행을 만들지 않음. 계약 행 없음 + 실제 값 → revision 1로 생성.
- PATCH(금액·주소·이사일) 뒤 수동 일정의 이전 revision PUT이 **성공**한다(409 아님).
- 소유하지 않은 키·모르는 키·잘못된 enum·소수 금액·음수·상한 초과·주소 하위 키 오류가 400이고 아무것도 저장하지 않음.
- 주소: `pnu` null 저장 성공, `ho` `"A-101"`·`"1204"` 저장 성공, 8-2 항목 그대로(동·호 없음) 보내면 기존 동·호가 지워짐.
- `leaseEndDate`: `balanceDate` 없이 `contractDate`보다 앞 → 400, `balanceDate` 이하 → 400, 둘 다 없음 → 저장.
- 전세·월세: 월세 500,000 계약을 `{"leaseType":"JEONSE"}`로 바꾸면 `monthlyRent` null, `JEONSE` + `monthlyRent` 300,000 → 400.
- 비로그인 401, GET 빈 본문 200.

## 영향 범위

- 신규 마이그레이션 없음. V3 `contract`(`address` jsonb, `revision`) 사용 → **구현 선행 조건에 #77(V3·V4 선행 분리)을 포함**한다.
- 프론트 `UpdateContractRequest`는 PATCH가 받는 7개 키만 허용하도록 좁힌다(소유하지 않은 날짜 키를 넣으면 컴파일 오류). `ContractAddress.ho`는 문자열 그대로.
- 구현 PR #99의 `HO` 패턴·`pnu` 필수 검증·revision 증가·행 생성 규칙을 이 부록대로 고친다.
