import type { LedgerEvidence } from "@/features/tasks/comparisonModel";
import { ledgerInputPrefill } from "./ledgerInput";
export const comparisonDraft = { ...ledgerInputPrefill, use: "다세대주택" };
export function createComparisonEvidence(view: string): LedgerEvidence {
  if (view === "missing" || view === "loading" || view === "error")
    return { building: null, ownerMatch: "NO_REGISTRY", registryDate: null };
  return {
    building: {
      checkedAt: "2026-11-01T15:00:00+09:00",
      unitMatchStatus: view === "noUnit" ? "NOT_FOUND" : "MATCHED",
      buildingName: "개발 예시 건물",
      mainPurpose: "공동주택",
      detailPurpose: "다세대주택",
      approvalDate: null,
      isUnitFound: view !== "noUnit",
      unit:
        view === "noUnit"
          ? null
          : {
              dong: "101",
              ho: view === "different" ? "302" : "301",
              purpose: "다세대주택",
              exclusiveArea: 29.8,
            },
    },
    ownerMatch:
      view === "noRegistry" ? "NO_REGISTRY" : view === "different" ? "NOT_MATCHED" : "MATCHED",
    registryDate: view === "noRegistry" ? null : "10.20 · 개발 예시",
  };
}
