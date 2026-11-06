import assert from "node:assert/strict";
import { test } from "node:test";
import { scheduleWrite, scheduleDraft } from "../src/features/schedule/storageModel.ts";
import { emptySchedule } from "../src/features/schedule/manualModel.ts";
test("전체 스냅샷은 null과 revision을 빠뜨리지 않고 날짜·시각·안정적인 행 ID를 유지한다", () => {
    const draft = {
        ...emptySchedule(),
        downPaymentDate: "2026-11-10",
        downPaymentTime: "14:00",
        extras: [{ id: "row-1", title: " 이사 ", date: "2026-11-20", time: "" }],
    };
    const body = scheduleWrite(draft, 3);
    assert.equal(body.revision, 3);
    assert.equal(body.balanceDate, null);
    assert.equal(body.registryCheckDate, null);
    assert.equal(body.extras[0].id, "row-1");
    assert.equal(body.extras[0].kind, "CUSTOM");
    assert.equal(body.extras[0].time, null);
    assert.equal(draft.extras[0].title, " 이사 ");
    assert.deepEqual(scheduleDraft(body), {
        ...draft,
        extras: [{ id: "row-1", kind: "CUSTOM", title: "이사", date: "2026-11-20", time: "" }],
    });
});

test("수동 입력 세 날짜만 편집해도 기존 등기부 확인 날짜를 지우지 않는다", async () => {
    const { MANUAL_DATE_FIELDS } = await import("../src/features/schedule/manualModel.ts");
    assert.deepEqual(MANUAL_DATE_FIELDS, ["downPaymentDate", "balanceDate", "brokerFeeDate"]);
    const stored = { ...scheduleWrite(emptySchedule(), 4), registryCheckDate: "2026-11-19" };
    const draft = scheduleDraft(stored);
    draft.balanceDate = "2026-11-25";
    assert.equal(scheduleWrite(draft, 4).registryCheckDate, "2026-11-19");
    assert.equal(scheduleWrite(draft, 4).balanceDate, "2026-11-25");
});
