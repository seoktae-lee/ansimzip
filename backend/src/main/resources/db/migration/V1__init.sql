-- 스키마 시작점. 실제 도메인 테이블은 설계 확정 후 V2 부터 추가한다.
-- 파일명 규칙: V<번호>__<설명>.sql  (언더스코어 두 개)
-- 한 번 머지된 마이그레이션 파일은 절대 수정하지 않는다. 항상 새 번호로 추가한다.

create table if not exists app_meta (
    key        varchar(64) primary key,
    value      varchar(255) not null,
    updated_at timestamptz  not null default now()
);

insert into app_meta (key, value) values ('schema_initialized', 'true')
    on conflict (key) do nothing;
