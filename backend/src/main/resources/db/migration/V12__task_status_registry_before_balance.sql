-- 계약 후 할 일 1번 REGISTRY_BEFORE_BALANCE(#139) 추가. V8·V9는 이미 적용한 DB가 있어 고치지 않고 제약만 바꾼다.
alter table task_status drop constraint task_status_task_code_check;
alter table task_status add constraint task_status_task_code_check check (task_code in (
    'REGISTRY_BEFORE_CONTRACT','DEPOSIT_RATIO','RENT_CONVERSION','DEFAULTER_LIST','LANDLORD_TAX',
    'LANDLORD_IDENTITY','PROXY_CHECK','AGENT_LICENSE','CONTRACT_LEDGER_MATCH','STANDARD_CLAUSE',
    'REGISTRY_BEFORE_BALANCE','MOVE_IN_REPORT','LEASE_REPORT','REGISTRY_AFTER_MOVE_IN','DEPOSIT_GUARANTEE','RESIDENCE_CHANGE_REPORT'
));
