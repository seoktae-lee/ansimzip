# 건축물대장 실제 조회

API.md 8-6 보완. 근거: [공공데이터포털 15134735](https://www.data.go.kr/data/15134735/openapi.do)의 표제부/전유공용면적 공식 Swagger 및 실제 HTTP200 응답(2026-11-01). 외부 경로 `https://apis.data.go.kr/1613000/BldRgstHubService/getBrTitleInfo`, `getBrExposPubuseAreaInfo`. `serviceKey`는 기존 DATA_GO_KR_API_KEY(Decoding) 재사용. 새 키/유료 호출 없음.

## 요청·응답

- GET /api/v1/building-ledgers: 비로그인 가능. pnu 필수(앞10자리 법정동코드 + 대지구분1/2 + 본번4 + 부번4). dong/ho 선택, 각각50자 이내·제어문자 불가. 잘못된 입력은 400 VALIDATION_FAILED(field pnu/dong/ho).
- pnu에서 sigunguCd 앞5, bjdongCd 다음5, platGbCd는 PNU 1→0/2→1, bun/ji는 뒤8자리를 각각4자리로 변환한다. 도로명 건물번호를 대신 쓰거나 주소 문자열에서 재추정하지 않는다.
- 기존 buildingName/mainPurpose/detailPurpose/approvalDate/unit/isUnitFound 유지. `checkedAt`은 요청 처리 시각(KST OffsetDateTime), `unitMatchStatus`는 아래 값. 날짜는 유효한 useAprDay(YYYYMMDD)만 ISO 날짜, 빈 값은 null.
- 표제부의 bldNm/mainPurpsCdNm/etcPurps/useAprDay를 일반 정보에 매핑한다. 호실 purpose는 전유행의 etcPurps(없으면 mainPurpsCdNm), exclusiveArea는 해당 전유행의 area(BigDecimal). 공용면적/연면적/층 전체 면적을 전용면적으로 바꾸지 않는다.

| unitMatchStatus | 의미 |
| --- | --- |
| MATCHED | 정확한 동의 표제부1행 + 정확한 동·호의 전유·주건축물1행 + 양의 유효 면적 확인. 이때만 isUnitFound=true, unit 제공 |
| NOT_FOUND | 표제부 또는 정확한 동·호의 전유행 없음. 건물 자체가 없다고 단정하지 않는다 |
| AMBIGUOUS | 같은 동의 표제부 또는 같은 동·호의 전유행 여러 개. 임의 첫 행/면적 합계 사용 금지 |
| NOT_REQUESTED | ho가 없어 호실 대조를 요청하지 않음 |
| INCOMPLETE | 정확한 전유행은 있으나 면적 등 필요한 값이 비어 확인 불가 |

- MATCHED 이외는 unit=null/isUnitFound=false. 하나로 정한 표제부가 있을 때만 일반 정보를 제공한다. 오류/키 부족을 NOT_FOUND로 바꾸지 않는다.
- 동·호 비교는 앞뒤 공백/NFC와 마지막 동·호 접미사만 정리한다. 숫자 앞0/층/문자동을 추정·삭제하지 않는다. dong 생략은 동명칭이 빈 행만 대상으로 한다. 같은 호가 다른 동에 있다고 대신 선택하지 않는다.
- 면적은 exposPubuseGbCd=1(전유), mainAtchGbCd=0(주건축물)만 대상으로 한다(실응답 코드명 전유/주건축물 확인). 다가구·복층·여러 전유행은 첫 범위에서 합산/호실 추정하지 않고 미확인으로 둔다. 표제부가 없거나 호실을 확정할 수 없어도 소유자 정보는 만들지 않는다.

## 외부 조회·실패

- 외부 요청은 공식 _type=json을 사용한다. 정상 JSON의 item 1건 객체/여러건 배열과 명시적 빈 items를 구분한다. XML 응답·오류도 안전하게 파싱한다(DTD·외부 엔티티 금지). 포맷마다 동일한 코드·페이지 검증을 적용한다. resultCode=00·명시적 totalCount=0만 빈 결과다. 인증 오류 XML/HTML/잘못된 필드·페이지/비정상 결과는 502 EXTERNAL_API_FAILED.
- 페이지당1000건을 요청하되 기관이 100건 등으로 제한하면 응답 numOfRows(1~1000)를 실제 페이지 크기로 사용한다(2026-11-01 실호출 확인). 같은 작업의 모든 페이지에서 크기·총건수가 일관돼야 하며, 작업별 총10000행 이하만 모두 읽는다. totalCount가 한도를 넘거나 페이지 합계/일관성이 맞지 않으면 502로 중단한다. 전체를 못 읽고 앞부분만으로 MATCHED/NOT_FOUND를 반환하지 않는다. 대규모 단지 조회량 개선은 후속이다.
- 표제부와 면적 조회 전체에 5초 예산. 초과는 504 EXTERNAL_API_TIMEOUT. 키 미설정/미승인/연결 실패는 502. 키가 들어 있는 URI·기관 오류 원문·예외 cause를 응답/로그로 넘기지 않는다. 리다이렉트도 따르지 않는다.
- DB/Redis/파일/브라우저 저장소에 대장·응답을 저장하지 않는다. HTTP private/no-store, 프론트 query는 흐름 동안 메모리만 사용하고 gcTime=0, 외부 이동/주소 변경/계정 변경 시 폐기한다. 조회 성공으로 할 일/계약을 자동 저장하지 않는다.

## 화면

시안11-0/11의 기존 주소·계약 입력→비교표를 유지한다. 요청에는 선택한 주소의 pnu와 동·호만 보내며 계약서 면적·용도·이름은 보내지 않는다. 로딩/실패·재시도/없음·모호함·불완전 상태와 원본 확인 안내를 제공한다. 수정 시 이전 결과를 다른 주소·호실에 적용하지 않고 늦은 결과를 무시한다.

소유자 대조와 등기부 날짜는 동규형의 등기부 연결 전까지 NO_REGISTRY/null이다. 따라서 대장 일부가 일치해도 전체 확인 완료를 열지 않는다. 기존 명시적 나중에 하기 저장은 유지한다. JUSO_API_KEY 미설정 시 주소 검색은 기존 예시이며 실제 검색 검증 완료로 기록하지 않는다. 개발 미리보기의 예시와 일반 경로의 실제 조회를 구분한다.
