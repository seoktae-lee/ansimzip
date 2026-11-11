import assert from "node:assert/strict";
import { test } from "node:test";
import {
    conditionsFromContract,
    conditionsPatch,
    emptyConditions,
    manwonText,
    parseManwon,
    validateConditions,
} from "../src/features/schedule/conditionsModel.ts";

const empty = {
    houseType: null,
    leaseType: null,
    deposit: null,
    monthlyRent: null,
    address: null,
    contractDate: null,
    downPaymentDate: null,
    interimPaymentDate: null,
    balanceDate: null,
    moveInDate: null,
    moveInReportDate: null,
    brokerFeeDate: null,
    leaseEndDate: null,
    currentPhase: "BEFORE",
    updatedAt: null,
};

test("만 원 입력을 부동소수점 오차 없이 원으로 바꾸고 상한을 서버와 맞춘다", () => {
    assert.equal(parseManwon(""), null);
    assert.equal(parseManwon("8,000"), 80_000_000);
    assert.equal(parseManwon(" 32.5 "), 325_000);
    assert.equal(parseManwon("0.0001"), 1);
    assert.equal(parseManwon("6000"), 60_000_000);
    assert.equal(parseManwon("10000000"), 100_000_000_000);
    assert.equal(parseManwon("10000000.0001"), "amountRange");
    assert.equal(parseManwon("99999999999"), "amountRange");
    for (const bad of ["-1", "1.23456", "8천", "1e3", "."])
        assert.equal(parseManwon(bad), "amount", bad);
    assert.equal(manwonText(325_000), "32.5");
    assert.equal(manwonText(80_000_000), "8000");
    assert.equal(manwonText(1), "0.0001");
    assert.equal(manwonText(null), "");
});

test("저장된 값과 다른 키만 PATCH에 넣고, 같으면 빈 객체라 요청을 생략한다", () => {
    const saved = { ...empty, leaseType: "MONTHLY", deposit: 10_000_000, monthlyRent: 550_000 };
    const draft = conditionsFromContract(saved);
    assert.deepEqual(draft, {
        moveInDate: "",
        leaseType: "MONTHLY",
        deposit: "1000",
        monthlyRent: "55",
    });
    assert.deepEqual(conditionsPatch(draft, saved), {});
    assert.deepEqual(conditionsPatch({ ...draft, moveInDate: "2026-12-05" }, saved), {
        moveInDate: "2026-12-05",
    });
    // 전세로 바꾸면 남아 있던 월세를 지운다.
    assert.deepEqual(conditionsPatch({ ...draft, leaseType: "JEONSE", deposit: "15000" }, saved), {
        leaseType: "JEONSE",
        deposit: 150_000_000,
        monthlyRent: null,
    });
    // 비우면 null로 삭제한다.
    assert.deepEqual(conditionsPatch({ ...draft, leaseType: "", deposit: "" }, saved), {
        leaseType: null,
        deposit: null,
    });
    assert.deepEqual(conditionsPatch(emptyConditions(), empty), {});
});

test("입주일·금액 오류를 칸별로 알리고 전세의 숨긴 월세 칸은 검사하지 않는다", () => {
    assert.deepEqual(validateConditions(emptyConditions()), {});
    assert.deepEqual(
        validateConditions({
            moveInDate: "2026-02-30",
            leaseType: "MONTHLY",
            deposit: "8천",
            monthlyRent: "99999999999",
        }),
        { moveInDate: "date", deposit: "amount", monthlyRent: "amountRange" },
    );
    assert.deepEqual(
        validateConditions({
            moveInDate: "2028-02-29",
            leaseType: "JEONSE",
            deposit: "8000",
            monthlyRent: "x",
        }),
        {},
    );
});
