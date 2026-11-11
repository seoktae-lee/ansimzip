# 웹 푸시 알림 · 시연 시계

API.md 8-11의 부록이다. 경로와 발송 시각(전날 20:00 · 당일 08:00)은 그대로 두고, 구현 전에 정해야 할 구독·발송·중복·개인정보·시연 규칙을 정한다. 담당 석태(`timeline/` 알림 패키지, `common/time`). 테이블은 V10(아래 저장 절). 내 정보의 알림 켜기/끄기(`PATCH /me`의 `notificationEnabled`)는 동규 화면이며, 서버 발송은 그 값을 읽기만 한다. 할 일의 `dueDate`·`isApplicable`은 [법정기한 부록](법정기한_타임라인_API.md)(#93) 계산을 그대로 쓰므로 **#93 다음에 머지**한다.


구글 로그인 V11보다 먼저 적용할 수 있도록 V10 테이블 생성은 독립 스키마 PR로 분리한다. 이 단계에서는 빈 테이블과 제약·인덱스만 추가하며 구독 API·알림 예약·발송은 실행하지 않는다. 웹 푸시 구현 #105는 같은 V10 SQL을 사용하고, 선행 스키마가 main에 들어간 뒤 최신 main을 반영한다. 이미 적용한 V10 파일은 수정하지 않는다.

## 구독

#### `GET /api/v1/push/public-key` → `200 { "publicKey": "<VAPID 공개키 base64url>" }`
- 로그인 불필요. 키를 프론트 빌드에 넣지 않고 서버에서 받는다(환경마다 키가 달라도 빌드 하나). `WEBPUSH_PUBLIC_KEY`가 비어 있으면 `503`이 아니라 `{ "publicKey": null }` → 화면은 "알림을 쓸 수 없는 환경" 안내.

#### `POST /api/v1/push/subscriptions` → `201` · `DELETE /api/v1/push/subscriptions` → `204`
```json
{ "endpoint": "https://fcm.googleapis.com/fcm/send/…", "keys": { "p256dh": "…", "auth": "…" } }
```
- 로그인 필요(401). 브라우저 `PushSubscription.toJSON()` 그대로 보낸다. `expirationTime` 같은 다른 키는 무시. DELETE 본문은 `{ "endpoint" }`.
- `p256dh`·`auth`는 base64url(200자 이하). `p256dh`는 P-256 비압축 공개키 65바이트(곡선 위 점), `auth`는 16바이트여야 한다. 아니면 `INVALID_FORMAT`.
- 같은 endpoint가 이미 있으면 키를 갱신하고 지금 사용자로 옮긴다(한 기기에서 계정을 바꾼 경우). 이때 그 구독의 **보내지 않은 발송 기록을 지운다**(이전 사용자의 할 일 이름이 새 사용자 기기에 뜨지 않게). 응답은 둘 다 `201`.
- 사용자당 최대 5개. 넘으면 가장 오래된 것을 지운다(기기 교체가 쌓이지 않게).
- DELETE는 내 구독만 지운다. 없어도 `204`(재시도 안전).
- 구독 API는 `notification_enabled`를 바꾸지 않는다. 켜고 끄는 화면 규칙은 아래 "알림 켜기 화면 규칙".

### endpoint 검증 (서버가 이 URL로 요청을 보내므로)

- 문자열 비교가 아니라 `java.net.URI`로 파싱한 결과로 검사한다. 파싱 실패는 `400 VALIDATION_FAILED`(`field: endpoint`). 아래 하나라도 어기면 같은 400이다.
- 2,048자 이하, scheme `https`, userinfo 없음(`fcm.googleapis.com@attacker.example` 거절), 포트는 없거나 443, fragment 없음, 호스트는 IP 리터럴이 아님.
- 호스트(소문자로 바꾼 뒤)는 아래 중 하나와 **정확히 같거나**, `*.` 항목은 **점 경계**로 끝나야 한다(`host.endsWith(".notify.windows.com")`, `evilnotify.windows.com`·`notify.windows.com.attacker.example` 거절).
  - `fcm.googleapis.com` (Chrome · Android) · `updates.push.services.mozilla.com` (Firefox) · `web.push.apple.com` (Safari · iOS) · `*.notify.windows.com` (Edge)
- 발송 HTTP 클라이언트는 **리다이렉트를 따라가지 않는다**(`Redirect.NEVER`). 3xx는 아래 응답 표대로 실패 처리.

### 알림 켜기 화면 규칙 (토글과 구독을 맞추기)

알림이 오려면 `notification_enabled = true`와 이 기기 구독이 **둘 다** 있어야 한다. 화면이 둘을 함께 맞춘다.

| 동작 | 화면이 하는 일 |
| --- | --- |
| 타임라인 알림 버튼(석태) | 권한 → 구독 → `POST /push/subscriptions` 성공 후, `notificationEnabled`가 false면 `PATCH /me { "notificationEnabled": true }` |
| 내 정보 토글 켜기(동규) | 이 기기 `pushManager.getSubscription()`이 없거나 권한이 없으면 알림 버튼과 같은 구독 흐름으로 보낸다(iPhone 탭이면 4-2 홈 화면 추가 안내). 구독이 끝난 뒤 `PATCH /me` true |
| 내 정보 토글 끄기 | `PATCH /me` false만. 구독은 남긴다(다시 켤 때 기기마다 다시 묻지 않게) |
| 앱 시작(로그인 상태, 권한 허용) | `getSubscription()`이 있으면 `POST`로 다시 등록(멱등, 계정이 바뀌었으면 옮겨짐). 없고 `notificationEnabled`가 true면 다시 구독해 `POST` |
| 로그아웃 | 세션이 살아 있을 때 `DELETE /push/subscriptions { endpoint }` → `subscription.unsubscribe()` → 로그아웃. 공용 기기에서 이전 사용자의 할 일 이름이 뜨지 않게 |
| 서비스워커 `pushsubscriptionchange` | 같은 공개키로 다시 구독해 `POST`(같은 출처라 쿠키가 실린다). 실패하거나 세션이 없으면 다음 앱 시작의 재등록이 맡는다. 옛 endpoint는 푸시 서비스가 404·410을 주면 서버가 지운다 |

## 발송

- 1분마다 확인한다. 예약 행을 미리 만들지 않고 **그때의 계약·할 일 상태로 계산**한다. 그래서 날짜·입주일·금액·완료 상태가 바뀌어도 다시 예약할 것이 없다. 이미 보낸 할 일은 다시 보내지 않고, 같은 슬롯에 새로 생긴 할 일은 아래 기록 단위 덕분에 따로 보낸다.
- 대상: `notification_enabled = true`이고 구독이 1개 이상인 사용자의 세 단계 할 일 중 `isApplicable: true` · `status: TODO` · `dueDate`가 있는 것.
- 슬롯: `dueDate` 전날 20:00(`EVE`), 당일 08:00(`DAY`). 슬롯 시각부터 **2시간 안에만** 보낸다. 서버가 그보다 오래 멈췄으면 그 슬롯은 건너뛴다(밤늦게·한참 지난 알림 방지). 슬롯과 창은 업무 시계(`Clock`, demo에서는 시연 시계)로 판단한다.

### 기록 단위와 상태

- 발송 기록은 **구독(기기) × 슬롯 × 할 일** 한 행이다(`unique(subscription_id, slot_at, task_code)`). 한 사용자의 Android·iPhone은 서로 따로 기록되므로 한쪽 실패가 다른 쪽에 영향을 주지 않는다.
- 상태: `PENDING`(보낼 것) → `SENT` 또는 `FAILED`(재시도 안 함·창 지남). 매분 작업은:
  1. 지금 창 안의 슬롯마다 대상 할 일을 계산하고, 각 구독에 대해 없는 행을 `PENDING`으로 넣는다(`on conflict do nothing`).
  2. `PENDING`이고 `next_attempt_at ≤ 지금`이며 lease가 없거나 지난 행을 구독·슬롯 단위로 **lease를 걸어 가져간다**(`lease_until = 지금 + 60초`, `update … returning`). 두 서버·두 번 실행이 같은 행을 동시에 보내지 않는다.
  3. 보내기 직전에 그 할 일들이 아직 대상인지(TODO·같은 dueDate) 다시 보고, 빠진 것은 행을 지운다. 남은 것이 없으면 보내지 않는다.
  4. 구독마다 한 번 보낸다(그 구독·슬롯의 남은 할 일을 하나로 묶음). 결과를 아래 응답 표대로 기록하고 lease를 푼다.
- 서버가 보낸 직후·기록 전에 멈추면 lease가 지난 뒤 다시 보낸다(최대 한 번 더 받을 수 있음). 알림이 아예 안 가는 것보다 낫다고 보고 받아들인다.
- lease·`next_attempt_at`·`created_at`·`sent_at`은 **실제 시간**(`Clock.systemUTC()`)으로 적는다. 시연 시계를 옮겨도 재시도·정리가 흔들리지 않게.
- 외부 전송은 트랜잭션·잠금 밖에서 한다. 가상 스레드라 `synchronized` 안에서 보내지 않는다(CLAUDE.md). 요청당 5초 타임아웃.

### 푸시 서비스 요청 헤더

- `TTL` = 슬롯 창이 끝날 때까지 남은 초(올림, 최소 60). RFC 8030 필수 헤더다. 꺼져 있던 폰이 창이 끝난 뒤(예: 다음 날) "내일 할 일"을 받지 않게 한다.
- `Urgency: high`. 하루 최대 두 번, 날짜가 정해진 할 일 안내라 Android 절전 모드에서 늦게 오지 않게 한다.
- `Content-Encoding: aes128gcm`, `Authorization: vapid t=…, k=…`(RFC 8291·8292).

### 응답 처리

| 응답 | 처리 |
| --- | --- |
| `201`·`200`·`202` | 그 행들 `SENT`, `sent_at` 기록 |
| `404`·`410` | 구독을 지운다(브라우저가 구독을 버림). 발송 기록은 cascade로 함께 지워진다 |
| `429`·`5xx`·타임아웃·연결 실패 | 재시도. `Retry-After`(초 또는 HTTP 날짜)가 있으면 그 시각, 없으면 1·2·4·8·16·30분(이후 30분) 뒤로 `next_attempt_at`. 다음 시도가 창 끝을 넘으면 `FAILED` |
| `400`·`403`·`413`·그 밖의 4xx·3xx | 재시도하지 않고 `FAILED`. 요청이 잘못됐거나(암호화·헤더) 키가 맞지 않는 것이라 같은 요청을 다시 보내도 같다. 로그에 상태 코드·푸시 서비스 호스트만 남긴다(endpoint 전체는 남기지 않음) |

- 백오프 덕분에 장애가 2시간 이어져도 한 구독·슬롯에 보내는 횟수는 8번 이하다.

## 알림 내용

```json
{ "title": "내일 할 일 3개", "body": "잔금 송금 후 전입신고 외 2개 · 효력은 신고 다음 날 0시부터", "url": "/timeline?phase=AFTER" }
```
- 묶음은 한 구독·한 슬롯의 남은 할 일 전부다. 계약일에는 계약 전 5개와 계약 중 5개가 모두 `contractDate`라 최대 10개가 한 알림에 묶인다.
- **대표 할 일**: 단계 BEFORE → DURING → AFTER 순, 같은 단계 안에서는 `order` 순으로 가장 앞의 것. 단계 순서가 실제로 할 순서와 같아서다.
- 제목: `EVE` "내일 할 일 N개", `DAY` "오늘 할 일 N개". 본문: 대표 할 일 이름(5장 이름 그대로). N이 2 이상일 때만 뒤에 " 외 N-1개"를 붙인다(1개면 이름만).
- 묶음에 `MOVE_IN_REPORT`·`RESIDENCE_CHANGE_REPORT`가 있으면 본문 끝에 " · 효력은 신고 다음 날 0시부터"를 붙인다(서비스 핵심 안내, 디자인시스템 6장).
- `url`은 대표 할 일 단계의 타임라인(`/timeline?phase=<단계>`). 서비스워커가 알림을 누르면 이 경로를 연다.
- **개인정보 없음**: 닉네임·주소·금액·집주인 정보를 넣지 않는다. 할 일 이름과 개수만. 내용은 푸시 표준 암호화로 보내지만 잠금 화면에 보이기 때문이다.
- 문구는 첫 구현에서 한국어만. 사용자 `language` 반영은 다국어 작업 때.
- 위험을 단정하는 문구("위험해요")를 쓰지 않는다.

## 시연 시계 (`demo` 프로필 + 시연 토큰)

- `PUT /api/v1/demo/clock` `{ "now": "2026-11-28T07:59:00+09:00" }` → `200 { "now": … }`: **이미 있는 `DemoClock`·`DemoClockController`(common/time)를 그대로 쓴다.** 그 시각부터 실제 시간처럼 흐른다. `now`는 필수이고 되돌리기는 서버 재시작.
- `POST /api/v1/demo/notify-now` → `200 { "sent": n }`. 1분을 기다리지 않고 지금 시각으로 발송 확인을 한 번 돌린다. **로그인한 호출자 본인만** 대상이다(다른 사용자에게 보내지 않음). 중복 방지 규칙은 그대로.
- 권한: 두 경로 모두 `X-Demo-Token` 헤더가 환경변수 `DEMO_ADMIN_TOKEN`과 같아야 한다(상수 시간 비교). 틀리거나 없으면 `404`(경로가 있다는 것도 알리지 않음). `DEMO_ADMIN_TOKEN`이 비어 있으면 `demo` 프로필이어도 두 경로를 등록하지 않는다. `notify-now`는 여기에 로그인(401)까지 필요하다.
- `demo` 프로필이 아니면 두 경로는 존재하지 않아 `404`. 바뀐 시계는 서버 전체에 적용되므로 시연 서버에서만 켠다. 토큰은 시연자 기기 브라우저에만 두고 저장소·노션에 올리지 않는다.
- 시계를 앞으로 옮겨 이미 보낸 슬롯을 다시 지나가도 발송 기록 때문에 다시 울리지 않는다. 기록 정리는 실제 시간 기준이라 시계를 먼 미래로 옮겨도 기록이 지워지지 않는다. 같은 장면을 반복 시연하려면 시연용 계정을 새로 만든다.

## 기기 조건 · 프론트 — Android·iPhone 둘 다 필수

**두 기기 모두에서 받아야 완료**다. 한쪽만 되는 구현은 머지하지 않는다.

| | Android | iPhone |
| --- | --- | --- |
| 최소 조건 | Chrome(또는 삼성 인터넷) 최신 | **iOS 16.4 이상 + 홈 화면에 추가한 웹 앱으로 열었을 때만** |
| 권한 요청 | 브라우저 탭에서 바로 | 홈 화면 앱 안에서만. Safari 탭에서는 `PushManager`가 없다 |
| 푸시 서버 | `fcm.googleapis.com` | `web.push.apple.com` |
| 화면 흐름 | (로그인) → 알림 버튼 → 권한 → 구독 | 알림 버튼 → (탭이면) 4-2 홈 화면 추가 안내 → 홈 화면 앱 열기 → **홈 화면 앱 안에서 로그인** → 알림 버튼 → 권한 → 구독 |

- **iPhone 홈 화면 앱은 Safari와 쿠키가 따로다.** Safari에서 로그인했어도 홈 화면 앱에서는 로그아웃 상태라 구독 `POST`가 401이 된다. 그래서 4-2 안내 문구에 "홈 화면 앱에서 한 번 더 로그인" 단계를 넣고, 알림 버튼은 비로그인이면 로그인부터 보낸다.
- 카카오 로그인이 홈 화면 앱 밖(Safari 화면)으로 나갔다가 앱으로 돌아와 세션이 남는지는 **실기기에서 확인해야 한다**(아래 목록). 돌아오지 않으면 대안(예: Safari에서 로그인한 상태로 짧은 기기 연결 코드를 받아 앱에서 입력)을 따로 명세한다. 대안은 확인 결과를 보고 정하며 이 부록 범위가 아니다.
- 공통: 서비스워커(`/sw.js`)가 `push`를 받아 알림을 띄우고 `notificationclick`에서 `url`을 연다(이미 열린 창이 있으면 그 창으로 이동). 웹 앱 매니페스트(`display: standalone`, `start_url: /timeline`, 아이콘 `logo-512.png`·`apple-touch-icon.png`)를 추가한다. 매니페스트·서비스워커가 없으면 iPhone은 홈 화면 앱이어도 푸시를 못 받는다.
- **권한 요청은 사용자가 버튼을 누른 그 처리 안에서만** 한다(페이지 열자마자 묻지 않음). iPhone은 사용자 동작 밖에서 요청하면 무시한다. 거절하면 다시 묻지 않고 설정 안내만.
- **푸시를 받으면 항상 알림을 띄운다**(`userVisibleOnly: true`). 조용히 넘기면 브라우저가 구독을 끊을 수 있다(특히 iPhone). 내용이 없는 푸시를 보내지 않는다.
- iPhone 판정: `navigator.standalone` 또는 `matchMedia('(display-mode: standalone)')`가 거짓이고 iOS면 4-2 안내. iOS 16.4 미만은 "이 기기에서는 알림을 받을 수 없어요" + 타임라인 D-Day는 그대로 볼 수 있다고 안내.
- `WEBPUSH_SUBJECT`는 `mailto:` 또는 `https://` 주소여야 한다. Apple 푸시 서버는 `localhost` 같은 값이면 거절한다.
- 웹 푸시는 `https`(또는 `localhost`)에서만 동작한다. 같은 Wi-Fi의 `http://<맥 IP>` 주소로는 두 기기 모두 구독할 수 없으므로 실기기 확인은 HTTPS 시연 서버(11/16 배포)에서 한다.
- 화면: 4-1 알림 미리보기 · 4-2 홈 화면 추가 · 4-4 웹 푸시. 진입은 타임라인의 알림 버튼(석태). 내 정보의 토글은 동규.

### 실기기 확인 목록 (구현 PR 체크리스트)

- [ ] Android Chrome: 로그인 → 권한 → 구독 → `notify-now`로 수신 → 알림 누르면 해당 단계 타임라인
- [ ] iPhone Safari 탭: 알림 버튼이 4-2 안내로 이어짐(권한 창 안 뜸)
- [ ] iPhone 홈 화면 앱: **앱 안에서 카카오 로그인 → 앱으로 돌아와 로그인 유지**(안 되면 대안 명세로)
- [ ] iPhone 홈 화면 앱: 권한 → 구독 → 수신(잠금 화면 포함) → 알림 누르면 앱이 해당 화면으로
- [ ] 두 기기 모두 같은 슬롯에서 한 번씩, 알림 끔이면 둘 다 안 옴
- [ ] 한 기기만 꺼 두었다가 창 안에 켜면 그 기기만 늦게 받음, 창이 지난 뒤 켜면 안 받음(TTL)
- [ ] 로그아웃 후 그 기기에 안 옴, 구독 해제 후 안 옴

## 저장 (V10)

```
push_subscription      id, user_id(FK cascade), endpoint(unique, varchar 2048), p256dh, auth, created_at, updated_at
notification_delivery  id, subscription_id(FK push_subscription cascade), user_id(FK users cascade),
                       slot_at timestamptz, task_code varchar(40),
                       status(PENDING|SENT|FAILED), attempts int, next_attempt_at timestamptz,
                       lease_until timestamptz null, last_http_status int null,
                       created_at timestamptz, sent_at timestamptz null,
                       unique(subscription_id, slot_at, task_code), index(status, next_attempt_at)
```
- 두 테이블을 **V10** 하나로 만든다. 6장은 V7로 예약했지만 이미 V8(`task_status`)을 적용한 실행 DB가 있어 V7을 뒤늦게 넣으면 Flyway 검증이 실패한다(out-of-order는 켜지 않는다, #77). V7은 비워 둔다. V9는 먼저 머지되는 #95의 `task_status` 제약 갱신(`RENT_CONVERSION`)이 쓴다. 할 일 코드 외 개인정보 없음.
- `notification_delivery`는 `created_at`이 **실제 시간** 30일 지난 행을 같은 1분 작업에서 지운다.

## 외부 의존성 · 환경변수

- `WEBPUSH_PUBLIC_KEY`·`WEBPUSH_PRIVATE_KEY`·`WEBPUSH_SUBJECT`(`mailto:` 연락처), `DEMO_ADMIN_TOKEN`(시연 서버만, 아무 긴 랜덤 문자열). `.env.example`에는 이름만.
- 키 만들기(Node 내장 crypto만 사용, 한 번 만들어 `.env`에 넣는다. 개인키는 공유·커밋 금지):
  ```bash
  node -e "const c=require('crypto');const k=c.generateKeyPairSync('ec',{namedCurve:'prime256v1'});const p=k.publicKey.export({format:'jwk'});const b=s=>Buffer.from(s,'base64url');console.log('WEBPUSH_PUBLIC_KEY='+Buffer.concat([Buffer.from([4]),b(p.x),b(p.y)]).toString('base64url'));console.log('WEBPUSH_PRIVATE_KEY='+k.privateKey.export({format:'jwk'}).d)"
  ```
- 전송은 `PushSender` 인터페이스 뒤에 두고 `FakePushSender`(키 없을 때·테스트)를 같이 만든다(9장 규칙). 암호화(RFC 8291 aes128gcm)·VAPID(RFC 8292 ES256)는 **외부 라이브러리 없이 JDK로 구현**하고 RFC 8291 5장 예시 값과 같은 암호문이 나오는지 테스트한다. 그래서 `build.gradle.kts`는 고치지 않는다. 공용 파일은 `application.yml`(키 매핑)·`.env.example`(이름만)만 고친다.

## 테스트

- 슬롯 계산: 전날 20:00·당일 08:00, KST 자정 경계, 2시간 창의 시작(포함)·끝(제외), 서버가 3시간 멈춘 뒤 건너뜀.
- 묶음·제목·본문: 1개면 "외 0개" 없음, 2개 이상 "외 N-1개", 익일 0시 문구, 계약일 슬롯에 BEFORE·DURING 섞이면 대표는 BEFORE order 1·`url`은 BEFORE, 개인정보가 본문에 없음.
- 대상 제외: 알림 끔·구독 없음·DONE·SKIPPED·비대상·날짜 없음. 보내기 직전에 DONE이 되면 그 할 일은 빠짐.
- 기록: 같은 슬롯 두 번 실행해도 한 번, 시계를 뒤로 돌렸다 다시 지나가도 한 번, 20:00에 보낸 뒤 20:30에 같은 슬롯 할 일이 새로 생기면 그 할 일만 한 번 더, 두 작업이 동시에 돌아도 lease 때문에 한 번, lease 걸린 채 멈춘 행은 lease가 지난 뒤 재시도.
- 기기별: Android 201·iPhone 503이면 Android는 SENT, iPhone만 재시도해 받음.
- 응답: 404·410 구독 삭제, 429 `Retry-After: 120`(초)·HTTP 날짜 형식 존중, 5xx 백오프 간격·창 끝 넘으면 FAILED, 400·403·413·3xx 재시도 없음, 장애 2시간에 시도 8번 이하.
- 헤더: `TTL`이 남은 창 초(최소 60), `Urgency: high`.
- 정리: 시연 시계를 40일 뒤로 옮겨도 기록이 지워지지 않고, 실제 시간 30일 지난 행만 지워짐.
- 구독 검증: `http`·IP 호스트·포트 8443·userinfo(`fcm.googleapis.com@attacker.example`)·`evilnotify.windows.com`·`notify.windows.com.attacker.example`·긴 endpoint는 400. `fcm.googleapis.com`·`web.push.apple.com`·`wns2-xx.notify.windows.com`은 허용. 발송 클라이언트가 3xx를 따라가지 않음.
- 구독: 같은 endpoint 다른 사용자로 이동 시 PENDING 기록 삭제, 5개 초과 시 오래된 것 삭제, 비로그인 401, DELETE 멱등.
- 시연: demo 아닌 프로필 404, 토큰 없음·틀림 404, `DEMO_ADMIN_TOKEN` 비어 있으면 404, `notify-now`가 호출자 본인에게만 보냄.
