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
