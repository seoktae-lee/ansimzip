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

-- 같은 사용자·같은 슬롯은 한 번만 보낸다(재시작·시연 시계 왕복 대비). 할 일 코드 외 개인정보 없음.
create table notification_delivery (
    id         bigserial   primary key,
    user_id    bigint      not null references users(id) on delete cascade,
    slot_at    timestamptz not null,
    task_codes text[]      not null,
    sent_at    timestamptz,
    unique (user_id, slot_at)
);
