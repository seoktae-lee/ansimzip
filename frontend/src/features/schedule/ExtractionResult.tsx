import { useRef, useState } from "react";
import { useTranslation } from "react-i18next";
import { CircleAlert } from "lucide-react";
import { StepHeader } from "@/components/app/StepHeader";
import { BottomCTA } from "@/components/app/BottomCTA";
import { formatTimelineDate } from "@/features/timeline/model";
import { DATE_FIELDS, MANUAL_DATE_FIELDS } from "./manualModel";
import { extractionDraft, extractionEditDraft, type ExtractionCard } from "./extractionModel";
import type { ManualScheduleDraft } from "./manualModel";
type Props = {
  live?: boolean;
  cards: ExtractionCard[];
  base?: ManualScheduleDraft | null;
  onBack: () => void;
  onEdit: (draft: ManualScheduleDraft) => void;
  onConfirm: (draft: ManualScheduleDraft) => void | Promise<void>;
  onEmptyEdit: () => void;
  saveNote?: string;
  saveErrorText?: string;
};
export function ExtractionResult({
  live = false,
  cards,
  base,
  onBack,
  onEdit,
  onConfirm,
  onEmptyEdit,
  saveNote,
  saveErrorText,
}: Props) {
  const { t, i18n } = useTranslation();
  const busy = useRef(false);
  const [saving, setSaving] = useState(false);
  const [saveError, setSaveError] = useState(false);
  const draft = extractionDraft(cards, base ?? undefined);
  const editableDraft = extractionEditDraft(cards, base ?? undefined);
  const empty = cards.length === 0;
  async function confirm() {
    if (!draft || busy.current) return;
    busy.current = true;
    setSaving(true);
    setSaveError(false);
    try {
      await onConfirm(draft);
    } catch {
      setSaveError(true);
    } finally {
      busy.current = false;
      setSaving(false);
    }
  }
  return (
    <>
      <StepHeader
        context={t("extraction.title")}
        onBack={() => {
          if (!busy.current) onBack();
        }}
      />
      <section className="space-y-4 px-6 pt-4 pb-8">
        <h1 className="font-display text-title">
          {empty
            ? t("extraction.emptyTitle")
            : t("extraction.count", { total: String(cards.length) })}
        </h1>
        <p className="text-body text-fg-muted">
          {t(empty ? "extraction.emptyIntro" : live ? "extraction.liveIntro" : "extraction.intro")}
        </p>
        {empty && (
          <>
            <ol className="bg-surface text-label list-inside list-decimal space-y-3 rounded-lg p-4">
              {(["dateHint", "shortHint", "manualHint"] as const).map((key) => (
                <li key={key}>{t(`emptySchedule.${key}`)}</li>
              ))}
            </ol>
            <p className="text-caption text-fg-muted">{t("emptySchedule.discarded")}</p>
          </>
        )}
        {draft && cards.length < (live ? MANUAL_DATE_FIELDS.length : DATE_FIELDS.length) && (
          <p role="status" className="bg-surface text-label rounded-lg p-4">
            {t("emptySchedule.partial")}
          </p>
        )}
        {!empty && !draft && (
          <p role="alert" className="text-label">
            {t("extraction.invalid")}
          </p>
        )}
        {draft && (
          <ul className="space-y-3" aria-label={t("extraction.cards")}>
            {cards.map((card) => (
              <li key={card.field} className="bg-surface space-y-2 rounded-lg p-4">
                <div className="text-label flex flex-wrap items-start justify-between gap-2 font-semibold">
                  <span>{card.title}</span>
                  <span>
                    {formatTimelineDate(card.date, i18n.language)} {card.time}
                  </span>
                </div>
                {!live && (
                  <blockquote className="text-caption text-fg-muted break-words">
                    “{card.evidence}”
                  </blockquote>
                )}
              </li>
            ))}
          </ul>
        )}
        {draft && cards.some((card) => card.needsCheck) && (
          <aside className="bg-amber-tint border-amber space-y-3 rounded-lg border p-4">
            <h2 className="text-label text-amber flex items-center gap-2 font-semibold">
              <CircleAlert className="size-5" aria-hidden />
              {t("extraction.check")}
            </h2>
            <p className="text-body">
              {t(live ? "extraction.liveCheck" : "extraction.registryNotice")}
            </p>
            {!live && (
              <p className="text-caption text-fg-muted">{t("extraction.registryPending")}</p>
            )}
          </aside>
        )}
        <p className="text-caption text-fg-muted">
          {t(live ? "extraction.liveNotice" : "extraction.exampleNotice")}
        </p>
        {saveError && (
          <p role="alert" className="bg-surface text-label rounded-lg p-4">
            {saveErrorText ?? t("scheduleManual.saveError")}
          </p>
        )}
      </section>
      <BottomCTA
        primary={{
          label: empty
            ? t("emptySchedule.manual")
            : saveError
              ? t("scheduleManual.retrySave")
              : t("extraction.confirm"),
          loading: saving,
          disabled: !empty && !draft,
          onClick: () => {
            if (empty) onEmptyEdit();
            else void confirm();
          },
        }}
        secondary={{
          label: empty ? t("extraction.restart") : t("extraction.edit"),
          disabled: saving || (!empty && !editableDraft),
          onClick: () => {
            if (empty) onBack();
            else if (editableDraft) onEdit(editableDraft);
          },
        }}
        note={saveNote ?? t("extraction.notSaved")}
      />
    </>
  );
}
