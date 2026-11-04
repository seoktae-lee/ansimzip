import { useId, useRef, useState } from "react";
import { Dialog } from "radix-ui";
import { useTranslation } from "react-i18next";
import { ActionButton } from "@/components/app/ActionButton";
import { cn } from "@/lib/utils";
import {
  emptySchedule,
  validateSchedule,
  type ExtraSchedule,
  type ExtraScheduleKind,
} from "./manualModel";
const KINDS: ExtraScheduleKind[] = [
  "MOVE_IN",
  "MOVE_IN_REPORT",
  "FIXED_DATE",
  "INTERIM_PAYMENT",
  "CUSTOM",
];
const INPUT =
  "bg-surface-2 text-body focus-visible:ring-lime mt-2 min-h-14 w-full min-w-0 rounded-md px-3 focus-visible:ring-2";
export function ExtraScheduleSheet({
  open,
  onOpenChange,
  initial,
  onSave,
}: {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  initial: ExtraSchedule | null;
  onSave: (draft: ExtraSchedule) => void;
}) {
  const { t } = useTranslation();
  return (
    <Dialog.Root open={open} onOpenChange={onOpenChange}>
      <Dialog.Portal>
        <Dialog.Overlay className="bg-ink/70 fixed inset-0 z-40" />
        <Dialog.Content className="bg-surface fixed inset-x-0 bottom-0 z-50 mx-auto max-h-dvh max-w-[480px] overflow-y-auto rounded-t-xl px-6 pt-4 pb-[max(1.5rem,env(safe-area-inset-bottom))]">
          <Dialog.Title className="font-display text-title">
            {t(initial ? "extraSchedule.editTitle" : "extraSchedule.title")}
          </Dialog.Title>
          <Dialog.Description className="text-label text-fg-muted mt-3">
            {t("extraSchedule.intro")}
          </Dialog.Description>
          <ExtraFields initial={initial} onSave={onSave} onClose={() => onOpenChange(false)} />
        </Dialog.Content>
      </Dialog.Portal>
    </Dialog.Root>
  );
}
function ExtraFields({
  initial,
  onSave,
  onClose,
}: {
  initial: ExtraSchedule | null;
  onSave: (draft: ExtraSchedule) => void;
  onClose: () => void;
}) {
  const { t } = useTranslation();
  const id = useId();
  const [kind, setKind] = useState<ExtraScheduleKind>(initial?.kind ?? "CUSTOM");
  const [title, setTitle] = useState(initial?.title ?? "");
  const [date, setDate] = useState(initial?.date ?? "");
  const [time, setTime] = useState(initial?.time ?? "");
  const [invalid, setInvalid] = useState(false);
  const form = useRef<HTMLFormElement>(null);
  function save() {
    const next: ExtraSchedule = {
      id: initial?.id ?? "new",
      kind,
      title: kind === "CUSTOM" ? title.trim() : t(`extraSchedule.kinds.${kind}`),
      date,
      time,
    };
    const badNativeInput = [
      ...(form.current?.querySelectorAll<HTMLInputElement>("input") ?? []),
    ].some((field) => field.validity.badInput);
    if (
      badNativeInput ||
      Object.keys(validateSchedule({ ...emptySchedule(), extras: [next] })).length
    ) {
      setInvalid(true);
      return;
    }
    onSave(next);
    onClose();
  }
  return (
    <form
      ref={form}
      noValidate
      onSubmit={(event) => {
        event.preventDefault();
        save();
      }}
      className="mt-5 space-y-4"
    >
      <fieldset>
        <legend className="sr-only">{t("extraSchedule.intro")}</legend>
        <div className="flex flex-wrap gap-2">
          {KINDS.map((value) => (
            <button
              key={value}
              type="button"
              aria-pressed={kind === value}
              onClick={() => {
                setKind(value);
                setInvalid(false);
              }}
              className={cn(
                "text-label focus-visible:ring-lime min-h-11 rounded-full px-4 font-semibold focus-visible:ring-2",
                kind === value ? "bg-lime text-ink" : "bg-surface-2",
              )}
            >
              {t(`extraSchedule.kinds.${value}`)}
            </button>
          ))}
        </div>
      </fieldset>
      {kind === "CUSTOM" && (
        <label className="text-label block" htmlFor={`${id}-name`}>
          {t("extraSchedule.name")}
          <input
            id={`${id}-name`}
            value={title}
            onChange={(event) => {
              setTitle(event.target.value);
              setInvalid(false);
            }}
            className={INPUT}
          />
        </label>
      )}
      <label className="text-label block" htmlFor={`${id}-date`}>
        {t("extraSchedule.date")}
        <input
          id={`${id}-date`}
          type="date"
          value={date}
          onChange={(event) => {
            setDate(event.target.value);
            setInvalid(false);
          }}
          className={INPUT}
        />
      </label>
      <label className="text-label block" htmlFor={`${id}-time`}>
        {t("extraSchedule.time")}
        <input
          id={`${id}-time`}
          type="time"
          value={time}
          onChange={(event) => {
            setTime(event.target.value);
            setInvalid(false);
          }}
          className={INPUT}
        />
      </label>
      {invalid && (
        <p role="alert" className="text-label">
          {t("extraSchedule.invalid")}
        </p>
      )}
      <p className="text-caption text-fg-muted">{t("extraSchedule.note")}</p>
      <ActionButton type="submit">
        {t(initial ? "extraSchedule.update" : "extraSchedule.save")}
      </ActionButton>
      <ActionButton variant="secondary" size="sub" onClick={onClose}>
        {t("extraSchedule.close")}
      </ActionButton>
    </form>
  );
}
