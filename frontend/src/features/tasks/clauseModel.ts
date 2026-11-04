import type { ClauseCheckStatus, StandardClause } from "@/types/api";
export type ClauseSelections = Partial<Record<string, ClauseCheckStatus>>;
export function usableClauseCatalog(clauses: StandardClause[]): boolean {
  return (
    clauses.length > 0 &&
    new Set(clauses.map((c) => c.clauseCode)).size === clauses.length &&
    clauses.every(
      (c) =>
        c.clauseCode.trim() &&
        c.originalText.trim() &&
        c.source.trim() &&
        Number.isInteger(c.order) &&
        c.order > 0,
    )
  );
}
export function clauseProgress(clauses: StandardClause[], selections: ClauseSelections) {
  const valid = usableClauseCatalog(clauses);
  const missing = clauses
    .filter((c) => selections[c.clauseCode] === "MISSING")
    .toSorted((a, b) => a.order - b.order);
  const allDecided =
    valid &&
    clauses.every(
      (c) => selections[c.clauseCode] === "INCLUDED" || selections[c.clauseCode] === "MISSING",
    );
  return {
    missing,
    allDecided,
    allIncluded: valid && clauses.every((c) => selections[c.clauseCode] === "INCLUDED"),
    hasUnclear: clauses.some((c) => selections[c.clauseCode] === "UNCLEAR"),
  };
}
/** 요청 인사만 고정 템플릿이다. 특약 부분은 원문을 그대로 연결하고, 번역하거나 새로 쓰지 않는다. */
export function missingClauseRequest(
  clauses: StandardClause[],
  selections: ClauseSelections,
): string | null {
  const progress = clauseProgress(clauses, selections);
  if (!progress.allDecided || progress.missing.length === 0) return null;
  return (
    "안녕하세요. 주택임대차 표준계약서에 있는 아래 특약을 계약서에 넣어 주실 수 있을까요?\n\n" +
    progress.missing.map((c) => c.originalText).join("\n\n")
  );
}
