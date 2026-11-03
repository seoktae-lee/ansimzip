-- 웹 푸시 구독과 발송 기록 (docs/알림_API.md). V7은 V8을 먼저 적용한 DB 때문에 비워 두고, V9는 먼저 머지되는 #95가 쓴다.
create table push_subscription (
    id         bigserial     primary key,
    user_id    bigint        not null references users(id) on delete cascade,
    -- 서버가 이 주소로 요청하므로 허용한 푸시 서비스 호스트만 저장한다(서비스에서 검사).
    endpoint   varchar(2048) not null unique,
    p256dh     varchar(200)  not null,
    auth       varchar(200)  not null,
    created_at timestamptz   not null,
    updated_at timestamptz   not null
);
create index push_subscription_user_idx on push_subscription(user_id);

-- 기기(구독) × 슬롯 × 할 일 한 행. 한 기기 실패가 다른 기기에 번지지 않고, 같은 슬롯에 새로 생긴 할 일만 따로 보낼 수 있다.
-- lease·next_attempt_at·created_at·sent_at 은 실제 시각(시연 시계를 옮겨도 재시도·정리가 흔들리지 않게). 할 일 코드 외 개인정보 없음.
create table notification_delivery (
    id               bigserial   primary key,
    subscription_id  bigint      not null references push_subscription(id) on delete cascade,
    user_id          bigint      not null references users(id) on delete cascade,
    slot_at          timestamptz not null,
    task_code        varchar(40) not null,
    status           varchar(10) not null check (status in ('PENDING','SENT','FAILED')),
    attempts         int         not null default 0,
    next_attempt_at  timestamptz not null,
    lease_until      timestamptz,
    last_http_status int,
    created_at       timestamptz not null,
    sent_at          timestamptz,
    unique (subscription_id, slot_at, task_code)
);
create index notification_delivery_pending_idx on notification_delivery(status, next_attempt_at);
