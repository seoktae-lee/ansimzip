import assert from "node:assert/strict";
import { test } from "node:test";
import { serverProfile } from "../src/app/languageSyncModel.ts";

const me = {
    id: 1,
    nickname: "석태",
    isForeigner: true,
    language: "vi",
    notificationEnabled: true,
    onboardedAt: "2026-11-02T10:00:00+09:00",
    createdAt: "2026-11-01T10:00:00+09:00",
};

test("온보딩을 마친 회원은 서버 언어와 외국인 여부를 화면에 적용한다", () => {
    assert.deepEqual(serverProfile(me), { isForeigner: true, language: "vi" });
    assert.deepEqual(serverProfile({ ...me, isForeigner: false, language: "ko" }), {
        isForeigner: false,
        language: "ko",
    });
});

test("온보딩 전 회원의 서버 언어는 기본값이라 브라우저 선택을 덮지 않는다", () => {
    assert.equal(serverProfile({ ...me, onboardedAt: null, language: "ko" }), null);
});

test("비로그인 · 아직 모름이면 적용하지 않는다 (로그아웃해도 마지막 언어 유지)", () => {
    assert.equal(serverProfile(null), null);
    assert.equal(serverProfile(undefined), null);
});

test("화면이 모르는 언어 코드는 적용하지 않는다", () => {
    assert.equal(serverProfile({ ...me, language: "fr" }), null);
    assert.equal(serverProfile({ ...me, language: null }), null);
});
