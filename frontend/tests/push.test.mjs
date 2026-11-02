import assert from "node:assert/strict";
import { test } from "node:test";
import {
    base64UrlToBytes,
    iosVersion,
    pushEnvironment,
} from "../src/features/notifications/pushModel.ts";

const IPHONE_17 =
    "Mozilla/5.0 (iPhone; CPU iPhone OS 17_5 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.5 Mobile/15E148 Safari/604.1";
const IPHONE_16_3 = IPHONE_17.replace("17_5", "16_3").replace("17.5", "16.3");
const IPHONE_16_4 = IPHONE_17.replace("17_5", "16_4").replace("17.5", "16.4");
const IPAD_DESKTOP =
    "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.4 Safari/605.1.15";
const ANDROID =
    "Mozilla/5.0 (Linux; Android 14; SM-S921N) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Mobile Safari/537.36";
const base = {
    standalone: false,
    hasServiceWorker: true,
    hasPushManager: true,
    permission: "default",
    maxTouchPoints: 5,
};

test("iPhone은 16.4 이상 + 홈 화면 앱에서만 준비 상태다", () => {
    assert.equal(
        pushEnvironment({ ...base, userAgent: IPHONE_16_3, standalone: true }),
        "iosTooOld",
    );
    // Safari 탭에서는 PushManager가 없어도 '지원 안 함'이 아니라 홈 화면 추가 안내로 보낸다.
    assert.equal(
        pushEnvironment({ ...base, userAgent: IPHONE_17, hasPushManager: false, permission: null }),
        "iosNeedsHomeScreen",
    );
    assert.equal(pushEnvironment({ ...base, userAgent: IPHONE_16_4 }), "iosNeedsHomeScreen");
    assert.equal(pushEnvironment({ ...base, userAgent: IPHONE_16_4, standalone: true }), "ready");
    assert.equal(pushEnvironment({ ...base, userAgent: IPAD_DESKTOP }), "iosNeedsHomeScreen");
    assert.deepEqual(iosVersion(IPAD_DESKTOP, 0), null, "터치 없는 맥은 iOS가 아니다");
});

test("Android·데스크톱은 탭에서 바로 준비, 차단·미지원은 따로 안내한다", () => {
    assert.equal(pushEnvironment({ ...base, userAgent: ANDROID }), "ready");
    assert.equal(pushEnvironment({ ...base, userAgent: ANDROID, permission: "granted" }), "ready");
    assert.equal(pushEnvironment({ ...base, userAgent: ANDROID, permission: "denied" }), "denied");
    assert.equal(
        pushEnvironment({ ...base, userAgent: ANDROID, hasPushManager: false }),
        "unsupported",
    );
    assert.equal(pushEnvironment({ ...base, userAgent: ANDROID, permission: null }), "unsupported");
    assert.equal(
        pushEnvironment({ ...base, userAgent: IPHONE_17, standalone: true, permission: "denied" }),
        "denied",
    );
});

test("VAPID 공개키 base64url을 패딩 없이 65바이트로 바꾼다", () => {
    const key =
        "BCVxsr7N_eNgVRqvHtD0zTZsEc6-VV-JvLexhqUzORcxaOzi6-AYWXvTBHm4bjyPjs7Vd8pZGH6SRpkNtoIAiw4";
    const bytes = base64UrlToBytes(key);
    assert.equal(bytes.length, 65);
    assert.equal(bytes[0], 4);
    assert.equal(Buffer.from(bytes).toString("base64url"), key);
});
