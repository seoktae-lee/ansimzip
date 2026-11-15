import type {
  BuildingLedgerResponse,
  BusinessStatusResponse,
  ClauseCheckResult,
  StandardClause,
} from "@/types/api";

// API.md 8-6 계약 중 외부 조회. 사업자 상태 · 건축물대장은 [미확정] — 실제 응답 확인 후 바뀔 수 있다.

export const businessStatusMock: BusinessStatusResponse = {
  businessNumber: "1234567890",
  status: "ACTIVE",
  closedDate: null,
  checkedAt: "2026-11-03T10:05:00+09:00",
};

export const buildingLedgerMock: BuildingLedgerResponse = {
  unitMatchStatus: "MATCHED",
  checkedAt: "2026-11-01T15:00:00+09:00",
  buildingName: "OO빌라",
  mainPurpose: "공동주택",
  detailPurpose: "다세대주택",
  approvalDate: "2003-05-12",
  unit: { dong: "101", ho: "1204", exclusiveArea: 49.93, purpose: "다세대주택" },
  isUnitFound: true,
};

export const standardClausesMock: StandardClause[] = [
  {
    clauseCode: "NO_NEW_MORTGAGE_UNTIL_MOVE_IN",
    order: 1,
    originalText: "(표준계약서 원문)",
    source: "주택임대차표준계약서(법무부·국토교통부)",
    sourceUrl: "",
  },
];

export const clauseCheckResultMock: ClauseCheckResult = {
  items: [{ clauseCode: "NO_NEW_MORTGAGE_UNTIL_MOVE_IN", status: "MISSING" }],
  requestMessage:
    "안녕하세요. 계약서 특약에 아래 표준계약서 특약을 넣어 주실 수 있을까요?\n\n1. (원문)",
};
