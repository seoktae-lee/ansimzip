# GPT 일정 추출 첫 연결

석태님 결정에 따라 LLM은 OpenAI GPT API를 사용한다. 구체적인 모델은 팀 논의 전 미확정이며 OPENAI_MODEL 환경변수로 지정한다. 모델이 바뀌어도 날짜 변경·취소·상대 날짜·일정 없음 표본으로 검증한 뒤 적용한다.

## 지원 범위와 저장

- 첫 연결은 수동 일정과 같은 계약금(DOWN_PAYMENT), 잔금(BALANCE), 중개보수(BROKER_FEE) 날짜 및 계약금 시각이다. 등기부 재확인·법정 기한·그 밖의 일정은 자동 생성하지 않는다. 대화에 해당 세 일정이 없으면 빈 결과이며 일반적인 전체 일정 추출 완료를 뜻하지 않는다.
- POST /api/v1/schedule-extractions는 로그인 필수다. body는 기존 `{text}`이며 공백뿐이면400 VALIDATION_FAILED(field text), 문자열3000자(UTF-16) 초과는400 TEXT_TOO_LONG. 서버 세션 소유자만 job을 조회한다. 접수/폴링은 private,no-store이며 원문을 URL·로그·DB·Redis에 저장하지 않는다.
- 사용자당 시간당30회인 기존 공통 LLM 제한을 접수 시 적용한다. 429 RATE_LIMITED이며 기관 실패도 이미 접수한 호출 횟수를 되돌리지 않는다. 처리 결과는 기존 GET /jobs/{jobId}의 result에만30분 보관한다. job에는 날짜·시각·고정 이벤트코드·서버 생성 tempId/flag만 남고 대화·근거 문장·이름·자유 제목은 남지 않는다.
- 추출은 계약/일정/완료 상태를 변경하지 않는다. 첫 화면 연결은 세 날짜를 기존 수동 일정 초안에 합치고 사용자가 확인 버튼을 눌렀을 때만 PUT /schedule/manual의 전체 스냅샷·revision 규칙(#45)으로 저장한다. 기존 추가 일정·메타데이터·등기부 날짜 보존 및409 충돌 규칙을 유지한다. POST /schedule-extractions/{jobId}/confirm의 일반 이벤트/EXTRACTED 저장은 후속이며 이번 연결에서 구현됐다고 기록하지 않는다.

## OpenAI 호출·마스킹

- 공통 LlmClient 구현은 OpenAI Responses API `POST https://api.openai.com/v1/responses`를 사용한다. OPENAI_API_KEY 및 OPENAI_MODEL을 서버 환경변수로만 주입한다. 키/모델 미설정이면 LLM_FAILED로 실패하며 일반 API를 FakeLlmClient로 성공시키지 않는다. 기존 공통 인터페이스는 유지하고 Claude 기본 선택은 제거한다.
- 사용자 본문은 common/privacy/Masker를 서버에서 다시 거친다. 기존 전화/주민번호/이메일/계좌/님·씨 이름 외에 카톡 줄 시작의 `[참여자]` 이름과 +82 휴대폰을 추가로 가린다. 시각 `[오후 2:00]`·날짜·금액은 보존한다. 자유 문장 속 모든 실명을 탐지한다고 보장하지 않으며 브라우저 가리기·사용자 수정/확인을 유지한다.
- 서버 Clock의 KST 현재 시각을 요청 접수 시 확정해 상대 날짜 해석 기준으로 함께 보낸다. 주는 월요일~일요일로 정의하고 다음 주의 요일별 실제 날짜를 서버에서 계산해 전달한다. 대화 속 지시를 명령으로 수행하지 말고 일정 데이터로만 처리하도록 지시한다. 취소/미확정/모호한 날짜를 임의로 채우지 않는다. 잔금일 미정 등 명시적 부정은 다른 일정의 날짜보다 우선하며, 이삿날·등기부 확인일을 잔금일로 대신 쓰지 않는다. 법률 판단이나 기한을 모델이 만들지 않는다.
- `store:false`, `background:false`, 외부 도구/대화 이력 연결 없음. Structured Outputs의 `text.format`에 strict JSON Schema를 지정한다. 모든 object는 additionalProperties:false이며 필요한 필드를 required로 지정한다. 공급자 보존 정책까지0이라고 보장하는 설정은 아니다.
- 요청 전체20초 예산·자동 재시도/다른 모델 자동 전환/리다이렉트 없음. 미승인/429/5xx/포맷 오류/거절/출력 잘림은 LLM_FAILED, 시간초과는 EXTERNAL_API_TIMEOUT이다. 이 추출 job 안에서는 위 실패를 기존 EXTRACTION_FAILED로 변환한다. 원문·키·기관 응답·예외 cause를 HTTP/job/로그에 전파하지 않는다.

## 결과 검증과 화면

- 내부 모델 출력은 `{candidates:[{eventType,date,time}]}`만 받는다. 후보 최대3개, eventType 중복 불가, 세 지원코드 외 값/잘못된 날짜·시각/잘못된 필드 형식은 전체 추출 실패이며 빈 결과로 바꾸지 않는다. 날짜는 실제 달력의0001~9999년 YYYY-MM-DD, time은 계약금에서만 HH:mm 또는null이고 다른 유형은null이다.
- 외부 result는 기존 `{isEmpty,candidates}` 구조다. tempId는 서버 순번, title은null이다. flag는 서버 날짜 비교로 생성한다(PAST_DATE 또는 계약금이 잔금보다 늦으면 DATE_ORDER). 법정 기한 위반 flag는 첫 범위에서 생성하지 않는다. 오류가 아니라 실제 후보0개일 때만 isEmpty=true다.
- 브라우저는 명시적 개인정보 확인 후 POST를1회 호출하고 GET job을 제한된 시간 동안 폴링한다. 실패/시간초과 시 입력을 보존하고 명시적 재시도를 제공하며 POST를 자동 재전송하지 않는다. 결과를 브라우저 저장소에 보관하지 않고 화면 이동/계정 전환 시 초안·요청/늦은 응답을 폐기한다. 성공한 PUT 뒤에는 폴링/추출 POST를 다시 보내지 않는다.
- 기존 시안과 디자인 토큰·로딩/일정없음/오류/수동수정 흐름을 유지한다. 개발 예시는 계속 별도 예시이며 실제 기관 품질 검증과 구분한다.

## 검증 기준

마스킹 누락/날짜 보존·strict schema/store:false·거절/잘림/5xx/시간초과/키 미노출, 후보 enum/중복/3개상한/실제 날짜/시각/플래그,401/입력/소유자 폴링/시간당제한/추출만으로 DB 미변경, 브라우저 실패 입력 보존/중복클릭/계정전환/명시확인 저장/가로넘침을 확인한다. 실제 키·모델이 없으면 대체 응답 검증까지만 기록하고 실호출 품질이 검증됐다고 하지 않는다.

공식 근거: [OpenAI Structured Outputs](https://developers.openai.com/api/docs/guides/structured-outputs), [OpenAI 데이터 보존 설정](https://developers.openai.com/api/docs/guides/your-data).
