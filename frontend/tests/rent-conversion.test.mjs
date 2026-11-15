import assert from "node:assert/strict";
import { test } from "node:test";
import {
    calculateRentConversion,
    formatManwonKo,
    legalConversionRate,
} from "../src/features/before/rentConversionModel.ts";

test("법정 전환율 = 기준금리 + 2%p, 단 10%를 넘지 않는다 (시행령 제9조)", () => {
    assert.equal(legalConversionRate(3), 5);
    assert.equal(legalConversionRate(0.75), 2.75);
    assert.equal(legalConversionRate(2.5), 4.5);
    assert.equal(legalConversionRate(9), 10);
});

test("월세 = 전환율 × (전세 − 보증금) ÷ 12, 백 원 단위 반올림", () => {
    // 시안 예시: 전세 3억 · 보증금 3천만 · 2.75% → 61만 8,750원 → 61만 8,800원
    assert.deepEqual(calculateRentConversion("30000", "3000", 2.75), {
        ok: true,
        ratePercent: 2.75,
        convertedWon: 270_000_000,
        monthlyWon: 618_800,
    });
    assert.equal(calculateRentConversion("30000", "3000", 5).monthlyWon, 1_125_000);
});

test("보증금을 비우면 전세 전부를 월세로 바꾼 것으로 본다", () => {
    assert.equal(calculateRentConversion("12000", "", 5).monthlyWon, 500_000);
});

test("전세가 없거나 보증금이 전세 이상이면 계산하지 않는다", () => {
    assert.deepEqual(calculateRentConversion("", "3000", 5), { ok: false, jeonse: "REQUIRED" });
    assert.deepEqual(calculateRentConversion("0", "", 5), { ok: false, jeonse: "REQUIRED" });
    assert.deepEqual(calculateRentConversion("3000", "3000", 5), {
        ok: false,
        deposit: "DEPOSIT_NOT_LESS",
    });
});

test("한국어 큰 숫자는 만 단위로 끊는다", () => {
    assert.equal(formatManwonKo(1_125_000), "112만 5,000");
    assert.equal(formatManwonKo(620_000), "62만");
    assert.equal(formatManwonKo(3_500), "3,500");
    assert.equal(formatManwonKo(12_340_000), "1,234만");
});
