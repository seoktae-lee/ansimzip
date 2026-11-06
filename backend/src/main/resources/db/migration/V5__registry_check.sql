-- 등기부 확인 결과 (API.md 6장 · 8-7). 원본 PDF · 집주인 실명 · 주소 · 근저당권자는 저장하지 않는다.
-- 잔금 전 · 전입 다음 날 확인이 계약 전 결과와 비교할 값만 남긴다.
create table registry_check (
    id bigserial primary key,
    user_id bigint not null references users(id) on delete cascade,
    purpose varchar(20) not null
        check (purpose in ('BEFORE_CONTRACT', 'BEFORE_BALANCE', 'AFTER_MOVE_IN')),
    issued_at timestamptz,
    pending_application boolean not null,
    has_trust boolean not null,
    -- 이름은 HMAC 해시만. 공동 소유면 여러 개
    owner_name_hashes text[] not null,
    owner_name_match varchar(20) not null
        check (owner_name_match in ('MATCHED', 'NOT_MATCHED', 'NOT_PROVIDED')),
    -- 본문이 없는 PDF(요약만)는 알 수 없어서 null
    owner_transfer_receipt_nos text[],
    mortgage_count integer not null,
    max_claim_total bigint not null,
    address_matched boolean not null,
    mortgage_source_mismatch boolean not null,
    restriction_source_mismatch boolean not null,
    -- 부동산 고유번호 HMAC. 잔금 전 · 전입 다음 날은 같은 집의 계약 전 결과와만 비교한다. 못 읽으면 null
    property_key_hash varchar(64),
    created_at timestamptz not null
);
create index registry_check_user_purpose on registry_check(user_id, purpose, id desc);
create index registry_check_user_property on registry_check(user_id, purpose, property_key_hash, id desc);

create table registry_entry (
    id bigserial primary key,
    registry_check_id bigint not null references registry_check(id) on delete cascade,
    kind varchar(30) not null
        check (kind in ('MORTGAGE', 'SEIZURE', 'PROVISIONAL_SEIZURE', 'AUCTION', 'LEASEHOLD_REGISTRATION')),
    section varchar(3) not null check (section in ('GAP', 'EUL')),
    rank_no varchar(20),
    receipt_date date,
    receipt_no varchar(20),
    -- 근저당만. 못 읽으면 null
    max_claim_amount bigint,
    sort_order integer not null
);
create index registry_entry_check on registry_entry(registry_check_id);
