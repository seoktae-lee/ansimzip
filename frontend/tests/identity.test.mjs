import assert from "node:assert/strict";
import { test } from "node:test";
import {
    checkOwnerName,
    ownerNameError,
    readOwnerMatch,
    formatOwnerIssuedAt,
    OwnerSessionChanged,
} from "../src/features/tasks/identityModel.ts";
const matched = { ownerNameMatch: "MATCHED", registryCheckId: 7, issuedAt: "2026-11-06T16:00:00Z" };

test("이름은 공백·100자 경계를 검증하고 내부 공백/유니코드를 추측해 바꾸지 않는다", async () => {
    assert.equal(ownerNameError(" \n "), "REQUIRED");
    assert.equal(ownerNameError("가".repeat(100)), undefined);
    assert.equal(ownerNameError("가".repeat(101)), "TOO_LONG");
    let sent;
    const value = await checkOwnerName(
        "  테 스 트  ",
        1,
        {
            session: async () => ({ id: 1 }),
            match: async (name) => {
                sent = name;
                return matched;
            },
        },
        new AbortController().signal,
    );
    assert.equal(sent, "테 스 트");
    assert.deepEqual(value, matched);
});

test("응답의 코드·결과 ID·열람 시각 모순을 완료 가능한 일치로 받아들이지 않는다", () => {
    for (const value of [
        null,
        {},
        { ...matched, ownerNameMatch: "NOT_PROVIDED" },
        { ...matched, registryCheckId: null },
        { ...matched, registryCheckId: -1 },
        { ...matched, issuedAt: "unknown" },
        { ...matched, ownerNameMatch: "NO_REGISTRY" },
    ])
        assert.throws(() => readOwnerMatch(value));
    assert.deepEqual(
        readOwnerMatch({ ownerNameMatch: "NO_REGISTRY", registryCheckId: null, issuedAt: null }),
        { ownerNameMatch: "NO_REGISTRY", registryCheckId: null, issuedAt: null },
    );
    assert.equal(readOwnerMatch({ ...matched, issuedAt: null }).issuedAt, null);
    assert.equal(
        readOwnerMatch({ ...matched, ownerNameMatch: "NOT_MATCHED" }).ownerNameMatch,
        "NOT_MATCHED",
    );
});

test("열람 시각은 기기 시간대와 관계없이 한국 날짜·시각이다", () => {
    assert.match(formatOwnerIssuedAt(matched.issuedAt, "ko"), /11\. 7\./);
    assert.match(formatOwnerIssuedAt(matched.issuedAt, "ko"), /01:00/);
});

test("전송 전 로그아웃·계정 전환이면 이름 POST를 하지 않는다", async () => {
    for (const current of [null, { id: 2 }]) {
        let posts = 0;
        await assert.rejects(
            checkOwnerName(
                "테스트",
                1,
                {
                    session: async () => current,
                    match: async () => {
                        posts++;
                        return matched;
                    },
                },
                new AbortController().signal,
            ),
            (error) => error instanceof OwnerSessionChanged && error.current === current,
        );
        assert.equal(posts, 0);
    }
});

test("POST 뒤 계정이 달라졌으면 이전 계정 결과를 노출하지 않는다", async () => {
    let checks = 0;
    await assert.rejects(
        checkOwnerName(
            "테스트",
            1,
            { session: async () => ({ id: ++checks }), match: async () => matched },
            new AbortController().signal,
        ),
        OwnerSessionChanged,
    );
});

test("전송 전 취소되면 이름 POST가 없고 늦은 POST 응답도 폐기한다", async () => {
    const first = new AbortController();
    let posts = 0;
    await assert.rejects(
        checkOwnerName(
            "테스트",
            1,
            {
                session: async () => {
                    first.abort();
                    return { id: 1 };
                },
                match: async () => {
                    posts++;
                    return matched;
                },
            },
            first.signal,
        ),
        { name: "AbortError" },
    );
    assert.equal(posts, 0);
    const second = new AbortController();
    await assert.rejects(
        checkOwnerName(
            "테스트",
            1,
            {
                session: async () => ({ id: 1 }),
                match: async () => {
                    second.abort();
                    return matched;
                },
            },
            second.signal,
        ),
        { name: "AbortError" },
    );
});

test("전송 실패를 자동 재시도하지 않으며 다시 누르면 독립적으로 확인한다", async () => {
    let calls = 0;
    const requests = {
        session: async () => ({ id: 1 }),
        match: async () => {
            calls++;
            if (calls === 1) throw new Error("unavailable");
            return matched;
        },
    };
    await assert.rejects(checkOwnerName("테스트", 1, requests, new AbortController().signal));
    assert.equal(calls, 1);
    assert.equal(
        (await checkOwnerName("테스트", 1, requests, new AbortController().signal)).ownerNameMatch,
        "MATCHED",
    );
    assert.equal(calls, 2);
});
