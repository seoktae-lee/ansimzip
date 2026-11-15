import assert from "node:assert/strict";
import { test } from "node:test";
import {
    chatInputIssue,
    MAX_CHAT_LENGTH,
    planChatPaste,
} from "../src/features/schedule/pasteModel.ts";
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

test("처음 붙여넣기와 전체 바꾸기는 새 대화의 공백·줄바꿈을 보존한다", () => {
    const next = "  새 대화\n계약은 11월 20일이에요.  ";
    assert.deepEqual(planChatPaste("", next, "append"), {
        text: next,
        length: next.length,
        issue: null,
    });
    assert.deepEqual(planChatPaste("기존 대화", next, "replace"), {
        text: next,
        length: next.length,
        issue: null,
    });
});

test("뒤에 붙이기는 경계에 줄바꿈이 없을 때만 한 개를 더한다", () => {
    for (const [current, next, expected] of [
        ["기존", "새 대화", "기존\n새 대화"],
        ["기존\n", "새 대화", "기존\n새 대화"],
        ["기존", "\n새 대화", "기존\n새 대화"],
        ["기존\n", "\n새 대화", "기존\n\n새 대화"],
        ["기존\r\n", "새 대화", "기존\r\n새 대화"],
        ["  ", "새 대화", "  \n새 대화"],
    ])
        assert.deepEqual(planChatPaste(current, next, "append"), {
            text: expected,
            length: expected.length,
            issue: null,
        });
});

test("줄바꿈 포함 3000자는 허용하고 3001자는 기존 대화를 유지한다", () => {
    const current = "가".repeat(2990);
    const allowed = planChatPaste(current, "나".repeat(9), "append");
    assert.equal(allowed.length, MAX_CHAT_LENGTH);
    assert.equal(allowed.issue, null);
    assert.equal(allowed.text, current + "\n" + "나".repeat(9));
    assert.deepEqual(planChatPaste(current, "나".repeat(10), "append"), {
        text: current,
        length: 3001,
        issue: "tooLong",
    });
});

test("뒤에 붙이기가 초과해도 전체 바꾸기는 선택할 수 있다", () => {
    const current = "기존";
    const next = "나".repeat(MAX_CHAT_LENGTH);
    assert.equal(planChatPaste(current, next, "append").issue, "tooLong");
    assert.deepEqual(planChatPaste(current, next, "replace"), {
        text: next,
        length: MAX_CHAT_LENGTH,
        issue: null,
    });
    assert.equal(planChatPaste("가".repeat(4000), "짧게", "replace").text, "짧게");
});

test("클립보드 자체가 길면 두 방식 모두 자르거나 기존 대화를 바꾸지 않는다", () => {
    const current = "보존할 대화";
    for (const mode of ["append", "replace"]) {
        const result = planChatPaste(current, "가".repeat(MAX_CHAT_LENGTH + 1), mode);
        assert.equal(result.issue, "tooLong");
        assert.equal(result.text, current);
    }
});

test("빈 클립보드나 공백만 있는 내용은 기존 대화를 지우지 않는다", () => {
    const current = "보존할 대화\n";
    for (const next of ["", " \t\n", "\u3000"]) {
        for (const mode of ["append", "replace"]) {
            assert.deepEqual(planChatPaste(current, next, mode), {
                text: current,
                length: current.length,
                issue: "empty",
            });
        }
    }
});

test("이모지의 UTF-16 길이도 줄바꿈과 함께 세고 잘라내지 않는다", () => {
    const current = "😀".repeat(1499);
    assert.equal(planChatPaste(current, "나", "append").length, 3000);
    assert.equal(planChatPaste(current, "나", "append").issue, null);
    assert.deepEqual(planChatPaste(current, "😀", "append"), {
        text: current,
        length: 3001,
        issue: "tooLong",
    });
});
