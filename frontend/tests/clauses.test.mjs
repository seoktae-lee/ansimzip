import assert from "node:assert/strict";
import { test } from "node:test";
import {
    usableClauseCatalog,
    clauseProgress,
    missingClauseRequest,
} from "../src/features/tasks/clauseModel.ts";
const clauses = [
    { clauseCode: "B", order: 2, originalText: " [원문 B]\n둘째 줄 ", source: "개발 예시" },
    { clauseCode: "A", order: 1, originalText: "원문 A", source: "개발 예시" },
];
test("누락 요청은 순서대로 원문을 그대로 붙이며 포함된 항목을 새로 요청하지 않는다", () => {
    const request = missingClauseRequest(clauses, { A: "INCLUDED", B: "MISSING" });
    assert.ok(request.endsWith(clauses[0].originalText));
    assert.equal(request.includes("원문 A"), false);
    assert.ok(
        missingClauseRequest(clauses, { A: "MISSING", B: "MISSING" }).indexOf("원문 A") <
            missingClauseRequest(clauses, { A: "MISSING", B: "MISSING" }).indexOf("[원문 B]"),
    );
});
test("미확인·불명확·빈 목록을 모두 확인한 것으로 보거나 누락으로 단정하지 않는다", () => {
    assert.equal(missingClauseRequest(clauses, { A: "MISSING" }), null);
    assert.equal(missingClauseRequest(clauses, { A: "MISSING", B: "UNCLEAR" }), null);
    assert.equal(clauseProgress([], {}).allIncluded, false);
    assert.equal(clauseProgress(clauses, { A: "INCLUDED", B: "UNCLEAR" }).allIncluded, false);
});
test("모두 포함일 때만 완료하며 중복 코드·빈 원문으로 완료하지 않는다", () => {
    assert.equal(clauseProgress(clauses, { A: "INCLUDED", B: "INCLUDED" }).allIncluded, true);
    assert.equal(usableClauseCatalog([clauses[0], clauses[0]]), false);
    assert.equal(usableClauseCatalog([{ ...clauses[0], originalText: " " }]), false);
});
