-- 수동 일정 API 부록. 계약 메타데이터는 일괄 날짜 저장에서 덮어쓰지 않는다.
create table contract (
    id bigserial primary key,
    user_id bigint not null unique references users(id) on delete cascade,
    house_type varchar(20), lease_type varchar(20), deposit bigint, monthly_rent bigint,
    address jsonb,
    contract_date date, down_payment_date date, down_payment_time time,
    interim_payment_date date, balance_date date, move_in_date date, move_in_report_date date,
    broker_fee_date date, lease_end_date date, registry_check_date date,
    revision bigint not null check (revision >= 1),
    updated_at timestamptz not null
);
