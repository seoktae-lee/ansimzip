# 계약 중 타임라인

석태 담당 시안 **1·7·7-1**을 기존 디자인 토큰과 상단 고정 토글로 구현한다.

- 일반 `/timeline?phase=DURING`은 실제 `GET /timeline?phase=DURING`의 계약일·잔금일 요약, 상태, 내 일정을 표시한다. D-Day는 서버 값만 사용한다.
- DONE만 진행률에 포함한다. SKIPPED를 전체 완료로 세지 않으며 다음 할 일은 order가 빠른 TODO다.
- 로딩 중 상태를 TODO로 꾸며 보여 주지 않는다. 조회 실패 시 재조회 버튼과 마지막 데이터가 있으면 안내를 표시한다.
- 사용자 ID별 캐시와 요청 취소를 사용한다. 조회 전 실제 세션을 확인해 다른 계정 결과를 이전 사용자 캐시에 넣지 않는다.
- 상세의 명시적 저장 성공 뒤 해당 사용자 캐시를 무효화한다. 날짜 저장 후 화면에 돌아오거나 창을 다시 볼 때도 최신 값을 읽는다.
- 방문자도 템플릿을 실제 서버에서 읽지만 완료 저장에는 로그인이 필요하다. 방문자 localStorage·상태 동기화는 후속이다.
- 계약 전·후 화면은 동규형 담당 Placeholder다. 이번 API 첫 구현은 명시적 phase=DURING만 지원하며 phase 생략/다른 단계는 400이다(명세 PR #70). 법정기한/자동 등기부 재확인/알림은 아직 연결하지 않았다.
- 개발 `/timeline/preview`는 기존 고정 예시이며 실제 저장하지 않는다.

검증: 백엔드 100개, 프론트 모델 35개 테스트와 lint/format/TypeScript/build, 실제 Chrome 360·390px에서 합성회원의 PUT/GET/DB 상태 유지·실패/재시도·중복 방지·계정 변경·가로 넘침 없음 확인. 국세청 ACTIVE만 응답을 대체했고 상태 저장·조회는 실제 서버를 사용했다. 실제 휴대전화 확인은 석태님 후속이다.

frontend 폴더(Node 22 이상)에서 `node --experimental-strip-types --test tests/*.test.mjs`, `npm run lint`, `npm run build`로 검증한다. Windows도 같은 npm/Node 명령이다.
