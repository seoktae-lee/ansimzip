import type { ContractResponse, LeaseType, UpdateContractRequest } from "../../types/api.ts";
import { isCalendarDate } from "./manualModel.ts";

/** 서버 상한 1,000억 원(내계약_API.md)을 만 원 단위로. */
export const MAX_MANWON = 10_000_000;
export type ConditionsDraft = {
  moveInDate: string;
  leaseType: LeaseType | "";
  /** 시안처럼 만 원 단위로 받는다. 원 단위 정확도를 위해 소수 넷째 자리까지 허용 */
  deposit: string;
  monthlyRent: string;
};
export type ConditionField = "moveInDate" | "deposit" | "monthlyRent";
export type ConditionsErrors = Partial<Record<ConditionField, "date" | "amount" | "amountRange">>;
/** PATCH /contracts/current 중 이 화면이 보내는 키만. */
export type ConditionsPatch = Pick<
  UpdateContractRequest,
  "moveInDate" | "leaseType" | "deposit" | "monthlyRent"
>;

export function emptyConditions(): ConditionsDraft {
  return { moveInDate: "", leaseType: "", deposit: "", monthlyRent: "" };
}

export function conditionsFromContract(contract: ContractResponse): ConditionsDraft {
  return {
    moveInDate: contract.moveInDate ?? "",
    leaseType: contract.leaseType ?? "",
    deposit: manwonText(contract.deposit),
    monthlyRent: manwonText(contract.monthlyRent),
  };
}

/** 원 → 만 원 글자. 부동소수점 나눗셈 없이 자릿수로 자른다. */
export function manwonText(won: number | null): string {
  if (won === null) return "";
  const whole = Math.floor(won / 10_000);
  const rest = String(won % 10_000)
    .padStart(4, "0")
    .replace(/0+$/, "");
  return rest ? `${whole}.${rest}` : String(whole);
}

/** 만 원 글자 → 원. 빈칸은 null, 형식 오류·범위 초과는 문자열로 알린다. */
export function parseManwon(text: string): number | null | "amount" | "amountRange" {
  const value = text.replace(/[,\s]/g, "");
  if (!value) return null;
  const match = /^(\d+)(?:\.(\d{1,4}))?$/.exec(value);
  if (!match) return "amount";
  const whole = Number(match[1]);
  if (whole > MAX_MANWON) return "amountRange";
  const won = whole * 10_000 + Number((match[2] ?? "").padEnd(4, "0"));
  return won > MAX_MANWON * 10_000 ? "amountRange" : won;
}

export function validateConditions(draft: ConditionsDraft): ConditionsErrors {
  const errors: ConditionsErrors = {};
  if (draft.moveInDate && !isCalendarDate(draft.moveInDate)) errors.moveInDate = "date";
  for (const field of ["deposit", "monthlyRent"] as const) {
    if (field === "monthlyRent" && draft.leaseType === "JEONSE") continue;
    const parsed = parseManwon(draft[field]);
    if (typeof parsed === "string") errors[field] = parsed;
  }
  return errors;
}

/** 저장된 값과 다른 키만 보낸다. 같은 값이면 빈 객체라 PATCH를 생략한다. */
export function conditionsPatch(draft: ConditionsDraft, saved: ContractResponse): ConditionsPatch {
  const next = {
    moveInDate: draft.moveInDate || null,
    leaseType: draft.leaseType || null,
    deposit: parseManwon(draft.deposit) as number | null,
    // 전세로 바꾸면 남아 있던 월세를 지운다.
    monthlyRent:
      draft.leaseType === "JEONSE" ? null : (parseManwon(draft.monthlyRent) as number | null),
  };
  const patch: ConditionsPatch = {};
  if (next.moveInDate !== saved.moveInDate) patch.moveInDate = next.moveInDate;
  if (next.leaseType !== saved.leaseType) patch.leaseType = next.leaseType;
  if (next.deposit !== saved.deposit) patch.deposit = next.deposit;
  if (next.monthlyRent !== saved.monthlyRent) patch.monthlyRent = next.monthlyRent;
  return patch;
}
