-- 오피스텔 국세청 기준시가 (API.md 6장 · 8-9). 처음 V6으로 정했지만 V8~V12가 먼저 들어가 V13을 쓴다.
-- 데이터는 Flyway가 아니라 적재 명령(OfficetelLoadRunner)으로 넣는다. 파일 값(source_*)은 그대로 두고 조회할 때 변환표로 찾는다.
create table officetel_building (
    id             bigserial    primary key,
    notice_date    date         not null,
    source_no      bigint       not null,
    source_adm_cd  varchar(10)  not null,
    land_type      varchar(20)  not null,
    lot_main       varchar(10)  not null,
    lot_sub        varchar(10)  not null,
    -- 가,확정예정지번이거나 번지에 글자가 있으면 null (지번으로 찾지 못하고 건물명으로만 후보를 찾는다)
    source_pnu     varchar(19),
    building_name  varchar(200) not null,
    name_norm      varchar(200) not null,
    unique (notice_date, source_no)
);
create index officetel_building_pnu_idx on officetel_building(source_pnu, notice_date);
create index officetel_building_name_idx on officetel_building(source_adm_cd, name_norm);

-- 층까지 같아도 값이 다른 행이 파일에 있어 유니크 제약을 두지 않는다. 모든 값이 같은 중복만 적재할 때 지운다.
create table officetel_unit (
    id              bigserial     primary key,
    building_id     bigint        not null references officetel_building(id) on delete cascade,
    dong_raw        varchar(100)  not null,
    dong_norm       varchar(100)  not null,
    floor_type      varchar(20)   not null,
    floor_raw       varchar(20)   not null,
    ho_raw          varchar(100)  not null,
    ho_norm         varchar(100)  not null,
    price_per_m2    bigint        not null,
    exclusive_area  numeric(10,3) not null,
    shared_area     numeric(10,3)
);
create index officetel_unit_lookup_idx on officetel_unit(building_id, ho_norm, dong_norm);
