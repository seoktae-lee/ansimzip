import type { ManualScheduleRequest, ManualScheduleResponse } from "../../types/api.ts";
import type { ManualScheduleDraft } from "./manualModel.ts";
export function scheduleWrite(draft: ManualScheduleDraft, revision: number): ManualScheduleRequest {
  return {
    revision,
    downPaymentDate: draft.downPaymentDate || null,
    downPaymentTime: draft.downPaymentTime || null,
    balanceDate: draft.balanceDate || null,
    brokerFeeDate: draft.brokerFeeDate || null,
    registryCheckDate: draft.registryCheckDate || null,
    extras: draft.extras.map((row) => ({
      ...row,
      kind: row.kind ?? "CUSTOM",
      title: row.title.trim(),
      time: row.time || null,
    })),
  };
}
export function scheduleDraft(snapshot: ManualScheduleResponse): ManualScheduleDraft {
  return {
    downPaymentDate: snapshot.downPaymentDate ?? "",
    downPaymentTime: snapshot.downPaymentTime ?? "",
    balanceDate: snapshot.balanceDate ?? "",
    brokerFeeDate: snapshot.brokerFeeDate ?? "",
    registryCheckDate: snapshot.registryCheckDate ?? "",
    extras: snapshot.extras.map((row) => ({ ...row, time: row.time ?? "" })),
  };
}
