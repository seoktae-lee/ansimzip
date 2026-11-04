create table timeline_event (
    id bigserial primary key,
    user_id bigint not null references users(id) on delete cascade,
    client_key varchar(100),
    kind varchar(30), event_type varchar(30) not null,
    source varchar(20) not null check (source in ('USER', 'EXTRACTED')),
    title varchar(120) not null, date date not null, time time,
    sort_order integer not null default 0,
    unique(user_id, client_key)
);
create index timeline_event_user_source on timeline_event(user_id, source);
