import assert from "node:assert/strict";
import { test } from "node:test";
import {
    checkDoneDate,
    effectiveDate,
    getAfterTimeline,
    isRecheckCode,
    seoulToday,
} from "../src/features/after/afterModel.ts";
import {
    getLoanCard,
    needsFreshCopy,
    shouldAutoFinish,
    shouldOfferFinishRetry,
    shouldOfferManualFinish,
} from "../src/features/after/recheckModel.ts";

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

test("지금 할 일은 첫 TODO. 전입 다음 날 등기부도 이제 누를 수 있다", () => {
    const tasks = native.map((t) =>
        ["MOVE_IN_REPORT", "LEASE_REPORT"].includes(t.taskCode) ? { ...t, status: "DONE" } : t,
    );
    const { rows, doneCount } = getAfterTimeline(tasks);
    assert.equal(doneCount, 2);
    assert.equal(rows.find((r) => r.isCurrent).taskCode, "REGISTRY_AFTER_MOVE_IN");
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

test("서버가 더한 잔금 전 등기부(#170)는 계약 후 1번이고 지금 할 일이다", () => {
    const tasks = [
        task("REGISTRY_BEFORE_BALANCE", 1),
        ...native.map((t) => ({ ...t, order: t.order + 1 })),
    ];
    const { rows, totalCount } = getAfterTimeline(tasks);
    assert.equal(totalCount, 5);
    assert.equal(rows[0].taskCode, "REGISTRY_BEFORE_BALANCE");
    assert.equal(rows[0].isReady, true);
    assert.equal(rows.find((r) => r.isCurrent).taskCode, "REGISTRY_BEFORE_BALANCE");
});

// ---- 잔금 전 · 전입 다음 날 등기부 다시 보기 ----

const recheck = (extra = {}) => ({
    id: 41,
    purpose: "AFTER_MOVE_IN",
    issuedAt: "2026-11-29T08:12:00+09:00",
    isStale: false,
    pendingApplication: false,
    base: { id: 33, purpose: "BEFORE_CONTRACT", issuedAt: "2026-10-18T14:00:00+09:00" },
    summary: { needsCheckCount: 0, violationCount: 0 },
    address: { result: "NO_ISSUE", isMatched: true },
    ownership: {
        result: "NO_ISSUE",
        ownerNameMatch: "MATCHED",
        hasTrust: false,
        isOwnerChanged: false,
    },
    mortgage: {
        result: "NO_ISSUE",
        count: 0,
        maxClaimTotal: 0,
        newCount: 0,
        isSourceMismatch: false,
        items: [],
    },
    restriction: { result: "NO_ISSUE", newCount: 0, isSourceMismatch: false, items: [] },
    createdAt: "2026-11-29T08:13:00+09:00",
    ...extra,
});

test("등기부 다시 보기 할 일은 잔금 전과 전입 다음 날 두 개다", () => {
    assert.equal(isRecheckCode("REGISTRY_BEFORE_BALANCE"), true);
    assert.equal(isRecheckCode("REGISTRY_AFTER_MOVE_IN"), true);
    assert.equal(isRecheckCode("REGISTRY_BEFORE_CONTRACT"), false);
    assert.equal(isRecheckCode("MOVE_IN_REPORT"), false);
});

const mortgage = (result, items = []) => ({
    result,
    count: items.length,
    maxClaimTotal: 0,
    newCount: items.filter((i) => i.isNew).length,
    isSourceMismatch: false,
    items,
});
const item = (receiptNo, isNew) => ({
    rankNo: receiptNo,
    receiptDate: "2026-11-05",
    receiptNo,
    maxClaimAmount: 60000000,
    isNew,
});

test("계약일 뒤 새 근저당(서버 VIOLATION)도 시안대로 노랑 확인 필요 카드 하나로 보인다", () => {
    const card = getLoanCard(
        recheck({ mortgage: mortgage("VIOLATION", [item("1", false), item("2", true)]) }),
    );
    assert.equal(card.result, "NEEDS_CHECK");
    assert.deepEqual(
        card.newItems.map((i) => i.receiptNo),
        ["2"],
    );
});

test("대출 카드는 근저당만 본다. 압류가 있어도 카드는 근저당 판정 그대로", () => {
    const card = getLoanCard(
        recheck({
            restriction: { result: "NEEDS_CHECK", newCount: 1, isSourceMismatch: false, items: [] },
        }),
    );
    assert.equal(card.result, "NO_ISSUE");
    assert.deepEqual(card.newItems, []);
});

test("오늘 뗀 등기부가 아니면 다시 떼라고 한다. 계약 전 결과에는 묻지 않는다", () => {
    assert.equal(needsFreshCopy(recheck({ isStale: true })), true);
    assert.equal(needsFreshCopy(recheck()), false);
    assert.equal(needsFreshCopy(recheck({ purpose: "BEFORE_CONTRACT", isStale: true })), false);
});

test("방금 올린 오늘 등기부일 때만 자동으로 할 일을 끝낸다", () => {
    assert.equal(shouldAutoFinish(true, recheck()), true);
    assert.equal(shouldAutoFinish(true, recheck({ isStale: true })), false);
    // 지난 결과 다시 보기는 저장하지 않는다
    assert.equal(shouldAutoFinish(false, recheck()), false);
});

test("새 대출이 있으면(확인 필요) 자동으로 끝내지 않고 직접 끝내는 버튼을 준다", () => {
    const needsCheck = recheck({ mortgage: mortgage("VIOLATION", [item("2", true)]) });
    assert.equal(shouldAutoFinish(true, needsCheck), false);
    assert.equal(shouldOfferManualFinish(needsCheck), true);
    // 문제없으면 버튼 없이 자동 완료
    assert.equal(shouldOfferManualFinish(recheck()), false);
    // 예전 등기부면 먼저 오늘 뗀 등기부를 올리게 한다
    assert.equal(
        shouldOfferManualFinish(
            recheck({ isStale: true, mortgage: mortgage("NEEDS_CHECK", [item("2", true)]) }),
        ),
        false,
    );
});

test("자동 완료 저장이 실패했을 때만 다시 저장 버튼을 준다", () => {
    assert.equal(shouldOfferFinishRetry(true, recheck(), true), true);
    assert.equal(shouldOfferFinishRetry(true, recheck(), false), false);
    // 자동 완료 대상이 아니면(지난 결과 · 예전 등기부 · 확인 필요) 실패 버튼을 주지 않는다
    assert.equal(shouldOfferFinishRetry(false, recheck(), true), false);
    assert.equal(shouldOfferFinishRetry(true, recheck({ isStale: true }), true), false);
    const needsCheck = recheck({ mortgage: mortgage("VIOLATION", [item("2", true)]) });
    assert.equal(shouldOfferFinishRetry(true, needsCheck, true), false);
});
