import type { ContractResponse, TimelineEvent } from "../../types/api.ts";
import { createEmptyDuringTimeline } from "../timeline/model.ts";

/** 수동 입력은 세 날짜만. 기존 등기부 날짜는 API 호환/보존용으로만 유지한다. */
export const MANUAL_DATE_FIELDS = ["downPaymentDate", "balanceDate", "brokerFeeDate"] as const;
export const DATE_FIELDS = [...MANUAL_DATE_FIELDS, "registryCheckDate"] as const;
export type DateField = (typeof DATE_FIELDS)[number];
export type ExtraScheduleKind =
  "MOVE_IN" | "MOVE_IN_REPORT" | "FIXED_DATE" | "INTERIM_PAYMENT" | "CUSTOM";
export type ExtraSchedule = {
  id: string;
  title: string;
  date: string;
  time: string;
  kind?: ExtraScheduleKind;
};
/** 화면 초안이다. registryCheckDate·시각은 Contract DTO의 필드가 아니다. */
export type ManualScheduleDraft = Record<DateField, string> & {
  downPaymentTime: string;
  extras: ExtraSchedule[];
};
export type ScheduleErrors = Record<string, "date" | "time" | "order" | "required" | "long">;
export function emptySchedule(): ManualScheduleDraft {
  return {
    downPaymentDate: "",
    balanceDate: "",
    brokerFeeDate: "",
    registryCheckDate: "",
    downPaymentTime: "",
    extras: [],
  };
}

export function isCalendarDate(value: string) {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(value)) return false;
  const [year, month, day] = value.split("-").map(Number);
  const leap = year % 4 === 0 && (year % 100 !== 0 || year % 400 === 0);
  const days = [31, leap ? 29 : 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31];
  return year >= 1 && month >= 1 && month <= 12 && day >= 1 && day <= days[month - 1];
}
const isTime = (value: string) => /^([01]\d|2[0-3]):[0-5]\d$/.test(value);
export function validateSchedule(draft: ManualScheduleDraft): ScheduleErrors {
  const errors: ScheduleErrors = {};
  for (const field of DATE_FIELDS)
    if (draft[field] && !isCalendarDate(draft[field])) errors[field] = "date";
  if (draft.downPaymentTime && !isTime(draft.downPaymentTime)) errors.downPaymentTime = "time";
  if (draft.downPaymentTime && !draft.downPaymentDate) errors.downPaymentDate = "required";
  if (
    isCalendarDate(draft.downPaymentDate) &&
    isCalendarDate(draft.balanceDate) &&
    draft.balanceDate < draft.downPaymentDate
  )
    errors.balanceDate = "order";
  for (const extra of draft.extras) {
    if (!extra.title.trim()) errors[`${extra.id}.title`] = "required";
    else if ([...extra.title.trim()].length > 30) errors[`${extra.id}.title`] = "long";
    if (!extra.date) errors[`${extra.id}.date`] = "required";
    else if (!isCalendarDate(extra.date)) errors[`${extra.id}.date`] = "date";
    if (extra.time && !isTime(extra.time)) errors[`${extra.id}.time`] = "time";
  }
  return errors;
}
export function scheduleFromContract(contract: ContractResponse): ManualScheduleDraft {
  return {
    ...emptySchedule(),
    downPaymentDate: contract.downPaymentDate ?? contract.contractDate ?? "",
    balanceDate: contract.balanceDate ?? "",
    brokerFeeDate: contract.brokerFeeDate ?? "",
  };
}
/** 개발 미리보기 전용. 서버의 D-Day·자동 재확인·알림을 흉내 내지 않는다. */
export function manualPreviewTimeline(draft: ManualScheduleDraft) {
  const data = createEmptyDuringTimeline();
  const events: TimelineEvent[] = [];
  const definitions = [
    ["downPaymentDate", "DOWN_PAYMENT", "계약금 지불"],
    ["balanceDate", "BALANCE", "잔금 치르기"],
    ["brokerFeeDate", "BROKER_FEE", "중개보수 지급"],
    ["registryCheckDate", "OTHER", "등기부 확인"],
  ] as const;
  for (const [field, eventType, title] of definitions) {
    if (isCalendarDate(draft[field]))
      events.push({
        id: field,
        eventType,
        source: "USER",
        title,
        date: draft[field],
        time: field === "downPaymentDate" ? draft.downPaymentTime || null : null,
        dDay: null,
        flag: null,
      });
  }
  for (const extra of draft.extras) {
    if (isCalendarDate(extra.date))
      events.push({
        id: extra.id,
        eventType:
          extra.kind === "MOVE_IN" ||
          extra.kind === "MOVE_IN_REPORT" ||
          extra.kind === "INTERIM_PAYMENT"
            ? extra.kind
            : "OTHER",
        source: "USER",
        title: extra.title.trim(),
        date: extra.date,
        time: extra.time || null,
        dDay: null,
        flag: null,
      });
  }
  data.contract.date = draft.downPaymentDate || null;
  data.balance.date = draft.balanceDate || null;
  data.events = events;
  return data;
}
