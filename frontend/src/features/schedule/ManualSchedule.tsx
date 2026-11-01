import { useId, useRef, useState } from "react";
import { useTranslation } from "react-i18next";
import { Plus, Trash2 } from "lucide-react";
import { StepHeader } from "@/components/app/StepHeader";
import { BottomCTA } from "@/components/app/BottomCTA";
import { ActionButton } from "@/components/app/ActionButton";
import { ExtraScheduleSheet } from "./ExtraScheduleSheet";
import { SchedulePaste } from "./SchedulePaste";
import { cn } from "@/lib/utils";
import {
  MANUAL_DATE_FIELDS,
  newExtraId,
  emptySchedule,
  validateSchedule,
  type ManualScheduleDraft,
  type ScheduleErrors,
  type ExtraSchedule,
} from "./manualModel";

export type ScheduleAccess = "guest" | "member" | "loading" | "error";
export type ScheduleMode = "manual" | "auto";
type Props = {
  liveExtraction?: boolean;
  saveNote?: string;
  saveErrorText?: string;
  initialMode?: ScheduleMode;
  mode?: ScheduleMode;
  onModeChange?: (mode: ScheduleMode) => void;
  pasteAccess?: ScheduleAccess;
  onPasteRetry?: () => void;
  onPreviewCheck?: (maskedText: string) => Promise<void>;
  initialDraft?: ManualScheduleDraft;
  access: ScheduleAccess;
  onBack: () => void;
  onLogin: () => void;
  onRetry: () => void;
  onSave?: (draft: ManualScheduleDraft) => Promise<void>;
};
const INPUT =
  "bg-surface-2 text-body text-fg focus-visible:ring-lime mt-2 min-h-14 min-w-0 w-full rounded-md px-3 py-2 focus-visible:ring-2 disabled:opacity-40";
export function ManualSchedule({
  liveExtraction = false,
  initialDraft,
  saveNote,
  saveErrorText,
  access,
  onBack,
  onLogin,
  onRetry,
  onSave,
  initialMode = "manual",
  mode: controlledMode,
  onModeChange,
  pasteAccess = access,
  onPasteRetry = onRetry,
  onPreviewCheck,
}: Props) {
  const { t } = useTranslation();
  const prefix = useId();
  const busy = useRef(false);
  const form = useRef<HTMLFormElement>(null);
  const [draft, setDraft] = useState(initialDraft ?? emptySchedule);
  const [localMode, setMode] = useState<ScheduleMode>(initialMode);
  const mode = controlledMode ?? localMode;
  const [errors, setErrors] = useState<ScheduleErrors>({});
  const [saving, setSaving] = useState(false);
  const [saveError, setSaveError] = useState(false);
  const [extraOpen, setExtraOpen] = useState(false);
  const [editingExtra, setEditingExtra] = useState<ExtraSchedule | null>(null);
  const canEdit = access === "member" && !saving;
  function update(next: ManualScheduleDraft) {
    if (!canEdit) return;
    setDraft(next);
    setErrors({});
    setSaveError(false);
  }
  async function save() {
    if (!canEdit || !onSave || busy.current) return;
    const nextErrors = validateSchedule(draft);
    // 기본 날짜 칸은 선택 입력이지만, 입력기에서 덜 쓴 날짜/시각을 빈 값으로 저장하면 안 된다.
    for (const field of form.current?.querySelectorAll<HTMLInputElement>("input") ?? []) {
      if (field.validity.badInput && field.dataset.field)
        nextErrors[field.dataset.field] = field.type === "time" ? "time" : "date";
    }
    setErrors(nextErrors);
    if (Object.keys(nextErrors).length) {
      requestAnimationFrame(() =>
        form.current?.querySelector<HTMLInputElement>('[aria-invalid="true"]')?.focus(),
      );
      return;
    }
    busy.current = true;
    setSaving(true);
    setSaveError(false);
    try {
      await onSave(draft);
    } catch {
      setSaveError(true);
    } finally {
      busy.current = false;
      setSaving(false);
    }
  }
  function input(
    id: string,
    type: "date" | "time" | "text",
    label: string,
    value: string,
    change: (value: string) => void,
  ) {
    const error = errors[id];
    return (
      <label className="text-label block min-w-0 font-semibold" key={id}>
        {label}
        <input
          id={`${prefix}-${id}`}
          data-field={id}
          type={type}
          value={value}
          onChange={(event) => change(event.target.value)}
          readOnly={access === "guest"}
          disabled={access === "loading" || access === "error" || saving}
          onFocus={access === "guest" ? onLogin : undefined}
          onPointerDown={
            access === "guest"
              ? (event) => {
                  event.preventDefault();
                  onLogin();
                }
              : undefined
          }
          aria-invalid={Boolean(error)}
          aria-describedby={error ? `${prefix}-${id}-error` : undefined}
          className={INPUT}
        />
        {error && (
          <span
            id={`${prefix}-${id}-error`}
            role="alert"
            className="text-caption text-fg mt-2 block font-normal"
          >
            {t(`scheduleManual.errors.${error}`)}
          </span>
        )}
      </label>
    );
  }
  return (
    <>
      <StepHeader context={t("app.schedule")} onBack={onBack} />
      <div className="px-6 pt-4 pb-8">
        <div
          className="bg-surface grid grid-cols-2 gap-1 rounded-full p-1"
          aria-label={t("scheduleManual.mode")}
        >
          {(["auto", "manual"] as const).map((value) => (
            <button
              key={value}
              type="button"
              aria-pressed={mode === value}
              disabled={saving}
              onClick={() => {
                setMode(value);
                onModeChange?.(value);
              }}
              className={cn(
                "text-label focus-visible:ring-lime min-h-11 rounded-full font-semibold focus-visible:ring-2",
                mode === value ? "bg-lime text-ink" : "text-fg-muted",
              )}
            >
              {t(`scheduleManual.${value}`)}
            </button>
          ))}
        </div>
        <div hidden={mode !== "manual"}>
          <h1 className="font-display text-title mt-6">{t("scheduleManual.title")}</h1>
          <p className="text-caption text-fg-muted mt-3">{t("scheduleManual.optional")}</p>
          {access === "loading" && (
            <p role="status" className="text-body mt-6">
              {t("scheduleManual.loading")}
            </p>
          )}
          {access === "error" && (
            <div role="alert" className="bg-surface mt-6 space-y-3 rounded-lg p-4">
              <p>{t("scheduleManual.loadError")}</p>
              <ActionButton size="sub" variant="secondary" onClick={onRetry}>
                {t("scheduleManual.retry")}
              </ActionButton>
            </div>
          )}
          <form
            ref={form}
            noValidate
            onSubmit={(event) => {
              event.preventDefault();
              void save();
            }}
            className="mt-6 space-y-5"
          >
            {MANUAL_DATE_FIELDS.map((field, index) => (
              <div key={field}>
                <div className={field === "downPaymentDate" ? "space-y-3" : undefined}>
                  {input(
                    field,
                    "date",
                    `${index + 1} · ${t(`scheduleManual.fields.${field}`)}`,
                    draft[field],
                    (value) => update({ ...draft, [field]: value }),
                  )}
                  {field === "downPaymentDate" &&
                    input(
                      "downPaymentTime",
                      "time",
                      t("scheduleManual.time"),
                      draft.downPaymentTime,
                      (value) => update({ ...draft, downPaymentTime: value }),
                    )}
                </div>
                <p className="text-caption text-fg-muted mt-2">
                  {t(`scheduleManual.hints.${field}`)}
                </p>
              </div>
            ))}
            {/* 수동 입력 항목은 아니지만 추출로 들어온 날짜는 고치거나 지울 수 있어야 한다. 지우는 중에 칸이 사라지지 않게 처음 값도 본다 */}
            {(initialDraft?.registryCheckDate || draft.registryCheckDate) && (
              <div>
                {input(
                  "registryCheckDate",
                  "date",
                  `${MANUAL_DATE_FIELDS.length + 1} · ${t("scheduleManual.fields.registryCheckDate")}`,
                  draft.registryCheckDate,
                  (value) => update({ ...draft, registryCheckDate: value }),
                )}
                <p className="text-caption text-fg-muted mt-2">
                  {t("scheduleManual.hints.registryCheckExtracted")}
                </p>
              </div>
            )}
            {draft.extras.map((extra, index) => (
              <div key={extra.id} className="bg-surface rounded-lg p-4">
                <p className="text-label font-semibold">
                  {t("scheduleManual.extra", { count: index + 1 })} · {extra.title}
                </p>
                <p className="text-caption text-fg-muted mt-2">
                  {extra.date} {extra.time}
                </p>
                <div className="mt-2 flex flex-wrap gap-2">
                  <button
                    type="button"
                    disabled={!canEdit}
                    onClick={() => {
                      setEditingExtra(extra);
                      setExtraOpen(true);
                    }}
                    className="text-label focus-visible:ring-lime min-h-11 rounded-sm px-2 focus-visible:ring-2 disabled:opacity-40"
                  >
                    {t("extraSchedule.edit")}
                  </button>
                  <button
                    type="button"
                    disabled={!canEdit}
                    onClick={() =>
                      update({
                        ...draft,
                        extras: draft.extras.filter((row) => row.id !== extra.id),
                      })
                    }
                    className="text-label text-fg-muted focus-visible:ring-lime flex min-h-11 items-center gap-2 rounded-sm px-2 focus-visible:ring-2 disabled:opacity-40"
                  >
                    <Trash2 className="size-4" aria-hidden />
                    {t("scheduleManual.remove")}
                  </button>
                </div>
              </div>
            ))}
            <button
              type="button"
              disabled={saving || access === "loading" || access === "error"}
              onClick={() => {
                if (access === "guest") onLogin();
                else {
                  setEditingExtra(null);
                  setExtraOpen(true);
                }
              }}
              className="text-label text-lime focus-visible:ring-lime flex min-h-11 items-center gap-2 rounded-sm font-semibold focus-visible:ring-2 disabled:opacity-40"
            >
              <Plus className="size-5" aria-hidden />
              {t("scheduleManual.add")}
            </button>
          </form>
          {saveError && (
            <p role="alert" className="text-label bg-surface mt-4 rounded-md p-4">
              {saveErrorText ?? t("scheduleManual.saveError")}
            </p>
          )}
        </div>
      </div>
      <ExtraScheduleSheet
        open={extraOpen}
        onOpenChange={setExtraOpen}
        initial={editingExtra}
        onSave={(extra) => {
          if (!canEdit) return;
          const next = {
            ...extra,
            id: editingExtra?.id ?? newExtraId(),
          };
          update({
            ...draft,
            extras: editingExtra
              ? draft.extras.map((row) => (row.id === editingExtra.id ? next : row))
              : [...draft.extras, next],
          });
        }}
      />
      {mode === "auto" && (
        <SchedulePaste
          key={pasteAccess}
          access={pasteAccess}
          live={liveExtraction}
          onLogin={onLogin}
          onRetry={onPasteRetry}
          onPreviewCheck={onPreviewCheck}
        />
      )}
      {mode === "manual" && (
        <BottomCTA
          primary={{
            label: saveError ? t("scheduleManual.retrySave") : t("scheduleManual.save"),
            onClick: access === "guest" ? onLogin : () => void save(),
            loading: saving,
            disabled: access !== "guest" && (!canEdit || !onSave),
          }}
          note={
            saveNote ??
            (access === "guest"
              ? t("scheduleManual.loginNote")
              : !onSave
                ? t("scheduleManual.pending")
                : t("scheduleManual.previewNote"))
          }
        />
      )}
    </>
  );
}
