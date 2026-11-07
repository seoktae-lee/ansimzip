-- 안심집 (AnsimZip) 시연용 시드 데이터 (Demo Seed Data)
-- 2026 본선 발표 및 시연 시 원클릭으로 초기화/적재하는 스크립트

BEGIN;

-- 예약 ID를 다른 회원이 쓰고 있으면 삭제하지 않고 전체 시드를 중단한다.
DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM users u
        WHERE (id IN (1, 2) AND (
            nickname <> CASE id WHEN 1 THEN '민준' ELSE '응우옌' END
            OR kakao_id IS NOT NULL OR to_jsonb(u)->>'google_sub' IS NOT NULL
        )) OR (nickname IN ('민준', '응우옌') AND id NOT IN (1, 2))
    ) OR EXISTS (SELECT 1 FROM registry_check WHERE id = 1001 AND user_id <> 1) THEN
        RAISE EXCEPTION '시연 예약 ID 또는 닉네임이 기존 데이터와 충돌합니다. 별도 시연 DB를 사용하세요.';
    END IF;
END $$;
DELETE FROM users WHERE id IN (1, 2);

-- 2. 시연 사용자 생성 (devLogin이 kakao_id IS NULL인 사용자를 조회하므로 NULL로 설정)
-- 민준 (자립준비청년, 20세, 한국인)
INSERT INTO users (id, kakao_id, nickname, is_foreigner, language, notification_enabled, onboarded_at, created_at, updated_at)
VALUES (1, NULL, '민준', false, 'ko', true, NOW(), NOW(), NOW());

-- 응우옌 (외국인 유학생, 23세, 베트남)
INSERT INTO users (id, kakao_id, nickname, is_foreigner, language, notification_enabled, onboarded_at, created_at, updated_at)
VALUES (2, NULL, '응우옌', true, 'vi', true, NOW(), NOW(), NOW());

-- ID 시퀀스 동기화
SELECT setval('users_id_seq', (SELECT GREATEST(MAX(id), 2) FROM users));

-- 3. 민준의 계약 정보 (은평구 구산동 벽산홈타운 502호)
INSERT INTO contract (
    user_id, house_type, lease_type, deposit, monthly_rent, address,
    contract_date, down_payment_date, down_payment_time,
    interim_payment_date, balance_date, move_in_date, move_in_report_date,
    broker_fee_date, lease_end_date, registry_check_date,
    revision, updated_at
) VALUES (
    1,
    'VILLA',
    'JEONSE',
    80000000,
    NULL,
    '{"roadAddress": "서울특별시 은평구 구산동 12-34", "jibunAddress": "서울특별시 은평구 구산동 12-34", "dong": null, "ho": "502호", "admCd": "1138010500"}'::jsonb,
    '2026-11-22',
    '2026-11-23',
    '14:00:00',
    NULL,
    '2026-12-06',
    '2026-12-06',
    '2026-12-06',
    '2026-12-06',
    '2028-12-05',
    '2026-11-20',
    1,
    NOW()
);

-- 응우옌도 같은 입주일을 사용해 15일 기한을 검증한다. 신고 상태는 아직 TODO다.
INSERT INTO contract (user_id, contract_date, balance_date, move_in_date, move_in_report_date,
    deposit, monthly_rent, lease_type, revision, updated_at)
VALUES (2, '2026-11-22', '2026-12-06', '2026-12-06', '2026-12-06', 50000000, 0, 'JEONSE', 1, NOW());

-- 4. 민준의 타임라인 할 일 상태
-- 계약 전 단계(등기부, 공시가, HUG 명단)는 완료된 상태로 시연 시작
INSERT INTO task_status (user_id, task_code, status, updated_at) VALUES
(1, 'REGISTRY_BEFORE_CONTRACT', 'DONE', NOW()),
(1, 'DEPOSIT_RATIO', 'DONE', NOW()),
(1, 'RENT_CONVERSION', 'TODO', NOW()),
(1, 'DEFAULTER_LIST', 'DONE', NOW()),
(1, 'LANDLORD_TAX', 'TODO', NOW()),
(1, 'LANDLORD_IDENTITY', 'TODO', NOW()),
(1, 'PROXY_CHECK', 'SKIPPED', NOW()),
(1, 'AGENT_LICENSE', 'TODO', NOW()),
(1, 'CONTRACT_LEDGER_MATCH', 'TODO', NOW()),
(1, 'STANDARD_CLAUSE', 'TODO', NOW()),
(1, 'MOVE_IN_REPORT', 'TODO', NOW()),
(1, 'LEASE_REPORT', 'TODO', NOW()),
(1, 'REGISTRY_AFTER_MOVE_IN', 'TODO', NOW()),
(1, 'DEPOSIT_GUARANTEE', 'TODO', NOW()),
(1, 'RESIDENCE_CHANGE_REPORT', 'SKIPPED', NOW());

-- 5. 계약 전 등기부 1회차 분석 결과
-- 임대인 홍길동(단독 소유), 근저당 1건 (신한은행 채권최고액 1억 2,000만 원)
-- 해시는 seed-demo.mjs가 서버와 같은 NAME_HASH_SECRET으로 계산해 psql 변수로 전달한다.
INSERT INTO registry_check (
    id, user_id, purpose, issued_at, pending_application, has_trust,
    owner_name_hashes, owner_name_match, owner_transfer_receipt_nos,
    mortgage_count, max_claim_total, address_matched,
    mortgage_source_mismatch, restriction_source_mismatch,
    property_key_hash, created_at
) VALUES (
    1001,
    1,
    'BEFORE_CONTRACT',
    '2026-11-20T10:00:00+09:00'::timestamptz,
    false,
    false,
    ARRAY[:'demo_owner_hash'],
    'MATCHED',
    ARRAY['제10293호'],
    1,
    120000000,
    true,
    false,
    false,
    :'demo_property_hash',
    '2026-11-20T10:00:00+09:00'::timestamptz
);

-- 을구 근저당권 1건
INSERT INTO registry_entry (
    registry_check_id, kind, section, rank_no, receipt_date, receipt_no, max_claim_amount, sort_order
) VALUES (
    1001,
    'MORTGAGE',
    'EUL',
    '1',
    '2024-03-15',
    '제12345호',
    120000000,
    1
);

SELECT setval('registry_check_id_seq', GREATEST((SELECT MAX(id) FROM registry_check), (SELECT last_value FROM registry_check_id_seq)));

COMMIT;
