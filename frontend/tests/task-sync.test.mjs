import assert from "node:assert/strict";
import { test } from "node:test";
import { taskSyncBody } from "../src/features/timeline/taskSyncModel.ts";

test("비로그인 완료 상태를 동기화 본문으로 바꾸고 모양이 틀린 항목은 뺀다", () => {
    const body = taskSyncBody({
        DEPOSIT_RATIO: { status: "DONE", updatedAt: "2026-11-01T20:00:00+09:00" },
        DEFAULTER_LIST: { status: "SKIPPED", updatedAt: "2026-11-02T09:00:00.000Z" },
        AGENT_LICENSE: { status: "DONE" },
        PROXY_CHECK: "DONE",
        LANDLORD_TAX: null,
    });
    assert.deepEqual(body, {
        statuses: [
            { taskCode: "DEPOSIT_RATIO", status: "DONE", updatedAt: "2026-11-01T20:00:00+09:00" },
            {
                taskCode: "DEFAULTER_LIST",
                status: "SKIPPED",
                updatedAt: "2026-11-02T09:00:00.000Z",
            },
        ],
    });
});

test("보낼 것이 없으면 null이라 서버를 부르지 않는다", () => {
    assert.equal(taskSyncBody(null), null);
    assert.equal(taskSyncBody({}), null);
    assert.equal(taskSyncBody([]), null);
    assert.equal(taskSyncBody("x"), null);
    assert.equal(taskSyncBody({ A: { status: 1, updatedAt: "x" } }), null);
});

test("서버 한도(100개)를 넘기지 않는다", () => {
    const stored = Object.fromEntries(
        Array.from({ length: 150 }, (_, i) => [
            `CODE_${i}`,
            { status: "DONE", updatedAt: "2026-11-01T00:00:00Z" },
        ]),
    );
    assert.equal(taskSyncBody(stored).statuses.length, 100);
});
