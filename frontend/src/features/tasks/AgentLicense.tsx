import type { ReactNode } from "react";
import { TaskCompletionNotice } from "./TaskCompletionNotice";
import { useState, type FormEvent } from "react";
import { useMutation } from "@tanstack/react-query";
import { ExternalLink } from "lucide-react";
import { useTranslation } from "react-i18next";
import { StepHeader } from "@/components/app/StepHeader";
import { BottomCTA } from "@/components/app/BottomCTA";
import { ActionButton } from "@/components/app/ActionButton";
import { FieldError } from "@/components/app/FieldError";
import { EXTERNAL_LINKS } from "@/constants/externalLinks";
import type { BusinessStatusRequest, BusinessStatusResponse, FieldErrorReason } from "@/types/api";
import { TaskDetailStep } from "./TaskDetailStep";
import { formatBusinessCheckedAt, normalizeBusinessNumber } from "./agentModel";

export type BusinessLookup = (body: BusinessStatusRequest) => Promise<BusinessStatusResponse>;
type Props = {
  saveFeedback?: ReactNode;
  saving?: boolean;
  lookup?: BusinessLookup;
  initialResult?: BusinessStatusResponse;
  initialNumber?: string;
  initialError?: boolean;
  onBack: () => void;
  onNext: () => void;
  onDone?: () => void;
  onSkip?: () => void;
};

export function AgentLicense({
  saveFeedback,
  saving = false,
  lookup,
  initialResult,
  initialNumber,
  initialError = false,
  onBack,
  onNext,
  onDone,
  onSkip,
}: Props) {
  const { t } = useTranslation();
  const [input, setInput] = useState(initialNumber ?? initialResult?.businessNumber ?? "");
  const [fieldError, setFieldError] = useState<FieldErrorReason>();
  const [seed, setSeed] = useState({ result: initialResult ?? null, error: initialError });
  const mutation = useMutation({
    mutationFn: async (body: BusinessStatusRequest) => {
      if (!lookup) throw new Error("Business lookup is unavailable");
      const response = await lookup(body);
      if (response.businessNumber !== body.businessNumber)
        throw new Error("Unexpected business number");
      return response;
    },
  });
  const number = normalizeBusinessNumber(input);
  const response = mutation.data ?? (mutation.isIdle ? seed.result : null);
  const result = response?.businessNumber === number ? response : null;
  const failed = mutation.isError || (mutation.isIdle && seed.error);
  const needsNext = failed || (result !== null && result.status !== "ACTIVE");

  function submit(event: FormEvent) {
    event.preventDefault();
    if (mutation.isPending || !lookup) return;
    if (!number) {
      setFieldError(input.trim() ? "INVALID_FORMAT" : "REQUIRED");
      return;
    }
    setFieldError(undefined);
    setSeed({ result: null, error: false });
    mutation.mutate({ businessNumber: number });
  }

  return (
    <>
      <StepHeader position={{ phase: "DURING", order: 3, total: 5 }} onBack={onBack} />
      <div className="px-6 pt-4 pb-8">
        <h1 className="font-display text-title">{t("agent.title")}</h1>
        <p className="text-body text-fg-muted mt-4">{t("agent.intro")}</p>
        {saveFeedback ?? (!onDone && <TaskCompletionNotice />)}
        <ol className="mt-6 space-y-6">
          <TaskDetailStep number={1} title={t("agent.businessTitle")} mode={t("identity.inApp")}>
            <form onSubmit={submit} noValidate aria-busy={mutation.isPending}>
              <label htmlFor="agent-business-number" className="text-label text-fg-muted block">
                {t("agent.businessLabel")}
              </label>
              <div className="mt-2 flex items-start gap-2">
                <input
                  id="agent-business-number"
                  type="text"
                  inputMode="numeric"
                  value={input}
                  onChange={(event) => {
                    setInput(event.target.value);
                    setFieldError(undefined);
                    setSeed({ result: null, error: false });
                    mutation.reset();
                  }}
                  disabled={mutation.isPending}
                  maxLength={20}
                  autoComplete="off"
                  placeholder={t("agent.numberPlaceholder")}
                  aria-invalid={Boolean(fieldError)}
                  aria-describedby="agent-number-help agent-number-error"
                  className="bg-surface-2 text-body focus-visible:ring-lime min-h-14 min-w-0 flex-1 rounded-md px-3 py-2 focus-visible:ring-2 disabled:opacity-40"
                />
                <ActionButton
                  type="submit"
                  loading={mutation.isPending}
                  disabled={!lookup}
                  className="w-auto shrink-0 px-4"
                >
                  {mutation.isPending
                    ? t("agent.lookingUp")
                    : failed
                      ? t("agent.retry")
                      : t("agent.lookup")}
                </ActionButton>
              </div>
              <p id="agent-number-help" className="text-caption text-fg-muted mt-2">
                {t("agent.numberHelp")}
              </p>
              <FieldError id="agent-number-error" reason={fieldError} />
            </form>
            <div className="mt-3" aria-live="polite">
              {mutation.isPending && (
                <p role="status" className="text-label text-fg-muted">
                  {t("agent.loading")}
                </p>
              )}
              {result && <BusinessResult data={result} />}
              {failed && (
                <div className="bg-surface rounded-lg p-4" role="alert">
                  <h3 className="text-heading font-bold">{t("agent.errorTitle")}</h3>
                  <p className="text-body text-fg-muted mt-2">{t("agent.errorDesc")}</p>
                </div>
              )}
              {(!lookup || failed) && (
                <a
                  href={EXTERNAL_LINKS.hometax}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="text-label focus-visible:ring-lime mt-2 inline-flex min-h-11 items-center gap-2 rounded-sm underline underline-offset-4 focus-visible:ring-2"
                >
                  {t("agent.openHometax")}
                  <ExternalLink className="size-4" aria-label={t("link.open")} />
                </a>
              )}
              {!lookup && (
                <p className="text-caption text-fg-muted mt-1">{t("agent.directLookup")}</p>
              )}
            </div>
          </TaskDetailStep>
          <TaskDetailStep number={2} title={t("agent.registeredTitle")} mode={t("identity.link")}>
            <p className="text-body text-fg-muted">{t("agent.registeredDesc")}</p>
            <a
              href={EXTERNAL_LINKS.vworld}
              target="_blank"
              rel="noopener noreferrer"
              className="bg-surface-2 text-label focus-visible:ring-lime mt-3 flex min-h-12 items-center justify-between gap-2 rounded-md p-3 font-semibold focus-visible:ring-2"
            >
              {t("agent.openVworld")}
              <ExternalLink className="size-4 shrink-0" aria-label={t("link.open")} />
            </a>
            <p className="text-caption text-fg-muted mt-2">{t("agent.vworldMenu")}</p>
          </TaskDetailStep>
          <TaskDetailStep number={3} title={t("agent.personTitle")} mode={t("identity.manual")}>
            <p className="text-body text-fg-muted">{t("agent.personDesc")}</p>
          </TaskDetailStep>
          <TaskDetailStep number={4} title={t("agent.documentTitle")} mode={t("identity.manual")}>
            <p className="text-body text-fg-muted">{t("agent.documentDesc")}</p>
          </TaskDetailStep>
        </ol>
      </div>
      <BottomCTA
        primary={{
          loading: saving,
          label: saving
            ? t("taskSave.saving")
            : needsNext
              ? t("taskDetail.nextLedger")
              : t("taskStatus.DONE"),
          onClick: needsNext ? onNext : onDone,
          disabled: mutation.isPending || (!needsNext && (result?.status !== "ACTIVE" || !onDone)),
        }}
        secondary={
          onSkip
            ? { label: t("taskStatus.SKIPPED"), onClick: onSkip, disabled: mutation.isPending }
            : !needsNext
              ? { label: t("taskDetail.nextLedger"), onClick: onNext, disabled: mutation.isPending }
              : undefined
        }
        note={t("agent.note")}
      />
    </>
  );
}

function BusinessResult({ data }: { data: BusinessStatusResponse }) {
  const { t, i18n } = useTranslation();
  const needsCheck = data.status === "CLOSED" || data.status === "SUSPENDED";
  return (
    <div
      className={
        needsCheck
          ? "bg-amber-tint border-amber rounded-lg border p-4"
          : "bg-surface rounded-lg p-4"
      }
    >
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h3 className="text-heading font-bold">{t(`agent.status.${data.status}`)}</h3>
        {needsCheck && (
          <span className="text-caption text-amber font-semibold">
            {t("checkResult.NEEDS_CHECK")}
          </span>
        )}
        {data.status === "ACTIVE" && (
          <span className="text-caption text-fg-muted">{t("agent.activeNote")}</span>
        )}
      </div>
      <p className="text-caption text-fg-muted mt-2">
        {t("agent.source", { time: formatBusinessCheckedAt(data.checkedAt, i18n.language) })}
      </p>
      {data.status === "CLOSED" && data.closedDate && (
        <p className="text-caption text-fg-muted mt-1">
          {t("agent.closedDate", { date: data.closedDate })}
        </p>
      )}
      {data.status !== "ACTIVE" && (
        <p className="text-body mt-3">{t(`agent.guidance.${data.status}`)}</p>
      )}
    </div>
  );
}
