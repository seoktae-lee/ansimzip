import test from "node:test";
import assert from "node:assert/strict";
import { liveExtractionCards } from "../src/features/schedule/liveExtractionModel.ts";

const row = {
    tempId: "c1",
    eventType: "DOWN_PAYMENT",
    title: null,
    date: "2026-11-28",
    time: "14:30",
    flag: null,
};
test("maps validated fixed dates without accepting model free text", () => {
    assert.deepEqual(liveExtractionCards({ isEmpty: false, candidates: [row] }), [
        {
            field: "downPaymentDate",
            date: "2026-11-28",
            time: "14:30",
            title: "",
            evidence: "",
            needsCheck: false,
        },
    ]);
    assert.deepEqual(liveExtractionCards({ isEmpty: true, candidates: [] }), []);
});
test("rejects broken empty status, duplicate fields, unsupported events and invalid dates", () => {
    for (const value of [
        null,
        {},
        { isEmpty: true, candidates: [row] },
        { isEmpty: false, candidates: [] },
        { isEmpty: false, candidates: [row, row] },
    ])
        assert.throws(() => liveExtractionCards(value));
    for (const change of [
        { date: "2026-02-30" },
        { date: "0000-01-01" },
        { eventType: "MOVE_IN_REPORT" },
        { title: "private source text" },
        { time: "24:00" },
        { eventType: "BALANCE" },
        { flag: { code: "LEGAL_DEADLINE_EXCEEDED" } },
    ])
        assert.throws(() =>
            liveExtractionCards({ isEmpty: false, candidates: [{ ...row, ...change }] }),
        );
});
