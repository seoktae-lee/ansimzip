import assert from "node:assert/strict";
import { test } from "node:test";
import { chatInputIssue, MAX_CHAT_LENGTH } from "../src/features/schedule/pasteModel.ts";
test("빈 대화와 공백만 있는 대화는 일정 찾기에 보내지 않는다", () => {
    for (const text of ["", " \n\t ", "\u3000"]) assert.equal(chatInputIssue(text), "required");
});
test("3천 자까지 허용하고 초과 입력은 조용히 자르지 않는다", () => {
    assert.equal(chatInputIssue("가".repeat(MAX_CHAT_LENGTH)), null);
    assert.equal(chatInputIssue("가".repeat(MAX_CHAT_LENGTH + 1)), "tooLong");
    assert.equal(chatInputIssue("\n[중개사] 11월 20일 오후 2시에 계약해요.\n"), null);
});
test("서버 문자열 제한에 맞춰 줄바꿈과 UTF-16 문자도 길이에 포함한다", () => {
    assert.equal(chatInputIssue("😀".repeat(1500)), null);
    assert.equal(chatInputIssue("😀".repeat(1500) + "\n"), "tooLong");
});
