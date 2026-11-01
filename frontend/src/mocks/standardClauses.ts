import type { StandardClause } from "@/types/api";
/** 법률 문구를 만들지 않는다. 개발용 원문 자리표시자임을 문구·출처 모두에 표시한다. */
export const previewStandardClauses: StandardClause[] = [
  {
    clauseCode: "PREVIEW_1",
    order: 1,
    originalText: "[개발용 자리표시자 A · 실제 표준계약서 특약이 아닙니다]",
    source: "개발 예시 · 법률 문안으로 사용하지 마세요",
    sourceUrl: "",
  },
  {
    clauseCode: "PREVIEW_2",
    order: 2,
    originalText: "[개발용 자리표시자 B · 실제 표준계약서 특약이 아닙니다]",
    source: "개발 예시 · 법률 문안으로 사용하지 마세요",
    sourceUrl: "",
  },
];
