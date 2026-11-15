import type { ClauseCheckResult, ClauseCheckStatus, StandardClause } from "@/types/api";

export const MAX_CLAUSE_TEXT = 3000;
export type ClauseTextIssue = "required" | "tooLong" | null;
/** 후보. 사용자가 반영하기 전에는 수동 선택에 섞이지 않는다. */
export type ClauseCandidate = Record<string, ClauseCheckStatus>;
const STATUSES: ClauseCheckStatus[] = ["INCLUDED", "MISSING", "UNCLEAR"];

/** 서버와 같은 기준: 공백뿐이면 required, UTF-16 단위 3,000자 초과는 tooLong. 자르지 않는다. */
export function clauseTextIssue(text: string): ClauseTextIssue {
  if (!text.trim()) return "required";
  return text.length > MAX_CLAUSE_TEXT ? "tooLong" : null;
}

/**
 * 브라우저 미리 가리기. 전화번호만 가린다. 대화방용 참여자 가리기는 "[특약]" 같은 계약서 머리글까지 지우므로 쓰지 않는다.
 * 서버가 확인 여부와 무관하게 다시 가리며, 모든 이름·주소를 찾는다고 보장하지 않는다.
 */
export function maskClauseText(text: string) {
  let count = 0;
  const masked = text.replace(
    /(?<!\d)(?:\+82[-. ]?(?:0)?1[016789]|01[016789])[-. ]?\d{3,4}[-. ]?\d{4}(?!\d)/g,
    () => {
      count++;
      return "[전화번호]";
    },
  );
  return { text: masked, count };
}

/** API 응답이 어긋나면 일부만 쓰지 않고 통째로 버린다. 서버의 requestMessage 는 쓰지 않고 화면에서 원문으로 다시 만든다. */
export function parseClauseCheck(value: unknown, clauses: StandardClause[]): ClauseCandidate {
  if (!value || typeof value !== "object") throw new Error("Invalid clause check");
  const result = value as Partial<ClauseCheckResult>;
  if (
    !Array.isArray(result.items) ||
    result.items.length !== clauses.length ||
    typeof result.requestMessage !== "string"
  )
    throw new Error("Invalid clause check");
  const candidate: ClauseCandidate = {};
  for (const item of result.items as unknown[]) {
    if (!item || typeof item !== "object") throw new Error("Invalid clause check");
    const { clauseCode, status } = item as Record<string, unknown>;
    if (
      typeof clauseCode !== "string" ||
      !clauses.some((c) => c.clauseCode === clauseCode) ||
      Object.hasOwn(candidate, clauseCode) ||
      !STATUSES.includes(status as ClauseCheckStatus)
    )
      throw new Error("Invalid clause check");
    candidate[clauseCode] = status as ClauseCheckStatus;
  }
  return candidate;
}

/** 이미 사용자가 고른 값 중 후보가 바꿀 것만 */
export function candidateChanges(
  selections: Partial<Record<string, ClauseCheckStatus>>,
  candidate: ClauseCandidate,
) {
  return Object.keys(candidate).filter(
    (code) => selections[code] !== undefined && selections[code] !== candidate[code],
  );
}

/** 후보로 채운 항목은 사용자가 그 항목의 선택을 직접 누를 때까지 확인되지 않은 것으로 둔다. */
export function applyCandidate(
  selections: Partial<Record<string, ClauseCheckStatus>>,
  unconfirmed: ReadonlySet<string>,
  candidate: ClauseCandidate,
) {
  const next = new Set(unconfirmed);
  for (const code of Object.keys(candidate)) next.add(code);
  return { selections: { ...selections, ...candidate }, unconfirmed: next };
}

export function confirmClause(unconfirmed: ReadonlySet<string>, code: string) {
  const next = new Set(unconfirmed);
  next.delete(code);
  return next;
}
