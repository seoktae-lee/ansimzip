import { api } from "@/lib/api";
import type { BuildingLedgerResponse } from "@/types/api";
export async function getBuildingLedger(
  input: { pnu: string; dong: string | null; ho: string | null },
  signal?: AbortSignal,
) {
  const query = new URLSearchParams({ pnu: input.pnu });
  if (input.dong) query.set("dong", input.dong);
  if (input.ho) query.set("ho", input.ho);
  const result = await api<BuildingLedgerResponse>(`/building-ledgers?${query}`, { signal });
  const states = ["MATCHED", "NOT_FOUND", "AMBIGUOUS", "NOT_REQUESTED", "INCOMPLETE"];
  if (
    !states.includes(result.unitMatchStatus) ||
    !Number.isFinite(Date.parse(result.checkedAt)) ||
    result.isUnitFound !== (result.unitMatchStatus === "MATCHED") ||
    (result.isUnitFound
      ? !result.unit ||
        !(result.unit.exclusiveArea > 0) ||
        !Number.isFinite(result.unit.exclusiveArea)
      : result.unit !== null)
  )
    throw new Error("Invalid building ledger response");
  return result;
}
