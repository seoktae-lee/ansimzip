import {
  emptySchedule,
  validateSchedule,
  type DateField,
  type ManualScheduleDraft,
} from "./manualModel.ts";
/** 시안 5의 표시 모델. API에 없는 등기부 확인 필드를 DTO에 추가하지 않는다. */
export type ExtractionCard = {
  field: DateField;
  date: string;
  time: string | null;
  title: string;
  evidence: string;
  needsCheck?: boolean;
};
export function extractionDraft(
  cards: ExtractionCard[],
  base: ManualScheduleDraft = emptySchedule(),
): ManualScheduleDraft | null {
  if (!cards.length || new Set(cards.map((card) => card.field)).size !== cards.length) return null;
  const draft = { ...base, extras: base.extras.map((extra) => ({ ...extra })) };
  for (const card of cards) {
    if (!card.date) return null;
    draft[card.field] = card.date;
    if (card.field === "downPaymentDate") draft.downPaymentTime = card.time ?? "";
  }
  return Object.keys(validateSchedule(draft)).length ? null : draft;
}
