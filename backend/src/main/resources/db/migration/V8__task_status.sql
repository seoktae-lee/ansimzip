-- V5~7의 등기부·공시가·푸시 예약 번호를 피한다. 명세 #66, 구현 #65.
create table task_status (
    user_id bigint not null references users(id) on delete cascade,
    task_code varchar(40) not null check (task_code in (
        'REGISTRY_BEFORE_CONTRACT','DEPOSIT_RATIO','RENT_CONVERSION','DEFAULTER_LIST','LANDLORD_TAX',
        'LANDLORD_IDENTITY','PROXY_CHECK','AGENT_LICENSE','CONTRACT_LEDGER_MATCH','STANDARD_CLAUSE',
        'MOVE_IN_REPORT','LEASE_REPORT','REGISTRY_AFTER_MOVE_IN','DEPOSIT_GUARANTEE','RESIDENCE_CHANGE_REPORT'
    )),
    status varchar(10) not null check (status in ('TODO','DONE','SKIPPED')),
    updated_at timestamptz not null,
    primary key (user_id, task_code)
);
