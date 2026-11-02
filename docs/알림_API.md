# 웹 푸시 알림 · 시연 시계

API.md 8-11의 부록이다. 경로와 발송 시각(전날 20:00 · 당일 08:00)은 그대로 두고, 구현 전에 정해야 할 구독·발송·중복·개인정보·시연 규칙을 정한다. 담당 석태(`timeline/` 알림 패키지, `common/time`). 테이블은 V9(아래 저장 절). 내 정보의 알림 켜기/끄기(`PATCH /me`의 `notificationEnabled`)는 동규 화면이며 이 부록은 그 값을 읽기만 한다.

## 구독

#### `GET /api/v1/push/public-key` → `200 { "publicKey": "<VAPID 공개키 base64url>" }`
- 로그인 불필요. 키를 프론트 빌드에 넣지 않고 서버에서 받는다(환경마다 키가 달라도 빌드 하나). `WEBPUSH_PUBLIC_KEY`가 비어 있으면 `503`이 아니라 `{ "publicKey": null }` → 화면은 "알림을 쓸 수 없는 환경" 안내.

#### `POST /api/v1/push/subscriptions` → `201` · `DELETE /api/v1/push/subscriptions` → `204`
```json
{ "endpoint": "https://fcm.googleapis.com/fcm/send/…", "keys": { "p256dh": "…", "auth": "…" } }
```
- 로그인 필요(401). 브라우저 `PushSubscription.toJSON()` 그대로 보낸다. `expirationTime` 같은 다른 키는 무시.
- **endpoint 허용 호스트**: 서버가 이 URL로 요청을 보내므로 아래 푸시 서비스만 받는다. 그 밖은 `400 VALIDATION_FAILED`(`field: endpoint`). `https`만, 2,048자 이하.
  - `fcm.googleapis.com` (Chrome · Android) · `updates.push.services.mozilla.com` (Firefox) · `web.push.apple.com` (Safari · iOS) · `*.notify.windows.com` (Edge)
- `p256dh`·`auth`는 base64url(200자 이하). `p256dh`는 P-256 비압축 공개키 65바이트(곡선 위 점), `auth`는 16바이트여야 한다. 아니면 `INVALID_FORMAT`.
- 같은 endpoint가 이미 있으면 키를 갱신하고 지금 사용자로 옮긴다(한 기기에서 계정을 바꾼 경우). 응답은 둘 다 `201`.
- 사용자당 최대 5개. 넘으면 가장 오래된 것을 지운다(기기 교체가 쌓이지 않게).
- DELETE는 내 구독만 지운다. 없으면도 `204`(재시도 안전).
- 구독은 `notification_enabled`를 바꾸지 않는다. 끄기는 내 정보 토글, 기기별 해제는 DELETE.

## 발송

- 1분마다 서버 Clock(Asia/Seoul) 기준으로 확인한다. 예약 행을 미리 만들지 않고 **그때의 계약·할 일 상태로 계산**한다. 그래서 날짜·입주일·금액·완료 상태가 바뀌면 따로 다시 예약할 것이 없다.
- 대상: `notification_enabled = true`이고 구독이 1개 이상인 사용자의 세 단계 할 일 중 `isApplicable: true` · `status: TODO` · `dueDate`가 있는 것(법정기한 부록 계산 그대로).
- 슬롯: `dueDate` 전날 20:00(`EVE`), 당일 08:00(`DAY`). 슬롯 시각부터 **2시간 안에만** 보낸다. 서버가 그보다 오래 멈췄으면 그 슬롯은 건너뛴다(밤늦게·한참 지난 알림 방지).
- **묶음**: 같은 사용자·같은 슬롯의 할 일은 알림 하나로 묶는다(계약 중 5개가 모두 계약일이라 5번 울리지 않게).
- **중복 방지**: `notification_delivery(user_id, slot_at)` 유니크. 먼저 행을 넣고 보낸다. 서버 재시작·시연 시계 왕복·두 번 실행돼도 같은 슬롯은 한 번. 모든 구독에 일시 실패(5xx·타임아웃)하면 행을 지워 2시간 창 안에서 다시 시도한다.
- 푸시 서비스가 `404`·`410`을 주면 그 구독을 지운다(브라우저가 구독을 버린 것).
- 외부 전송은 트랜잭션·잠금 밖에서 한다. 가상 스레드라 `synchronized` 안에서 보내지 않는다(CLAUDE.md). 요청당 5초 타임아웃.

## 알림 내용

```json
{ "title": "내일 할 일 3개", "body": "전입신고 외 2개 · 효력은 신고 다음 날 0시부터", "url": "/timeline?phase=AFTER" }
```
- 제목: `EVE` "내일 할 일 N개", `DAY` "오늘 할 일 N개". 본문: order가 가장 빠른 할 일 이름 + "외 N-1개".
- 묶음에 `MOVE_IN_REPORT`·`RESIDENCE_CHANGE_REPORT`가 있으면 본문 끝에 "효력은 신고 다음 날 0시부터"를 붙인다(서비스 핵심 안내, 디자인시스템 6장).
- `url`은 그 할 일 단계의 타임라인. 서비스워커가 알림을 누르면 이 경로를 연다.
- **개인정보 없음**: 닉네임·주소·금액·집주인 정보를 넣지 않는다. 할 일 이름과 개수만. 내용은 푸시 표준 암호화로 보내지만 잠금 화면에 보이기 때문이다.
- 문구는 첫 구현에서 한국어만. 사용자 `language` 반영은 다국어 작업 때.
- 위험을 단정하는 문구("위험해요")를 쓰지 않는다.

## 시연 시계 (`demo` 프로필에서만)

- `PUT /api/v1/demo/clock` `{ "now": "2026-11-28T07:59:00+09:00" }` → `200 { "now": … }`: **이미 있는 `DemoClock`·`DemoClockController`(common/time)를 그대로 쓴다.** 그 시각부터 실제 시간처럼 흐른다. `now`는 필수이고 되돌리기는 서버 재시작.
- `POST /api/v1/demo/notify-now` → `200 { "sent": n }`. 1분을 기다리지 않고 지금 시각으로 발송 확인을 한 번 돌린다(중복 방지 규칙 그대로).
- 두 경로는 `demo` 프로필에서만 등록한다. 다른 프로필에서는 존재하지 않아 `404`. `notify-now`는 로그인 필요. 바뀐 시계는 서버 전체(모든 사용자)에 적용되므로 시연 서버에서만 켠다.
- 시계를 앞으로 옮겨 이미 보낸 슬롯을 다시 지나가도 `notification_delivery` 때문에 다시 울리지 않는다. 같은 장면을 반복 시연하려면 시연용 계정을 새로 만든다.

## 기기 조건 · 프론트 — Android·iPhone 둘 다 필수

**두 기기 모두에서 받아야 완료**다. 한쪽만 되는 구현은 머지하지 않는다.

| | Android | iPhone |
| --- | --- | --- |
| 최소 조건 | Chrome(또는 삼성 인터넷) 최신 | **iOS 16.4 이상 + 홈 화면에 추가한 웹 앱으로 열었을 때만** |
| 권한 요청 | 브라우저 탭에서 바로 | 홈 화면 앱 안에서만. Safari 탭에서는 `PushManager`가 없다 |
| 푸시 서버 | `fcm.googleapis.com` | `web.push.apple.com` |
| 화면 흐름 | 알림 버튼 → 권한 → 구독 | 알림 버튼 → (탭이면) 4-2 홈 화면 추가 안내 → 홈 화면 앱에서 다시 알림 버튼 → 권한 → 구독 |

- 공통: 서비스워커(`/sw.js`)가 `push`를 받아 알림을 띄우고 `notificationclick`에서 `url`을 연다(이미 열린 창이 있으면 그 창으로 이동). 웹 앱 매니페스트(`display: standalone`, `start_url: /timeline`, 아이콘 `logo-512.png`·`apple-touch-icon.png`)를 추가한다. 매니페스트·서비스워커가 없으면 iPhone은 홈 화면 앱이어도 푸시를 못 받는다.
- **권한 요청은 사용자가 버튼을 누른 그 처리 안에서만** 한다(페이지 열자마자 묻지 않음). iPhone은 사용자 동작 밖에서 요청하면 무시한다. 거절하면 다시 묻지 않고 설정 안내만.
- **푸시를 받으면 항상 알림을 띄운다**(`userVisibleOnly: true`). 조용히 넘기면 브라우저가 구독을 끊을 수 있다(특히 iPhone). 내용이 없는 푸시를 보내지 않는다.
- iPhone 판정: `navigator.standalone` 또는 `matchMedia('(display-mode: standalone)')`가 거짓이고 iOS면 4-2 안내. iOS 16.4 미만은 "이 기기에서는 알림을 받을 수 없어요" + 타임라인 D-Day는 그대로 볼 수 있다고 안내.
- `WEBPUSH_SUBJECT`는 `mailto:` 또는 `https://` 주소여야 한다. Apple 푸시 서버는 `localhost` 같은 값이면 거절한다.
- 웹 푸시는 `https`(또는 `localhost`)에서만 동작한다. 같은 Wi-Fi의 `http://<맥 IP>` 주소로는 두 기기 모두 구독할 수 없으므로 실기기 확인은 HTTPS 주소(임시 터널 또는 시연 서버)로 한다. 터널을 쓰면 개발용 로그인이 바깥에 열리므로 격리 DB로만, 확인 직후 닫는다.
- 화면: 4-1 알림 미리보기 · 4-2 홈 화면 추가 · 4-4 웹 푸시. 진입은 타임라인의 알림 버튼(석태). 내 정보의 토글은 동규.

### 실기기 확인 목록 (구현 PR 체크리스트)

- [ ] Android Chrome: 권한 → 구독 → `notify-now`로 수신 → 알림 누르면 해당 단계 타임라인
- [ ] iPhone Safari 탭: 알림 버튼이 4-2 안내로 이어짐(권한 창 안 뜸)
- [ ] iPhone 홈 화면 앱: 권한 → 구독 → 수신(잠금 화면 포함) → 알림 누르면 앱이 해당 화면으로
- [ ] 두 기기 모두 같은 슬롯에서 한 번만, 알림 끔이면 둘 다 안 옴
- [ ] 구독 해제 후 안 옴

## 저장 (V9)

```
push_subscription      id, user_id(FK cascade), endpoint(unique, varchar 2048), p256dh, auth, created_at, updated_at
notification_delivery  id, user_id(FK cascade), slot_at timestamptz, task_codes text[], sent_at, unique(user_id, slot_at)
```
- 두 테이블을 **V9** 하나로 만든다. 6장은 V7로 예약했지만 이미 V8(`task_status`)을 적용한 실행 DB가 있어 V7을 뒤늦게 넣으면 Flyway 검증이 실패한다(out-of-order는 켜지 않는다, #77). V7은 비워 둔다. 할 일 이름·개수 외 개인정보 없음.
- `notification_delivery`는 30일 지난 행을 같은 1분 작업에서 지운다.

## 외부 의존성 · 환경변수

- `WEBPUSH_PUBLIC_KEY`·`WEBPUSH_PRIVATE_KEY`·`WEBPUSH_SUBJECT`(`mailto:` 연락처). `.env.example`에는 이름만.
- 키 만들기(Node 내장 crypto만 사용, 한 번 만들어 `.env`에 넣는다. 개인키는 공유·커밋 금지):
  ```bash
  node -e "const c=require('crypto');const k=c.generateKeyPairSync('ec',{namedCurve:'prime256v1'});const p=k.publicKey.export({format:'jwk'});const b=s=>Buffer.from(s,'base64url');console.log('WEBPUSH_PUBLIC_KEY='+Buffer.concat([Buffer.from([4]),b(p.x),b(p.y)]).toString('base64url'));console.log('WEBPUSH_PRIVATE_KEY='+k.privateKey.export({format:'jwk'}).d)"
  ```
- 전송은 `PushSender` 인터페이스 뒤에 두고 `FakePushSender`(키 없을 때·테스트)를 같이 만든다(9장 규칙). 암호화(RFC 8291 aes128gcm)·VAPID(RFC 8292 ES256)는 **외부 라이브러리 없이 JDK로 구현**하고 RFC 8291 5장 예시 값과 같은 암호문이 나오는지 테스트한다. 그래서 `build.gradle.kts`는 고치지 않는다. 공용 파일은 `application.yml`(키 매핑 3줄)·`.env.example`(이름만)만 고친다.

## 테스트

- 슬롯 계산: 전날 20:00·당일 08:00, KST 자정 경계, 2시간 창의 시작(포함)·끝(제외), 서버가 3시간 멈춘 뒤 건너뜀.
- 묶음·제목·본문·익일 0시 문구, 개인정보가 본문에 없는지.
- 대상 제외: 알림 끔·구독 없음·DONE·SKIPPED·비대상·날짜 없음.
- 중복: 같은 슬롯 두 번 실행, 시계를 뒤로 돌렸다 다시 지나감, 일시 실패 후 재시도, 404/410 구독 삭제.
- 구독: 허용 밖 호스트·http·긴 endpoint 400, `fcm.googleapis.com`·`web.push.apple.com` 둘 다 허용, 같은 endpoint 다른 사용자로 이동, 5개 초과 시 오래된 것 삭제, 비로그인 401, DELETE 멱등.
- 한 사용자가 Android·iPhone 두 구독을 가질 때 같은 슬롯 알림이 두 기기에 한 번씩.
- demo 경로가 다른 프로필에서 404.
