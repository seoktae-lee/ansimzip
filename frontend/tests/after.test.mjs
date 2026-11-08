import assert from "node:assert/strict";
import { test } from "node:test";
import {
    checkDoneDate,
    effectiveDate,
    getAfterTimeline,
    seoulToday,
} from "../src/features/after/afterModel.ts";

const task = (taskCode, order, extra = {}) => ({
    taskCode,
    order,
    status: "TODO",
    isApplicable: true,
    dueDate: null,
    dDay: null,
    deadline: null,
    effectiveAt: null,
    registryCheckId: null,
    ...extra,
});

// 내국인: 체류지 변경신고는 비대상
const native = [
    task("RESIDENCE_CHANGE_REPORT", 5, { isApplicable: false, status: "SKIPPED" }),
    task("MOVE_IN_REPORT", 1),
    task("LEASE_REPORT", 2),
    task("REGISTRY_AFTER_MOVE_IN", 3),
    task("DEPOSIT_GUARANTEE", 4),
];

test("비대상은 숨기고 order 순으로 세운 뒤 적용 대상 안에서 번호를 다시 매긴다", () => {
    const { rows, totalCount } = getAfterTimeline(native);
    assert.deepEqual(
        rows.map((r) => [r.taskCode, r.position]),
        [
            ["MOVE_IN_REPORT", 1],
            ["LEASE_REPORT", 2],
            ["REGISTRY_AFTER_MOVE_IN", 3],
            ["DEPOSIT_GUARANTEE", 4],
        ],
    );
    assert.equal(totalCount, 4);
});

test("지금 할 일은 상세 화면이 있는 첫 TODO. 준비 중인 등기부는 건너뛴다", () => {
    const tasks = native.map((t) =>
        ["MOVE_IN_REPORT", "LEASE_REPORT"].includes(t.taskCode) ? { ...t, status: "DONE" } : t,
    );
    const { rows, doneCount } = getAfterTimeline(tasks);
    assert.equal(doneCount, 2);
    assert.equal(rows.find((r) => r.isCurrent).taskCode, "DEPOSIT_GUARANTEE");
});

test("비로그인은 브라우저 완료 상태로 덮고, 모르는 값은 TODO", () => {
    const { rows } = getAfterTimeline(native, {
        MOVE_IN_REPORT: { status: "DONE" },
        LEASE_REPORT: { status: "WEIRD" },
    });
    assert.equal(rows[0].status, "DONE");
    assert.equal(rows[1].status, "TODO");
    // 저장값이 없으면(null) 전부 TODO
    assert.ok(getAfterTimeline(native, null).rows.every((r) => r.status === "TODO"));
});

test("외국인은 체류지 변경신고의 effectiveAt 을 쓴다", () => {
    const foreigner = [
        task("MOVE_IN_REPORT", 1, { isApplicable: false, status: "SKIPPED" }),
        task("RESIDENCE_CHANGE_REPORT", 5, {
            status: "DONE",
            effectiveAt: "2026-11-29T00:00:00+09:00",
        }),
    ];
    const { rows, effectiveAt } = getAfterTimeline(foreigner);
    assert.deepEqual(
        rows.map((r) => r.taskCode),
        ["RESIDENCE_CHANGE_REPORT"],
    );
    assert.equal(effectiveAt, "2026-11-29T00:00:00+09:00");
    // 효력은 신고 다음 날 0시: 날짜 부분만 보여 준다
    assert.equal(effectiveDate(effectiveAt), "2026-11-29");
});

test("신고한 날: 빈 값 통과, 형식 · 없는 날짜 거부, 오늘보다 뒤는 OUT_OF_RANGE", () => {
    assert.equal(checkDoneDate("", "2026-11-28"), undefined);
    assert.equal(checkDoneDate("2026-11-28", "2026-11-28"), undefined);
    assert.equal(checkDoneDate("2026-11-29", "2026-11-28"), "OUT_OF_RANGE");
    assert.equal(checkDoneDate("2026-02-30", "2026-11-28"), "INVALID_FORMAT");
    assert.equal(checkDoneDate("26-11-1", "2026-11-28"), "INVALID_FORMAT");
});

test("서울 오늘: UTC 15시는 서울 다음 날 0시", () => {
    assert.equal(seoulToday(new Date("2026-11-27T15:00:00Z")), "2026-11-28");
    assert.equal(seoulToday(new Date("2026-11-27T14:59:59Z")), "2026-11-27");
});

test("올해가 아닌 날짜에만 연도를 붙인다", async () => {
    const { withYear } = await import("../src/features/after/afterModel.ts");
    assert.equal(withYear("2026-12-12", "2026-11-28", "12.12(토)"), "12.12(토)");
    assert.equal(withYear("2027-11-08", "2026-11-28", "11.8(월)"), "2027.11.8(월)");
});

test("템플릿에 없는 계약 후 코드(#170 잔금 전 등기부)도 order 대로 보이고 준비 중이다", () => {
    const tasks = [
        task("REGISTRY_BEFORE_BALANCE", 1),
        ...native.map((t) => ({ ...t, order: t.order + 1 })),
    ];
    const { rows, totalCount } = getAfterTimeline(tasks);
    assert.equal(totalCount, 5);
    assert.equal(rows[0].taskCode, "REGISTRY_BEFORE_BALANCE");
    assert.equal(rows[0].isReady, false);
    // 지금 할 일은 누를 수 있는 첫 할 일(전입신고)
    assert.equal(rows.find((r) => r.isCurrent).taskCode, "MOVE_IN_REPORT");
});
