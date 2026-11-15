import type { ReactNode } from "react";
import { TaskCompletionNotice } from "./TaskCompletionNotice";
import { useRef, useState } from "react";
import { useTranslation } from "react-i18next";
import { Copy } from "lucide-react";
import { StepHeader } from "@/components/app/StepHeader";
import { BottomCTA } from "@/components/app/BottomCTA";
import { TaskDetailStep } from "./TaskDetailStep";
import { cn } from "@/lib/utils";
import type { ClauseCheckStatus, StandardClause } from "@/types/api";
import { ClauseAiCheck } from "./ClauseAiCheck";
import { applyCandidate, confirmClause } from "./clauseAiModel";
import {
  clauseProgress,
  missingClauseRequest,
  usableClauseCatalog,
  type ClauseSelections,
} from "./clauseModel";

type Props = {
  saveFeedback?: ReactNode;
  saving?: boolean;
  clauses: StandardClause[];
  state?: "ready" | "loading" | "error";
  initialSelections?: ClauseSelections;
  onBack: () => void;
  onRetry: () => void;
  onDone?: () => void;
  onSkip?: () => void;
};
export function StandardClauseCheck({
  saveFeedback,
  saving = false,
  clauses,
  state = "ready",
  initialSelections = {},
  onBack,
  onRetry,
  onDone,
  onSkip,
}: Props) {
  const { t } = useTranslation();
  const [selections, setSelections] = useState(initialSelections);
  // AI 후보로 채운 항목은 사용자가 그 항목의 선택을 직접 누르기 전까지 확인되지 않은 것이다.
  const [unconfirmed, setUnconfirmed] = useState<ReadonlySet<string>>(new Set());
  const [copyState, setCopyState] = useState<"idle" | "copied" | "manual">("idle");
  const requestInput = useRef<HTMLTextAreaElement>(null);
  const usable = state === "ready" && usableClauseCatalog(clauses);
  const progress = clauseProgress(clauses, selections);
  const message = usable ? missingClauseRequest(clauses, selections) : null;
  async function copyMessage() {
    if (!message) return;
    try {
      await navigator.clipboard.writeText(message);
      setCopyState("copied");
    } catch {
      setCopyState("manual");
      requestInput.current?.focus();
      requestInput.current?.select();
    }
  }
  return (
    <>
      <StepHeader position={{ phase: "DURING", order: 5, total: 5 }} onBack={onBack} />
      <div className="px-6 pt-4 pb-8">
        <h1 className="font-display text-title">{t("clauses.title")}</h1>
        <p className="text-body text-fg-muted mt-4">{t("clauses.intro")}</p>
        <p className="text-label text-fg-muted mt-3">{t("clauses.catalogScope")}</p>
        <p className="text-caption text-fg-muted mt-2">{t("clauses.reviewNote")}</p>
        {saveFeedback ?? (!onDone && <TaskCompletionNotice />)}
        <ol className="mt-6 space-y-6">
          {usable && (
            <TaskDetailStep number={1} title={t("clauses.ai.title")} mode={t("identity.inApp")}>
              <ClauseAiCheck
                clauses={clauses}
                selections={selections}
                onApply={(candidate) => {
                  const next = applyCandidate(selections, unconfirmed, candidate);
                  setSelections(next.selections);
                  setUnconfirmed(next.unconfirmed);
                  setCopyState("idle");
                }}
              />
            </TaskDetailStep>
          )}
          <TaskDetailStep number={2} title={t("clauses.checkTitle")} mode={t("identity.manual")}>
            {state === "loading" && (
              <p className="text-label text-fg-muted" role="status">
                {t("clauses.loading")}
              </p>
            )}
            {state !== "loading" && !usable && (
              <div className="bg-surface rounded-lg p-4" role="status">
                <h3 className="text-heading font-bold">
                  {state === "error" ? t("clauses.error") : t("clauses.empty")}
                </h3>
                <p className="text-body text-fg-muted mt-2">{t("clauses.unavailable")}</p>
                <button
                  type="button"
                  onClick={onRetry}
                  className="text-label focus-visible:ring-lime mt-3 min-h-11 rounded-sm underline focus-visible:ring-2"
                >
                  {t("clauses.retry")}
                </button>
              </div>
            )}
            {usable && (
              <div className="space-y-3">
                {clauses
                  .toSorted((a, b) => a.order - b.order)
                  .map((clause) => {
                    const selected = selections[clause.clauseCode];
                    const needsCheck = selected === "MISSING" || selected === "UNCLEAR";
                    return (
                      <fieldset
                        key={clause.clauseCode}
                        className={cn(
                          "rounded-lg p-4",
                          needsCheck ? "bg-amber-tint border-amber border" : "bg-surface",
                        )}
                      >
                        <legend className="sr-only">
                          {t("clauses.clauseNumber", { number: String(clause.order) })}
                        </legend>
                        <div className="flex flex-wrap items-center justify-between gap-2">
                          <h3 className="text-heading font-bold">
                            {t("clauses.clauseNumber", { number: String(clause.order) })}
                          </h3>
                          {selected && (
                            <span
                              className={cn(
                                "text-caption font-semibold",
                                needsCheck || unconfirmed.has(clause.clauseCode)
                                  ? "text-amber"
                                  : "text-fg-muted",
                              )}
                            >
                              {t(`clauses.status.${selected}`)}
                              {unconfirmed.has(clause.clauseCode) &&
                                ` · ${t("clauses.aiCandidateMark")}`}
                            </span>
                          )}
                        </div>
                        <p className="text-body mt-3 break-words whitespace-pre-wrap">
                          {clause.originalText}
                        </p>
                        <p className="text-caption text-fg-muted mt-2 break-words">
                          {clause.source}
                        </p>
                        {clause.sourceUrl ===
                          "https://www.moj.go.kr/bbs/moj/118/575868/artclView.do" && (
                          <a
                            href={clause.sourceUrl}
                            target="_blank"
                            rel="noopener noreferrer"
                            className="text-label focus-visible:ring-lime mt-2 inline-flex min-h-11 items-center rounded-sm underline focus-visible:ring-2"
                          >
                            {t("clauses.sourceLink")}
                          </a>
                        )}
                        <div className="mt-3 grid grid-cols-3 gap-2">
                          {(["INCLUDED", "MISSING", "UNCLEAR"] as ClauseCheckStatus[]).map(
                            (value) => (
                              <button
                                key={value}
                                type="button"
                                aria-pressed={selected === value}
                                onClick={() => {
                                  setSelections((previous) => ({
                                    ...previous,
                                    [clause.clauseCode]: value,
                                  }));
                                  setUnconfirmed((previous) =>
                                    confirmClause(previous, clause.clauseCode),
                                  );
                                  setCopyState("idle");
                                }}
                                className={cn(
                                  "text-label focus-visible:ring-lime min-h-11 rounded-md border px-2 py-2 font-semibold focus-visible:ring-2",
                                  selected === value ? "border-lime" : "border-line",
                                )}
                              >
                                {t(`clauses.choice.${value}`)}
                              </button>
                            ),
                          )}
                        </div>
                      </fieldset>
                    );
                  })}
              </div>
            )}
            {usable && unconfirmed.size > 0 && (
              <p className="text-label text-amber mt-3" role="status">
                {t("clauses.aiConfirmNote")}
              </p>
            )}
            {usable && progress.hasUnclear && (
              <p className="text-label text-amber mt-3" role="status">
                {t("clauses.unclearNote")}
              </p>
            )}
          </TaskDetailStep>
          {usable && progress.missing.length > 0 && (
            <TaskDetailStep number={3} title={t("clauses.requestTitle")} mode={t("identity.inApp")}>
              <label htmlFor="clause-request" className="text-caption text-fg-muted">
                {t("clauses.requestLabel")}
              </label>
              <textarea
                id="clause-request"
                ref={requestInput}
                readOnly
                value={message ?? ""}
                placeholder={t("clauses.finishChoices")}
                rows={7}
                className="bg-surface text-label focus-visible:ring-lime mt-2 w-full resize-y rounded-lg p-4 focus-visible:ring-2"
              />
              <button
                type="button"
                disabled={!message}
                onClick={copyMessage}
                className="border-lime text-label focus-visible:ring-lime mt-3 flex min-h-12 w-full items-center justify-center gap-2 rounded-full border px-3 font-semibold focus-visible:ring-2 disabled:opacity-40"
              >
                <Copy className="size-4 shrink-0" aria-hidden />
                {t("clauses.copy")}
              </button>
              <p className="text-caption text-fg-muted mt-2">{t("clauses.originalNote")}</p>
              <p className="text-label text-fg-muted mt-2">{t("clauses.blankNote")}</p>
              <p className="text-caption text-fg-muted mt-2">{t("clauses.reviewNote")}</p>
              <p className="text-caption mt-2" aria-live="polite">
                {copyState === "copied"
                  ? t("clauses.copied")
                  : copyState === "manual"
                    ? t("identity.copyManual")
                    : null}
              </p>
            </TaskDetailStep>
          )}
          {usable && (
            <TaskDetailStep number={4} title={t("clauses.finalTitle")} mode={t("identity.manual")}>
              <p className="text-body text-fg-muted">{t("clauses.finalDesc")}</p>
            </TaskDetailStep>
          )}
        </ol>
      </div>
      <BottomCTA
        primary={{
          loading: saving,
          label: saving ? t("taskSave.saving") : t("taskStatus.DONE"),
          onClick: onDone,
          disabled: !usable || !progress.allIncluded || unconfirmed.size > 0 || !onDone,
        }}
        secondary={
          onSkip
            ? { label: t("taskStatus.SKIPPED"), onClick: onSkip }
            : !onDone
              ? { label: t("taskDetail.timeline"), onClick: onBack }
              : undefined
        }
        note={t("registryNotice.notLegalAdvice")}
      />
    </>
  );
}
