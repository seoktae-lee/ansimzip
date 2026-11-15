import assert from "node:assert/strict";
import { test } from "node:test";
import { canCompleteLedger, compareLedger } from "../src/features/tasks/comparisonModel.ts";
const draft = {
    address: {},
    dong: "101동",
    ho: "301호",
    use: "다세대주택",
    exclusiveAreaM2: "29.80",
};
const evidence = {
    building: {
        isUnitFound: true,
        unit: { dong: "101", ho: "301", purpose: "다세대주택", exclusiveArea: 29.8 },
    },
    ownerMatch: "MATCHED",
    registryDate: "10.20",
};
test("동호 접미사와 소수 표기 차이는 같게 보지만 용도 종류를 추정하지 않는다", () => {
    assert.equal(
        compareLedger(draft, evidence).every((row) => row.matches),
        true,
    );
    assert.equal(
        compareLedger({ ...draft, use: "주택" }, evidence).find((row) => row.key === "use").matches,
        false,
    );
});
test("없는 호실·비어 있는 면적·확인하지 않은 소유자를 일치로 표시하지 않는다", () => {
    const rows = compareLedger(
        { ...draft, exclusiveAreaM2: null },
        {
            ...evidence,
            building: { ...evidence.building, isUnitFound: false },
            ownerMatch: "NO_REGISTRY",
        },
    );
    assert.equal(
        rows.every((row) => !row.matches),
        true,
    );
});
test("다른 동호와 작은 면적 차이도 반올림해 일치시키지 않는다", () => {
    const rows = compareLedger({ ...draft, ho: "302", exclusiveAreaM2: "29.8001" }, evidence);
    assert.equal(rows.find((row) => row.key === "unit").matches, false);
    assert.equal(rows.find((row) => row.key === "area").matches, false);
});

test("Number 변환으로 사라지는 소수 차이도 일치로 바꾸지 않는다", () => {
    assert.equal(
        compareLedger({ ...draft, exclusiveAreaM2: "29.80000000000000001" }, evidence).find(
            (row) => row.key === "area",
        ).matches,
        false,
    );
    assert.equal(
        compareLedger({ ...draft, exclusiveAreaM2: "029.800000" }, evidence).find(
            (row) => row.key === "area",
        ).matches,
        true,
    );
});

test("완료는 네 항목 일치·조회 성공·같은 집 원본·날짜 확인이 모두 필요하다", () => {
    const rows = compareLedger(draft, evidence);
    assert.equal(canCompleteLedger(rows, true, true, true), true);
    assert.equal(canCompleteLedger(rows, false, true, true), false);
    assert.equal(canCompleteLedger(rows, true, false, true), false);
    assert.equal(canCompleteLedger(rows, true, true, false), false);
    assert.equal(canCompleteLedger([], true, true, true), false);
    for (const status of ["NO_REGISTRY", "NOT_PROVIDED", "NOT_MATCHED"]) {
        assert.equal(
            canCompleteLedger(
                compareLedger(draft, { ...evidence, ownerMatch: status }),
                true,
                true,
                true,
            ),
            false,
        );
    }
    for (const index of [0, 1, 2, 3]) {
        assert.equal(
            canCompleteLedger(
                rows.map((row, i) => ({ ...row, matches: i === index ? false : row.matches })),
                true,
                true,
                true,
            ),
            false,
        );
    }
});
