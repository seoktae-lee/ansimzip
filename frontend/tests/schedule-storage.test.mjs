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
