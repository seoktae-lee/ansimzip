import assert from "node:assert/strict";
import { test } from "node:test";
import { maskChatForReview } from "../src/features/schedule/chatMask.ts";
import { extractionDraft } from "../src/features/schedule/extractionModel.ts";
import { emptySchedule } from "../src/features/schedule/manualModel.ts";
test("참여자·휴대전화 표기를 가리고 날짜·시각·금액을 유지하며 자유문장 이름은 탐지했다고 주장하지 않는다", () => {
    const input =
        "[중개사 김안심] 11월 10일 14:00 계약금 800만 원\n[나] 연락 010-1234-5678 / +82 10 1234 5678\n본문 김안심";
    assert.equal(maskChatForReview("[2026-11-10] 14:00").text, "[2026-11-10] 14:00");
    const masked = maskChatForReview(input);
    assert.equal(masked.count, 4);
    assert.ok(masked.text.includes("11월 10일 14:00 계약금 800만 원"));
    assert.ok(masked.text.includes("본문 김안심"));
    assert.equal(masked.text.includes("010-1234-5678"), false);
    assert.equal(input.includes("[중개사 김안심]"), true);
});
test("중복 일정칸·없는 날짜·잔금 역순·빈 결과로 초안을 만들지 않는다", () => {
    const first = { field: "downPaymentDate", date: "2026-11-10", time: "14:00" };
    assert.equal(extractionDraft([]), null);
    assert.equal(extractionDraft([first, first]), null);
    assert.equal(extractionDraft([{ ...first, date: "2026-02-30" }]), null);
    assert.equal(
        extractionDraft([first, { field: "balanceDate", date: "2026-11-09", time: null }]),
        null,
    );
});
test("확인한 날짜를 수동 초안으로 넘기며 기존 다른 날짜·추가 일정은 보존하고 원본을 바꾸지 않는다", () => {
    const base = {
        ...emptySchedule(),
        balanceDate: "2026-11-20",
        extras: [{ id: "x", title: "이사", date: "2026-11-21", time: "" }],
    };
    const draft = extractionDraft(
        [{ field: "downPaymentDate", date: "2026-11-10", time: "14:00" }],
        base,
    );
    assert.equal(draft.balanceDate, base.balanceDate);
    assert.equal(draft.downPaymentTime, "14:00");
    assert.equal(base.downPaymentDate, "");
    assert.deepEqual(draft.extras, base.extras);
    assert.notEqual(draft.extras[0], base.extras[0]);
});

test("일부 결과가 기존 날짜보다 앞서면 바로 저장하지 않고 수동으로 고칠 초안은 유지한다", async () => {
    const { extractionEditDraft } = await import("../src/features/schedule/extractionModel.ts");
    const base = {
        ...emptySchedule(),
        downPaymentDate: "2026-11-25",
        extras: [{ id: "keep", kind: "CUSTOM", title: "내 일정", date: "2026-11-26", time: "" }],
    };
    const cards = [{ field: "balanceDate", date: "2026-11-20", time: null }];
    assert.equal(extractionDraft(cards, base), null);
    const editable = extractionEditDraft(cards, base);
    assert.equal(editable.downPaymentDate, "2026-11-25");
    assert.equal(editable.balanceDate, "2026-11-20");
    assert.deepEqual(editable.extras, base.extras);
    assert.equal(base.balanceDate, "");
});
