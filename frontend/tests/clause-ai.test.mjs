import assert from "node:assert/strict";
import { test } from "node:test";
import {
    clauseTextIssue,
    maskClauseText,
    parseClauseCheck,
    candidateChanges,
    applyCandidate,
    confirmClause,
} from "../src/features/tasks/clauseAiModel.ts";
import { clauseProgress } from "../src/features/tasks/clauseModel.ts";
const clauses = ["A", "B", "C"].map((code, i) => ({
    clauseCode: code,
    order: i + 1,
    originalText: `원문 ${code}`,
    source: "개발 예시",
}));
const ok = {
    items: [
        { clauseCode: "A", status: "INCLUDED" },
        { clauseCode: "B", status: "MISSING" },
        { clauseCode: "C", status: "UNCLEAR" },
    ],
    requestMessage: "",
};
test("입력 길이는 서버와 같은 UTF-16 기준이며 공백뿐이면 먼저 required", () => {
    assert.equal(clauseTextIssue("   "), "required");
    assert.equal(clauseTextIssue("x".repeat(3000)), null);
    assert.equal(clauseTextIssue("x".repeat(3001)), "tooLong");
    assert.equal(clauseTextIssue(" ".repeat(3001)), "required");
});
test("미리 가리기는 전화번호만 가리고 대괄호 머리글은 건드리지 않는다", () => {
    const masked = maskClauseText("[특약] 연락 010-1234-5678 / +82 10-9999-8888");
    assert.equal(masked.text, "[특약] 연락 [전화번호] / [전화번호]");
    assert.equal(masked.count, 2);
});
test("응답은 정확히 공식 코드 전부, 허용 상태만 받고 하나라도 어긋나면 통째로 버린다", () => {
    assert.deepEqual(parseClauseCheck(ok, clauses), { A: "INCLUDED", B: "MISSING", C: "UNCLEAR" });
    const bad = [
        null,
        {},
        { ...ok, requestMessage: null },
        { ...ok, items: ok.items.slice(0, 2) },
        { ...ok, items: [...ok.items.slice(0, 2), { clauseCode: "A", status: "MISSING" }] },
        { ...ok, items: [...ok.items.slice(0, 2), { clauseCode: "Z", status: "MISSING" }] },
        { ...ok, items: [...ok.items.slice(0, 2), { clauseCode: "C", status: "included" }] },
        { ...ok, items: [...ok.items.slice(0, 2), null] },
    ];
    for (const value of bad) assert.throws(() => parseClauseCheck(value, clauses));
});
test("덮어쓸 선택만 변경으로 알리고, 후보 반영은 확인 전 상태로 남긴다", () => {
    const candidate = { A: "INCLUDED", B: "MISSING", C: "UNCLEAR" };
    assert.deepEqual(candidateChanges({ A: "INCLUDED", B: "INCLUDED" }, candidate), ["B"]);
    assert.deepEqual(candidateChanges({}, candidate), []);
    const applied = applyCandidate({ A: "MISSING" }, new Set(), candidate);
    assert.deepEqual(applied.selections, candidate);
    assert.deepEqual([...applied.unconfirmed].sort(), ["A", "B", "C"]);
});
test("전부 INCLUDED 후보를 반영해도 항목을 직접 확인하기 전에는 완료 조건이 아니다", () => {
    const all = { A: "INCLUDED", B: "INCLUDED", C: "INCLUDED" };
    const applied = applyCandidate({}, new Set(), all);
    assert.equal(clauseProgress(clauses, applied.selections).allIncluded, true);
    assert.equal(applied.unconfirmed.size, 3);
    let left = applied.unconfirmed;
    for (const code of ["A", "B", "C"]) left = confirmClause(left, code);
    assert.equal(left.size, 0);
    assert.equal(applied.unconfirmed.size, 3);
});
