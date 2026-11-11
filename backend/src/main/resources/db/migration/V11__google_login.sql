-- 카카오·개발 계정은 null 유지. 로그인 수단끼리 자동으로 회원을 합치지 않는다.
alter table users add column google_sub varchar(255) unique;
