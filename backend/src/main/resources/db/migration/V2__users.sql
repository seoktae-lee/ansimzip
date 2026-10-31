-- 사용자 (docs/API.md 6장). 실명은 저장하지 않는다 — 닉네임만.
-- kakao_id 는 local 프로필 dev-login 사용자에게 없어서 null 을 허용한다. unique 는 null 끼리 겹쳐도 된다.
create table users (
    id                   bigserial    primary key,
    kakao_id             bigint       unique,
    nickname             varchar(20)  not null,
    is_foreigner         boolean      not null default false,
    language             varchar(2)   not null default 'ko',
    notification_enabled boolean      not null default true,
    onboarded_at         timestamptz,
    created_at           timestamptz  not null,
    updated_at           timestamptz  not null,
    constraint users_language_check check (language in ('ko', 'en', 'zh', 'vi', 'ja'))
);
