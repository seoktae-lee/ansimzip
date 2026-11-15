import assert from "node:assert/strict";
import { test } from "node:test";
import {
    easyErrorKey,
    easyLanguage,
    MAX_EASY_TEXT,
    textLength,
} from "../src/features/easy/easyModel.ts";

test("서버처럼 앞뒤 공백을 빼고 코드 포인트로 센다", () => {
    assert.equal(textLength("  가나다  "), 3);
    assert.equal(textLength("\u{1F3E0}집"), 2);
    assert.equal(textLength("가".repeat(MAX_EASY_TEXT)), 200);
});

test("결과 언어: 번역한 네 언어만 보내고 나머지는 한국어", () => {
    assert.equal(easyLanguage("vi"), "vi");
    assert.equal(easyLanguage("en"), "en");
    assert.equal(easyLanguage("ja"), "ko");
    assert.equal(easyLanguage("fr"), "ko");
});

test("실패 코드마다 다른 안내, 로그인 풀림은 시트가 대신 뜬다", () => {
    assert.equal(easyErrorKey({ code: "RATE_LIMITED" }), "easy.error.RATE_LIMITED");
    assert.equal(easyErrorKey({ code: "AI_QUOTA_EXCEEDED" }), "easy.error.AI_QUOTA_EXCEEDED");
    assert.equal(easyErrorKey({ code: "TEXT_TOO_LONG" }), "easy.tooLong");
    assert.equal(easyErrorKey({ code: "LLM_FAILED" }), "easy.error.failed");
    assert.equal(easyErrorKey({ code: "EXTERNAL_API_TIMEOUT" }), "easy.error.failed");
    assert.equal(easyErrorKey(new TypeError("Failed to fetch")), "easy.error.failed");
    assert.equal(easyErrorKey({ code: "AUTH_REQUIRED" }), null);
});

test("다른 화면에서 넘어온 값: 모양이 맞을 때만 쓰고, 시작 문장은 200자까지", async () => {
    const { easyLinkState, readEasyLinkState } = await import("../src/features/easy/easyModel.ts");
    assert.deepEqual(readEasyLinkState(easyLinkState("REPHRASE", "새 근저당을 물어보고 싶어요")), {
        mode: "REPHRASE",
        draft: "새 근저당을 물어보고 싶어요",
    });
    assert.deepEqual(readEasyLinkState(easyLinkState("INTERPRET")), {
        mode: "INTERPRET",
        draft: "",
    });
    assert.equal(readEasyLinkState(null), null);
    assert.equal(readEasyLinkState({ easyMode: "TRANSLATE" }), null);
    assert.equal(
        readEasyLinkState({ easyMode: "REPHRASE", easyDraft: "가".repeat(300) }).draft.length,
        200,
    );
});
