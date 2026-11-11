import assert from "node:assert/strict";
import { test } from "node:test";
import {
    isEmbeddedBrowser,
    loginReturnPath,
    loginFailureNotice,
} from "../src/features/auth/loginModel.ts";

test("알려진 내장 브라우저는 구글 대신 외부 브라우저 안내를 표시한다", () => {
    for (const ua of [
        "iPhone KAKAOTALK 10",
        "Instagram",
        "FBAN/FBIOS",
        "FBAV/11",
        "NAVER(inapp)",
        "DaumApps",
        "Line/12",
        "Android; wv) AppleWebKit",
    ]) {
        assert.equal(isEmbeddedBrowser(ua), true, ua);
    }
    for (const ua of [
        "iPhone Version/18 Mobile Safari/604.1",
        "Android Chrome/141 Mobile Safari/537.36",
        "Macintosh Version/18 Safari/605.1",
        "",
    ]) {
        assert.equal(isEmbeddedBrowser(ua), false, ua);
    }
});

test("복귀 경로는 기존 일정 탭을 보존하고 로그인 실패 쿼리를 제거한다", () => {
    assert.equal(
        loginReturnPath({ pathname: "/schedule", search: "?mode=manual&loginError=GOOGLE_FAILED" }),
        "/schedule?mode=manual",
    );
    assert.equal(
        loginReturnPath({ pathname: "/timeline", search: "?loginError=KAKAO_FAILED" }),
        "/timeline",
    );
    assert.equal(
        loginReturnPath({ pathname: "/tasks/STANDARD_CLAUSE", search: "" }),
        "/tasks/STANDARD_CLAUSE",
    );
});

test("카카오와 구글 실패만 해당 로그인 안내를 연다", () => {
    assert.equal(loginFailureNotice("GOOGLE_FAILED"), "googleFailed");
    assert.equal(loginFailureNotice("KAKAO_FAILED"), "failed");
    assert.equal(loginFailureNotice("untrusted"), undefined);
    assert.equal(loginFailureNotice(null), undefined);
});
