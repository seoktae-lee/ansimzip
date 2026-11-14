import type { ExtractionCard } from "./extractionModel.ts";
import { isCalendarDate } from "./manualModel.ts";

const fields = {
  DOWN_PAYMENT: "downPaymentDate",
  BALANCE: "balanceDate",
  BROKER_FEE: "brokerFeeDate",
} as const;
/** API가 깨졌을 때 임의 날짜/등기부/자유 제목을 저장 초안에 섞지 않는다. */
export function liveExtractionCards(value: unknown): ExtractionCard[] {
  if (!value || typeof value !== "object") throw new Error("Invalid extraction");
  const result = value as { isEmpty?: unknown; candidates?: unknown };
  if (
    typeof result.isEmpty !== "boolean" ||
    !Array.isArray(result.candidates) ||
    result.candidates.length > 3 ||
    result.isEmpty !== (result.candidates.length === 0)
  )
    throw new Error("Invalid extraction");
  const seen = new Set<string>();
  return result.candidates.map((candidate: unknown) => {
    if (!candidate || typeof candidate !== "object") throw new Error("Invalid candidate");
    const c = candidate as Record<string, unknown>;
    if (
      typeof c.eventType !== "string" ||
      !Object.hasOwn(fields, c.eventType) ||
      seen.has(c.eventType) ||
      typeof c.tempId !== "string" ||
      !c.tempId ||
      c.title !== null ||
      typeof c.date !== "string" ||
      !isCalendarDate(c.date) ||
      (c.time !== null &&
        (c.eventType !== "DOWN_PAYMENT" ||
          typeof c.time !== "string" ||
          !/^(?:[01]\d|2[0-3]):[0-5]\d$/.test(c.time))) ||
      (c.flag !== null &&
        (typeof c.flag !== "object" ||
          !["PAST_DATE", "DATE_ORDER"].includes(String((c.flag as { code?: unknown })?.code))))
    )
      throw new Error("Invalid candidate");
    seen.add(c.eventType);
    return {
      field: fields[c.eventType as keyof typeof fields],
      date: c.date,
      time: c.time as string | null,
      title: "",
      evidence: "",
      needsCheck: c.flag !== null,
    };
  });
}
