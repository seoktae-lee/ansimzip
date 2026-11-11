# 구글 로그인 · API 부록 (2026-11-04)

석태 결정 · 동규 동의: 카카오와 **구글 계정 로그인**을 함께 제공한다. 메일 링크 방식(#53)은 쓰지 않는다. 메일 발송 업체 · 발송 한도 · 링크 토큰이 모두 필요 없어진다. API.md 2-2 · 8-1의 확장 명세이고, 구현은 카카오 로그인(#51)이 main에 들어간 뒤 별도 PR로 한다.

## 1. 회원

- 구글이 주는 고유 ID `sub`로만 회원을 구분한다. `users.google_sub`에 저장한다(V11). 구글 문서도 이메일이 아니라 `sub`를 식별자로 쓰라고 한다.
- 요청 범위(scope)는 **`openid` 하나**다. 이메일 · 이름 · 사진을 받지 않고 저장하지 않는다. 회원 식별에 이메일을 쓰지 않으므로 상세기획서의 "이메일(Gmail)을 사용" 문구보다 수집 항목이 적다.
- 닉네임은 카카오와 같은 기본값 `안심집 사용자`다.
- 카카오 · 구글 · 개발용 계정은 자동으로 합치지 않는다. 같은 사람이 둘 다 쓰면 계정이 두 개다. 계정 연결은 이번 범위 밖이다.
- `GET /me` 본문은 그대로다. 어느 수단으로 로그인했는지 내려주지 않는다.

```sql
-- V11. 카카오 · 개발용 회원에게는 없어서 null 을 허용한다. unique 는 null 끼리 겹쳐도 된다.
alter table users add column google_sub varchar(255) unique;
```

## 2. API

#### `GET /api/v1/auth/google/login?redirect=/timeline`

구글 로그인 화면으로 `302`. 카카오와 같은 규칙이다.

- `redirect`: 카카오의 `LoginRedirect`를 같이 쓴다. 같은 도메인 앱 경로만 허용하고, 아니면 `/timeline`.
- `state`: 카카오와 같다. 32바이트 난수, 5분, 브라우저 세션에 묶어 Redis에서 한 번만 소비한다. 키 접두어만 `ansimzip:oauth:google:`로 나눈다.
- `nonce`: `state`와 같이 저장하고 ID 토큰의 `nonce`와 비교한다.
- 구글에 보내는 값: `client_id` · `redirect_uri` · `response_type=code` · `scope=openid` · `state` · `nonce` · `prompt=select_account`(공용 기기에서 계정을 고를 수 있게).
- 인가 주소: `https://accounts.google.com/o/oauth2/v2/auth`

#### `GET /api/v1/auth/google/callback?code=…&state=…`

구글이 부른다. 성공하면 가입 또는 로그인 → `SESSION` 쿠키 → `redirect` 경로로 `302`.

- `https://oauth2.googleapis.com/token`에 서버에서 `code`를 보내 ID 토큰을 받는다. 프론트는 토큰을 다루지 않는다.
- ID 토큰 검사: `iss`(`https://accounts.google.com` 또는 `accounts.google.com`), `aud`(내 `client_id`), `exp`, `nonce`. 토큰 엔드포인트에서 TLS로 직접 받은 토큰이라 서명 검증은 생략한다(OpenID Connect Core 3.1.3.7).
- 가입은 카카오처럼 `insert … on conflict (google_sub) do nothing` 뒤 조회한다. 동시 요청이나 두 탭에서도 회원이 하나만 생긴다.
- 실패 · 사용자 취소 · 키 미설정은 모두 `/timeline?loginError=GOOGLE_FAILED`로 `302`. 카카오 `KAKAO_FAILED`와 같이 프론트가 로그인 시트를 열어 재시도를 안내한다.
- 응답에 `Cache-Control: no-store` · `Referrer-Policy: no-referrer`. 인가 코드 · 토큰 · `sub` · 구글 오류 본문은 로그에 남기지 않는다.

## 3. 탈퇴 · 세션 (#53 의견 답변)

- **모든 세션 정리**: 지금 세션 저장소는 회원별로 세션을 찾을 수 없다. `DELETE /me`가 "세션 전부 삭제"를 하려면 Spring Session Redis를 indexed 방식으로 바꾸고, 로그인 때 회원 ID를 principal 이름으로 넣어야 한다. 설정과 `SessionUser`는 `auth/`라 **석태가 `DELETE /me` 구현 전에 별도 PR로 바꾼다.** 정확한 설정 이름은 Spring Boot 4 문서로 구현 때 확인한다. 바꾸기 전에 만든 세션은 색인이 없어 찾을 수 없으니, 그 PR에 "기존 세션은 다시 로그인 필요"를 적는다(배포 전이라 영향 없음).
- **`DELETE /me` 순서** (구현 동규):
  1. 트랜잭션 안에서 `users` 행을 지운다. `contract` · `timeline_event` · `task_status` · `registry_check` · `push_subscription`이 `on delete cascade`로 같이 지워진다(푸시 구독은 [알림 부록](알림_API.md)).
  2. **커밋 뒤에** 그 회원의 세션을 모두 지운다. DB보다 먼저 지우면 DB 삭제가 실패했을 때 로그아웃만 되고 탈퇴는 안 된 상태가 된다.
  3. 지금 요청의 세션을 무효화하고 `SESSION` 쿠키를 만료시켜 `204`를 준다.
  - 2번이 실패해도 탈퇴는 성공으로 두고 로그만 남긴다. 남은 세션은 회원 행이 없어 `401`이고, `users.id`는 `bigserial`이라 번호를 다시 쓰지 않아 새 회원에게 붙지 않는다.
- **탈퇴와 로그인이 겹칠 때**: 별도 잠금(advisory lock)을 두지 않는다. 메일 토큰과 달리 소비할 일회용 자격이 서버에 없어서 지킬 대상이 없다.
  - 탈퇴 후 새로 구글 로그인을 끝내면 새 회원이다(재가입). 이전 데이터는 살아나지 않는다.
  - 로그인이 탈퇴보다 늦게 세션을 저장해 회원 없는 세션이 남으면, 기존 규칙대로 로그인 안 한 것으로 본다(`AuthService.me` → `401 AUTH_REQUIRED`). 계약 저장도 사용자 행 잠금에서 같은 오류를 낸다.

## 4. 화면

- 로그인 시트의 이메일 선택과 메일 발송 화면(`EmailLinkPanel` · `emailModel`)을 지우고 **구글로 계속하기** 버튼을 넣는다. 버튼은 구글 브랜딩 지침을 따른다(디자인시스템 토큰의 예외, 구현 PR에 적는다). 구글 화면에 이메일이 보여 받는다고 오해할 수 있으니 버튼 아래에 "구글 계정 이메일 · 이름은 받지 않아요"를 적는다.
- 시연 동결 전 구현 여부는 #51이 들어간 뒤 일정을 보고 정한다. 구현 전까지 일반 화면에는 지금처럼 동작하는 수단(카카오)만 눌리게 둔다.

**앱 내장 브라우저**

구글은 앱 내장 브라우저(WebView)의 로그인을 막는다(`disallowed_useragent`). 카카오톡으로 받은 링크를 카톡 안에서 열면 구글 버튼이 실패한다.

- 로그인 시트에서 User-Agent로 알려진 내장 브라우저(카카오톡 · 인스타그램 · 페이스북 · 네이버 앱 등)면 구글 버튼 대신 "Chrome이나 Safari에서 열어 주세요"와 주소 복사를 보여 준다. 카카오 버튼은 그대로 둔다.
- 카카오톡의 외부 브라우저 열기(`kakaotalk://web/openExternal`)는 구현 때 실기기로 확인하고 되면 쓴다.

## 5. 환경변수

`GOOGLE_CLIENT_ID` · `GOOGLE_CLIENT_SECRET` · `GOOGLE_REDIRECT_URI`. 비면 `GOOGLE_FAILED`로 처리하고 가짜 로그인을 만들지 않는다. 로컬 예시: `http://localhost:5173/api/v1/auth/google/callback`.

**석태 준비**: Google Cloud 콘솔에서 OAuth 클라이언트(웹)를 만들고 승인된 리디렉션 URI를 넣는다. 동의 화면이 "테스트" 상태면 등록한 계정만 로그인되니, 시연 전에 게시 상태와 확인 필요 여부를 콘솔에서 본다. 배포 도메인이 정해져야 운영 URI를 넣을 수 있다.

## 6. 구현 전 검증

- 단위: `state` 위조 · 재사용 · 만료, `nonce` · `aud` · `iss` · `exp` 불일치, `redirect` 외부 주소 거부, 구글 오류 · 취소 · 키 미설정 → `GOOGLE_FAILED`.
- 저장: 같은 `sub` 재로그인은 같은 회원, 동시 첫 로그인은 회원 1명, 카카오 · 개발용 회원 미변경, V11이 기존 회원을 보존.
- 실기기: 일반 브라우저 로그인과 복귀, 내장 브라우저 안내, **iPhone 홈 화면 앱(PWA)** 에서 구글을 다녀온 뒤 로그인 상태(아직 확인 못 함. 쿠키가 이어지지 않으면 안내를 추가한다. 카카오도 같이 본다).

참고: [Google OpenID Connect](https://developers.google.com/identity/openid-connect/openid-connect)
