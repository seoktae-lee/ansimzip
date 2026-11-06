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
/** 기존 날짜와 합친 뒤 순서가 어긋나도 수동 화면에서 바로잡을 수 있게 한다. */
export function extractionEditDraft(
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
  return draft;
}
export function extractionDraft(
  cards: ExtractionCard[],
  base: ManualScheduleDraft = emptySchedule(),
): ManualScheduleDraft | null {
  const draft = extractionEditDraft(cards, base);
  return draft && !Object.keys(validateSchedule(draft)).length ? draft : null;
}
