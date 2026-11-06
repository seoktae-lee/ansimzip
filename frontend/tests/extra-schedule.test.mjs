import assert from "node:assert/strict";
import { test } from "node:test";
import { emptySchedule, manualPreviewTimeline } from "../src/features/schedule/manualModel.ts";
test("추가 일정 종류를 구분하고 확정일자·직접쓰기는 임의의 새 API enum을 만들지 않는다", () => {
    const extras = ["MOVE_IN", "MOVE_IN_REPORT", "FIXED_DATE", "INTERIM_PAYMENT", "CUSTOM"].map(
        (kind, i) => ({ id: String(i), kind, title: kind, date: "2026-11-20", time: "" }),
    );
    assert.deepEqual(
        manualPreviewTimeline({ ...emptySchedule(), extras }).events.map(
            (event) => event.eventType,
        ),
        ["MOVE_IN", "MOVE_IN_REPORT", "OTHER", "INTERIM_PAYMENT", "OTHER"],
    );
});
