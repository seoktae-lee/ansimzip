import { api } from "@/lib/api";
import type { StandardClause } from "@/types/api";
/** 법무부·국토부 원문 목록. 클라이언트에서 원문을 만들거나 보완하지 않는다. */
export function getStandardClauses() {
  return api<StandardClause[]>("/standard-clauses");
}
