import assert from "node:assert/strict";
import { test } from "node:test";
import {
    emptySchedule,
    isCalendarDate,
    validateSchedule,
    manualPreviewTimeline,
    scheduleFromContract,
} from "../src/features/schedule/manualModel.ts";
test("윤년·세기·월말·형식 검증을 기기 시간대 없이 처리한다", () => {
    for (const date of ["2028-02-29", "2000-02-29", "2026-12-31"])
        assert.equal(isCalendarDate(date), true, date);
    for (const date of [
        "2026-02-29",
        "1900-02-29",
        "2026-04-31",
        "0000-01-01",
        "2026-00-01",
        "2026-13-01",
        "2026-01-00",
        "2026-1-1",
    ])
        assert.equal(isCalendarDate(date), false, date);
});
test("미정인 날짜·과거 날짜·같은 날 잔금은 허용하고 잔금 역순은 막는다", () => {
    assert.deepEqual(validateSchedule(emptySchedule()), {});
    const draft = { ...emptySchedule(), downPaymentDate: "2020-01-02", balanceDate: "2020-01-02" };
    assert.deepEqual(validateSchedule(draft), {});
    assert.equal(validateSchedule({ ...draft, balanceDate: "2020-01-01" }).balanceDate, "order");
    assert.equal(
        validateSchedule({ ...emptySchedule(), downPaymentTime: "14:00" }).downPaymentDate,
        "required",
    );
});
test("추가 일정은 이름·날짜 필수, 30자 제한과 선택 시각을 검증한다", () => {
    const draft = (title, date, time) => ({
        ...emptySchedule(),
        extras: [{ id: "x", title, date, time }],
    });
    assert.deepEqual(validateSchedule(draft("  이사  ", "2026-11-21", "")), {});
    assert.deepEqual(validateSchedule(draft("가".repeat(30), "2026-11-21", "23:59")), {});
    assert.equal(validateSchedule(draft(" ", "", "24:00"))["x.title"], "required");
    assert.equal(
        validateSchedule(draft("가".repeat(31), "2026-02-30", "12:60"))["x.title"],
        "long",
    );
    assert.equal(validateSchedule(draft("이사", "2026-02-30", "12:60"))["x.date"], "date");
    assert.equal(validateSchedule(draft("이사", "2026-11-21", "12:60"))["x.time"], "time");
});
test("날짜 수정 예시는 할 일 완료·D-Day·자동 알림을 꾸미지 않으며 날짜 중복도 제거하지 않는다", () => {
    const draft = {
        ...emptySchedule(),
        downPaymentDate: "2026-11-10",
        balanceDate: "2026-11-20",
        brokerFeeDate: "2026-11-20",
        registryCheckDate: "2026-11-10",
    };
    const data = manualPreviewTimeline(draft);
    assert.equal(data.events.length, 4);
    assert.ok(data.events.every((event) => event.dDay === null));
    assert.ok(data.tasks.every((task) => task.status === "TODO"));
    assert.equal(data.events.filter((event) => event.date === "2026-11-20").length, 2);
    assert.equal(
        manualPreviewTimeline({ ...draft, balanceDate: "2026-11-25" }).balance.date,
        "2026-11-25",
    );
    assert.equal(data.balance.date, "2026-11-20");
});
test("계약 조회는 미정 값을 빈 칸으로, 계약금 날짜가 없으면 계약일로 채운다", () => {
    assert.deepEqual(
        scheduleFromContract({
            contractDate: "2026-11-10",
            balanceDate: null,
            downPaymentDate: null,
            brokerFeeDate: null,
        }),
        { ...emptySchedule(), downPaymentDate: "2026-11-10" },
    );
});
