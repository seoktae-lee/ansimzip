import assert from "node:assert/strict";
import { test } from "node:test";
import {
    FOREIGN_LANGUAGES,
    firstRunTarget,
    initialChoice,
    NATIVE,
    toProfile,
} from "../src/features/onboarding/onboardingModel.ts";

const me = (onboardedAt) => ({
    id: 1,
    nickname: "테스트",
    isForeigner: false,
    language: "ko",
    notificationEnabled: true,
    onboardedAt,
    createdAt: "2026-11-01T10:00:00+09:00",
});

test("외국인 언어는 시안 순서대로 네 개이고, 모두 그 언어 글자로 된 이름과 시작 버튼이 있다", () => {
    assert.deepEqual(FOREIGN_LANGUAGES, ["en", "zh", "vi", "ja"]);
    for (const language of [...FOREIGN_LANGUAGES, "ko"]) {
        assert.ok(NATIVE[language].name);
        assert.ok(NATIVE[language].start);
    }
});

test("처음엔 내국인, 외국인으로 바꾸면 English 가 골라져 있다", () => {
    assert.deepEqual(initialChoice(null), { isForeigner: false, language: "en" });
});

test("저장된 선택이 있으면 그대로 보여 준다. 내국인(ko) 저장값이면 외국인 기본은 English", () => {
    assert.deepEqual(initialChoice({ isForeigner: true, language: "vi" }), {
        isForeigner: true,
        language: "vi",
    });
    assert.deepEqual(initialChoice({ isForeigner: false, language: "ko" }), {
        isForeigner: false,
        language: "en",
    });
});

test("내국인은 한국어로 고정, 외국인은 고른 언어로 저장한다", () => {
    assert.deepEqual(toProfile({ isForeigner: false, language: "zh" }), {
        isForeigner: false,
        language: "ko",
    });
    assert.deepEqual(toProfile({ isForeigner: true, language: "zh" }), {
        isForeigner: true,
        language: "zh",
    });
});

test("이 브라우저에서 고른 적이 있으면 로그인 확인 없이 바로 타임라인", () => {
    const stored = { isForeigner: false, language: "ko" };
    assert.equal(firstRunTarget(stored, { isPending: true, data: undefined }), "/timeline");
});

test("처음 온 사람: 로그인 확인 중엔 기다리고, 비로그인이면 온보딩", () => {
    assert.equal(firstRunTarget(null, { isPending: true, data: undefined }), null);
    assert.equal(firstRunTarget(null, { isPending: false, data: null }), "/onboarding");
    // 로그인 확인이 실패해도 막다른 화면 대신 온보딩
    assert.equal(firstRunTarget(null, { isPending: false, data: undefined }), "/onboarding");
});

test("다른 기기에서 온보딩을 마친 회원은 다시 묻지 않는다. 마치지 않은 회원은 온보딩", () => {
    const done = me("2026-11-02T10:00:00+09:00");
    assert.equal(firstRunTarget(null, { isPending: false, data: done }), "/timeline");
    assert.equal(firstRunTarget(null, { isPending: false, data: me(null) }), "/onboarding");
});
