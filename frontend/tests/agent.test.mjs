import assert from "node:assert/strict";
import { test } from "node:test";
import {
    normalizeBusinessNumber,
    formatBusinessCheckedAt,
} from "../src/features/tasks/agentModel.ts";

test("사업자번호의 표시용 하이픈·공백만 제거하고 앞의 0은 유지한다", () => {
    assert.equal(normalizeBusinessNumber(" 012-34-56789 "), "0123456789");
    assert.equal(normalizeBusinessNumber("1234567890"), "1234567890");
});

test("문자나 자릿수 오류를 다른 사업자 번호로 바꿔 보내지 않는다", () => {
    for (const input of [
        "",
        "123456789",
        "12345678901",
        "123A4567890",
        "１２３４５６７８９０",
        "123/45/67890",
    ]) {
        assert.equal(normalizeBusinessNumber(input), null, input);
    }
});

test("조회 시각을 한국 날짜와 24시간제로 표시하고 잘못된 시각은 화면을 깨뜨리지 않는다", () => {
    const formatted = formatBusinessCheckedAt("2026-10-19T16:20:00Z", "ko");
    assert.match(formatted, /10\. 20\./);
    assert.match(formatted, /01:20/);
    assert.equal(formatBusinessCheckedAt("not-a-date", "ko"), "—");
});
