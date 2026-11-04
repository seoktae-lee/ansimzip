import assert from "node:assert/strict";
import { test } from "node:test";
import { validEmail, receiptDeadlines, remainingSeconds } from "../src/features/auth/emailModel.ts";
test("이메일은 공백을 다듬고 잘못된 입력·지나치게 긴 주소를 거른다", () => {
    assert.equal(validEmail("  name+test@example.com  "), true);
    for (const email of ["", "no-at.example.com", "a@b", "a b@c.com", "x".repeat(250) + "@a.com"])
        assert.equal(validEmail(email), false);
});
test("메일 링크 만료와 재발송 대기는 별도로 계산하고 만료 후 음수를 표시하지 않는다", () => {
    const result = receiptDeadlines({ expiresInSeconds: 600, retryAfterSeconds: 60 }, 1000);
    assert.equal(remainingSeconds(result.retryAt, 1001), 60);
    assert.equal(remainingSeconds(result.retryAt, 61000), 0);
    assert.equal(remainingSeconds(result.expiresAt, 61000), 540);
    assert.equal(remainingSeconds(result.expiresAt, 999999), 0);
    assert.throws(() => receiptDeadlines({ expiresInSeconds: 0, retryAfterSeconds: 60 }, 0));
});
