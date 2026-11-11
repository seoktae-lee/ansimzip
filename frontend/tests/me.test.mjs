import assert from "node:assert/strict";
import { test } from "node:test";
import { checkNickname, NICKNAME_MAX } from "../src/features/me/meModel.ts";

test("앞뒤 공백을 빼고 서버에 보낸다", () => {
    assert.deepEqual(checkNickname("  동규  "), { value: "동규" });
});

test("비었거나 공백뿐이면 REQUIRED", () => {
    assert.equal(checkNickname("").reason, "REQUIRED");
    assert.equal(checkNickname("   ").reason, "REQUIRED");
});

test("서버처럼 글자 수로 센다: 이모지 섞인 20글자는 통과, 21글자는 TOO_LONG", () => {
    const twenty = "가".repeat(NICKNAME_MAX - 1) + "\u{1F3E0}";
    assert.equal(twenty.length, 21); // JS 로는 21 이지만 글자는 20개
    assert.equal(checkNickname(twenty).reason, undefined);
    assert.equal(checkNickname("가".repeat(NICKNAME_MAX + 1)).reason, "TOO_LONG");
});

test("줄바꿈 같은 제어 문자는 INVALID_FORMAT", () => {
    assert.equal(checkNickname("줄\n바꿈").reason, "INVALID_FORMAT");
    assert.equal(checkNickname("탭\t").reason, undefined); // 끝 공백은 trim 으로 빠진다
    assert.equal(checkNickname("탭\t중간").reason, "INVALID_FORMAT");
});
