import type { BuildingLedgerResponse, OwnerNameMatch } from "@/types/api";
import type { ContractLedgerDraft } from "./ledgerModel";
export type LedgerEvidence = {
  building: BuildingLedgerResponse | null;
  ownerMatch: OwnerNameMatch;
  registryDate: string | null;
};
export type ComparisonRow = {
  key: "unit" | "owner" | "use" | "area";
  contract: string | null;
  official: string | null;
  matches: boolean;
};
const text = (value: string | null | undefined) => value?.trim().normalize("NFC") || null;
const unitPart = (value: string | null | undefined, suffix: string) =>
  text(value)
    ?.replace(new RegExp(`${suffix}$`), "")
    .trim() || null;
/** 계약서 소수를 Number로 먼저 반올림하면 작은 차이도 일치로 바뀔 수 있다. */
function decimal(value: string) {
  const parts = /^(\d+)(?:\.(\d+))?(?:e([+-]?\d+))?$/i.exec(value);
  if (!parts) return null;
  const digits = (parts[1] + (parts[2] ?? "")).replace(/^0+/, "");
  const zeros = digits.length - digits.replace(/0+$/, "").length;
  return `${digits.slice(0, digits.length - zeros) || "0"}:${(parts[2]?.length ?? 0) - Number(parts[3] ?? 0) - zeros}`;
}
export function compareLedger(
  draft: ContractLedgerDraft,
  evidence: LedgerEvidence,
): ComparisonRow[] {
  const unit = evidence.building?.isUnitFound ? evidence.building.unit : null;
  const contractDong = unitPart(draft.dong, "동");
  const contractHo = unitPart(draft.ho, "호");
  const officialDong = unitPart(unit?.dong, "동");
  const officialHo = unitPart(unit?.ho, "호");
  const joinUnit = (dong: string | null, ho: string | null) =>
    [dong ? `${dong}동` : null, ho ? `${ho}호` : null].filter(Boolean).join(" ") || null;
  const use = text(unit?.purpose);
  const area = unit?.exclusiveArea;
  const validArea = typeof area === "number" && Number.isFinite(area) && area > 0;
  return [
    {
      key: "unit",
      contract: joinUnit(contractDong, contractHo),
      official: joinUnit(officialDong, officialHo),
      matches: Boolean(
        contractHo && officialHo && contractHo === officialHo && contractDong === officialDong,
      ),
    },
    { key: "owner", contract: null, official: null, matches: evidence.ownerMatch === "MATCHED" },
    {
      key: "use",
      contract: text(draft.use),
      official: use,
      matches: Boolean(text(draft.use) && use && text(draft.use) === use),
    },
    {
      key: "area",
      contract: draft.exclusiveAreaM2,
      official: validArea ? String(area) : null,
      matches: Boolean(
        draft.exclusiveAreaM2 &&
        validArea &&
        decimal(draft.exclusiveAreaM2) === decimal(String(area)),
      ),
    },
  ];
}

/** 이름만 같다고 다른 집의 결과나 미확인 항목을 완료로 보지 않는다. */
export function canCompleteLedger(
  rows: ComparisonRow[],
  ready: boolean,
  datesConfirmed: boolean,
  ownerConfirmed: boolean,
) {
  return (
    ready &&
    rows.length === 4 &&
    rows.every((row) => row.matches) &&
    datesConfirmed &&
    ownerConfirmed
  );
}
