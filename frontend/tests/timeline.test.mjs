import assert from "node:assert/strict";
import { test } from "node:test";
import {
    createEmptyDuringTimeline,
    formatTimelineDate,
    getDuringProgress,
    groupTimelineEvents,
} from "../src/features/timeline/model.ts";

test("현재 할 일은 응답 배열 위치가 아니라 order와 미완료 상태로 고른다", () => {
    const { tasks } = createEmptyDuringTimeline();
    tasks[0].status = "DONE";
    tasks[1].status = "SKIPPED";
    const unordered = [...tasks].reverse();
    const progress = getDuringProgress(unordered);
    assert.equal(progress.nextTask.taskCode, "AGENT_LICENSE");
    assert.equal(progress.doneCount, 1);
    assert.equal(progress.totalCount, 5);
    assert.equal(progress.isComplete, false);
    assert.equal(unordered[0].taskCode, "STANDARD_CLAUSE");
});

test("나중에 할 일이 남았으면 전체 완료나 계약 후 전환을 안내하지 않는다", () => {
    const { tasks } = createEmptyDuringTimeline();
    tasks.forEach((task) => (task.status = "DONE"));
    assert.equal(getDuringProgress(tasks).isComplete, true);
    tasks[4].status = "SKIPPED";
    const progress = getDuringProgress(tasks);
    assert.equal(progress.isComplete, false);
    assert.equal(progress.nextTask, null);
    assert.equal(progress.doneCount, 4);
});

test("해당 없는 할 일은 진행률과 다음 할 일에서 제외하고 빈 목록은 완료가 아니다", () => {
    const { tasks } = createEmptyDuringTimeline();
    tasks[0].isApplicable = false;
    const progress = getDuringProgress(tasks);
    assert.equal(progress.totalCount, 4);
    assert.equal(progress.nextTask.taskCode, "PROXY_CHECK");
    assert.equal(getDuringProgress([]).isComplete, false);
});

test("같은 날 여러 일정이 사라지지 않고 날짜·시간순으로 묶인다", () => {
    const events = [
        { id: "late", date: "2026-10-30", time: "15:00" },
        { id: "first", date: "2026-10-20", time: "14:00" },
        { id: "date-only", date: "2026-10-30", time: null },
        { id: "early", date: "2026-10-30", time: "09:00" },
    ];
    const groups = groupTimelineEvents(events);
    assert.deepEqual([...groups.keys()], ["2026-10-20", "2026-10-30"]);
    assert.deepEqual(
        groups.get("2026-10-30").map((event) => event.id),
        ["date-only", "early", "late"],
    );
    assert.equal(events[0].id, "late");
});

test("요일 표시는 브라우저 시간대와 무관하게 한국 날짜를 유지한다", () => {
    const previous = process.env.TZ;
    try {
        process.env.TZ = "America/Los_Angeles";
        assert.equal(formatTimelineDate("2026-10-20", "ko"), "10.20(화)");
        process.env.TZ = "Pacific/Honolulu";
        assert.equal(formatTimelineDate("2026-10-30", "en"), "Fri, 10/30");
    } finally {
        if (previous === undefined) delete process.env.TZ;
        else process.env.TZ = previous;
    }
});

test("다국어 날짜는 서울 기준의 같은 날짜를 언어별 순서로 표시한다", () => {
    for (const date of ["2026-01-01", "2026-11-07", "2026-12-31"]) {
        for (const language of ["en", "zh", "vi"]) {
            const expected = new Intl.DateTimeFormat(language, {
                month: "numeric",
                day: "numeric",
                weekday: "short",
                timeZone: "Asia/Seoul",
            }).format(new Date(`${date}T00:00:00+09:00`));
            assert.equal(formatTimelineDate(date, language), expected);
        }
    }
    assert.equal(formatTimelineDate("2026-11-07", "ko"), "11.7(토)");
});
