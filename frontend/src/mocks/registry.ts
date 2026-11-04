import type { OwnerMatchResponse, RegistryCheckResponse } from "@/types/api";

/** API.md 8-7 GET /registry-checks/{id} — 전입 다음 날 확인 */
export const registryCheckMock: RegistryCheckResponse = {
  id: 41,
  purpose: "AFTER_MOVE_IN",
  issuedAt: "2026-11-29T08:12:00+09:00",
  isStale: false,
  pendingApplication: false,
  base: { id: 33, purpose: "BEFORE_CONTRACT", issuedAt: "2026-10-18T14:00:00+09:00" },
  summary: { needsCheckCount: 1, violationCount: 0 },
  address: { result: "NO_ISSUE", isMatched: true },
  ownership: {
    result: "NO_ISSUE",
    ownerNameMatch: "MATCHED",
    hasTrust: false,
    isOwnerChanged: false,
  },
  mortgage: {
    result: "NO_ISSUE",
    count: 1,
    maxClaimTotal: 36000000,
    newCount: 0,
    isSourceMismatch: false,
    items: [
      {
        rankNo: "1",
        receiptDate: "2021-10-01",
        receiptNo: "161941",
        maxClaimAmount: 36000000,
        isNew: false,
      },
    ],
  },
  restriction: {
    result: "NEEDS_CHECK",
    newCount: 1,
    isSourceMismatch: false,
    items: [
      {
        type: "PROVISIONAL_SEIZURE",
        section: "GAP",
        rankNo: "4",
        receiptDate: "2026-10-24",
        receiptNo: "5636",
        isNew: true,
      },
    ],
  },
  createdAt: "2026-11-29T08:13:00+09:00",
};

/** API.md 8-7 POST /registry-checks/owner-match */
export const ownerMatchMock: OwnerMatchResponse = {
  ownerNameMatch: "MATCHED",
  registryCheckId: 33,
  issuedAt: "2026-10-18T14:00:00+09:00",
};
