// 실행: node --experimental-strip-types --test tests/before-timeline.test.mjs
import assert from "node:assert/strict";
import { test } from "node:test";
import {
    getBeforePosition,
    getBeforeTimeline,
    resolveTaskOwner,
    statusesFromServer,
    withStoredStatus,
} from "../src/features/before/beforeTimelineModel.ts";

test("저장값이 없으면 정해진 순서의 5개이고 첫 항목이 현재 할 일이다", () => {
    const { rows, doneCount, totalCount } = getBeforeTimeline(null);
    assert.deepEqual(
        rows.map((row) => row.taskCode),
        [
            "REGISTRY_BEFORE_CONTRACT",
            "DEPOSIT_RATIO",
            "RENT_CONVERSION",
            "DEFAULTER_LIST",
            "LANDLORD_TAX",
        ],
    );
    assert.deepEqual(
        rows.map((row) => row.order),
        [1, 2, 3, 4, 5],
    );
    assert.equal(doneCount, 0);
    assert.equal(totalCount, 5);
    assert.equal(rows.filter((row) => row.isCurrent).length, 1);
    assert.equal(rows[0].isCurrent, true);
});

test("전월세 전환율 말고는 상세 화면으로 들어갈 수 있다", () => {
    const ready = getBeforeTimeline(null).rows.filter((row) => row.isReady);
    assert.deepEqual(
        ready.map((row) => row.taskCode),
        ["REGISTRY_BEFORE_CONTRACT", "DEPOSIT_RATIO", "DEFAULTER_LIST", "LANDLORD_TAX"],
    );
});

test("완료 상태를 반영하고 다음 TODO 를 현재 할 일로 옮긴다", () => {
    const { rows, doneCount } = getBeforeTimeline({
        REGISTRY_BEFORE_CONTRACT: { status: "DONE" },
        DEPOSIT_RATIO: { status: "SKIPPED" },
        RENT_CONVERSION: { status: "DONE" },
    });
    assert.equal(doneCount, 2);
    assert.equal(rows.find((row) => row.isCurrent)?.taskCode, "DEFAULTER_LIST");
});

test("먼저 할 일은 준비 중을 건너뛰고 누를 수 있는 다음 할 일로 간다", () => {
    const { rows } = getBeforeTimeline({ REGISTRY_BEFORE_CONTRACT: { status: "DONE" } });
    const current = rows.find((row) => row.isCurrent);
    const firstReadyTodo = rows.find((row) => row.status === "TODO" && row.isReady);
    assert.equal(current?.taskCode, firstReadyTodo?.taskCode);
    assert.equal(current?.isReady, true);
});

test("누를 수 있는 할 일을 다 하면 준비 중 카드에 먼저 할 일을 붙이지 않는다", () => {
    const stored = Object.fromEntries(
        getBeforeTimeline(null)
            .rows.filter((row) => row.isReady)
            .map((row) => [row.taskCode, { status: "DONE" }]),
    );
    const { rows } = getBeforeTimeline(stored);
    assert.equal(
        rows.some((row) => row.isCurrent),
        false,
    );
    assert.equal(
        rows.some((row) => row.status === "TODO"),
        true,
    );
});

test("SKIPPED 는 완료 수에 넣지 않는다", () => {
    assert.equal(getBeforeTimeline({ DEFAULTER_LIST: { status: "SKIPPED" } }).doneCount, 0);
});

test("알 수 없는 저장값은 완료로 보이지 않는다", () => {
    const { rows, doneCount } = getBeforeTimeline({ DEFAULTER_LIST: { status: "HACKED" } });
    assert.equal(doneCount, 0);
    assert.equal(rows.find((row) => row.taskCode === "DEFAULTER_LIST")?.status, "TODO");
});

test("다른 단계의 완료 상태는 세지 않는다", () => {
    assert.equal(getBeforeTimeline({ MOVE_IN_REPORT: { status: "DONE" } }).doneCount, 0);
});

test("상세 화면 상단 번호는 목록 순서로 계산한다", () => {
    assert.deepEqual(getBeforePosition("REGISTRY_BEFORE_CONTRACT"), {
        phase: "BEFORE",
        order: 1,
        total: 5,
    });
    assert.deepEqual(getBeforePosition("DEFAULTER_LIST"), { phase: "BEFORE", order: 4, total: 5 });
});

test("로그인하면 서버 tasks 상태로 그린다", () => {
    const stored = statusesFromServer([
        { taskCode: "REGISTRY_BEFORE_CONTRACT", status: "DONE" },
        { taskCode: "DEPOSIT_RATIO", status: "SKIPPED" },
        { taskCode: "MOVE_IN_REPORT", status: "DONE" },
    ]);
    const { doneCount, rows } = getBeforeTimeline(stored);
    assert.equal(doneCount, 1);
    assert.equal(rows.find((row) => row.taskCode === "DEPOSIT_RATIO")?.status, "SKIPPED");
});

test("비로그인 완료는 다른 할 일 값을 지우지 않고 더한다", () => {
    const now = new Date("2026-11-06T12:00:00Z");
    const next = withStoredStatus(
        { DEPOSIT_RATIO: { status: "DONE", updatedAt: "2026-11-05T00:00:00.000Z" } },
        "DEFAULTER_LIST",
        "DONE",
        now,
    );
    assert.deepEqual(next, {
        DEPOSIT_RATIO: { status: "DONE", updatedAt: "2026-11-05T00:00:00.000Z" },
        DEFAULTER_LIST: { status: "DONE", updatedAt: "2026-11-06T12:00:00.000Z" },
    });
    assert.deepEqual(withStoredStatus(null, "DEPOSIT_RATIO", "DONE", now), {
        DEPOSIT_RATIO: { status: "DONE", updatedAt: "2026-11-06T12:00:00.000Z" },
    });
});

test("완료 저장 계정: 비로그인이 확정됐으면 /me 를 다시 묻지 않고 브라우저(null)", async () => {
    let calls = 0;
    const owner = await resolveTaskOwner(null, async () => {
        calls += 1;
        return { id: 7 };
    });
    assert.equal(owner, null);
    assert.equal(calls, 0);
});

test("완료 저장 계정: 로그인이 확정됐으면 그 계정", async () => {
    const owner = await resolveTaskOwner({ id: 7 }, async () => null);
    assert.equal(owner, 7);
});

test("완료 저장 계정: /me 조회 중·실패(undefined)면 확인을 기다려 로그인 계정으로 저장한다", async () => {
    let calls = 0;
    const owner = await resolveTaskOwner(undefined, async () => {
        calls += 1;
        return { id: 7 };
    });
    assert.equal(owner, 7);
    assert.equal(calls, 1);
});

test("완료 저장 계정: /me 를 끝내 확인하지 못하면 브라우저에 저장하지 않고 실패로 던진다", async () => {
    await assert.rejects(
        resolveTaskOwner(undefined, async () => {
            throw new Error("network");
        }),
        /network/,
    );
});
