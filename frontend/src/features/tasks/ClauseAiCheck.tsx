import { useEffect, useId, useRef, useState } from "react";
import { useTranslation } from "react-i18next";
import { Lock } from "lucide-react";
import { ActionButton } from "@/components/app/ActionButton";
import { checkClauses, ClauseCheckError, type ClauseCheckFailure } from "@/lib/api/clauseChecks";
import { cn } from "@/lib/utils";
import type { ClauseCheckStatus, StandardClause } from "@/types/api";
import {
  candidateChanges,
  clauseTextIssue,
  maskClauseText,
  MAX_CLAUSE_TEXT,
  type ClauseCandidate,
} from "./clauseAiModel";

type Props = {
  clauses: StandardClause[];
  selections: Partial<Record<string, ClauseCheckStatus>>;
  onApply: (candidate: ClauseCandidate) => void;
};
type Run =
  | { state: "idle" }
  | { state: "pending" }
  | { state: "error"; failure: ClauseCheckFailure }
  | { state: "done"; candidate: ClauseCandidate };

/**
 * 붙여넣은 특약란을 AI 가 공식 원문과 대조한다. 입력은 이 컴포넌트 메모리에만 두고(storage·URL 금지)
 * 화면을 떠나거나 계정이 바뀌면(부모가 key 로 다시 만든다) 지운다. AI 결과는 후보일 뿐 선택에 자동 반영하지 않는다.
 */
export function ClauseAiCheck({ clauses, selections, onApply }: Props) {
  const { t } = useTranslation();
  const id = useId();
  const [raw, setRaw] = useState("");
  const [review, setReview] = useState<{ text: string; count: number } | null>(null);
  const [approved, setApproved] = useState(false);
  const [run, setRun] = useState<Run>({ state: "idle" });
  const [discarded, setDiscarded] = useState(false);
  const [applied, setApplied] = useState(false);
  const busy = useRef(false);
  const active = useRef(false);
  const controller = useRef<AbortController | null>(null);

  useEffect(() => {
    active.current = true;
    const clear = () => {
      controller.current?.abort();
      setRaw("");
      setReview(null);
      setApproved(false);
      setRun({ state: "idle" });
    };
    window.addEventListener("pagehide", clear);
    return () => {
      active.current = false;
      controller.current?.abort();
      window.removeEventListener("pagehide", clear);
    };
  }, []);

  const ordered = clauses.toSorted((a, b) => a.order - b.order);
  const pending = run.state === "pending";
  const rawIssue = clauseTextIssue(raw);
  const issue = review ? clauseTextIssue(review.text) : null;

  function mask() {
    if (rawIssue) return;
    setReview(maskClauseText(raw));
    setRaw("");
    setApproved(false);
    setRun({ state: "idle" });
    setDiscarded(false);
    setApplied(false);
  }

  function restart() {
    if (pending) return;
    setReview(null);
    setApproved(false);
    setRun({ state: "idle" });
    setDiscarded(false);
    setApplied(false);
  }

  async function find() {
    if (!review || !approved || issue || busy.current) return;
    busy.current = true;
    const mine = new AbortController();
    controller.current = mine;
    setRun({ state: "pending" });
    setDiscarded(false);
    setApplied(false);
    try {
      const candidate = await checkClauses(review.text, clauses, mine.signal);
      if (!active.current || mine.signal.aborted) return;
      setRun({ state: "done", candidate });
    } catch (cause) {
      if (!active.current || mine.signal.aborted) return;
      setRun({
        state: "error",
        failure: cause instanceof ClauseCheckError ? cause.kind : "failed",
      });
    } finally {
      busy.current = false;
    }
  }

  const candidate = run.state === "done" ? run.candidate : null;
  const changes = candidate ? candidateChanges(selections, candidate) : [];

  return (
    <div className="space-y-3">
      <p className="text-body text-fg-muted">{t("clauses.ai.intro")}</p>
      {!review && (
        <>
          <label htmlFor={`${id}-raw`} className="text-label block font-semibold">
            {t("clauses.ai.rawField")}
          </label>
          <textarea
            id={`${id}-raw`}
            value={raw}
            rows={7}
            autoComplete="off"
            spellCheck={false}
            onChange={(event) => setRaw(event.target.value)}
            aria-invalid={rawIssue === "tooLong"}
            aria-describedby={`${id}-raw-count`}
            className="bg-surface-2 text-body focus-visible:ring-lime min-h-40 w-full resize-y rounded-lg p-4 focus-visible:ring-2"
          />
          <p id={`${id}-raw-count`} className="text-caption text-fg-muted" aria-live="polite">
            {raw.length} / {MAX_CLAUSE_TEXT}
            {t("clauses.ai.characters")}
          </p>
          {rawIssue === "tooLong" && (
            <p role="alert" className="text-label">
              {t("clauses.ai.tooLong")}
            </p>
          )}
          <ActionButton variant="secondary" size="sub" disabled={Boolean(rawIssue)} onClick={mask}>
            {t("clauses.ai.mask")}
          </ActionButton>
        </>
      )}
      {review && (
        <>
          <p className="text-label">
            {t("clauses.ai.maskedCount", { total: String(review.count) })}
          </p>
          <label htmlFor={`${id}-text`} className="text-label block font-semibold">
            {t("clauses.ai.maskedField")}
          </label>
          <textarea
            id={`${id}-text`}
            value={review.text}
            rows={8}
            disabled={pending}
            autoComplete="off"
            spellCheck={false}
            onChange={(event) => {
              setReview({ ...review, text: event.target.value });
              setApproved(false);
              // 내용이 바뀌면 이전 AI 후보는 더 이상 이 글의 결과가 아니다.
              if (run.state !== "idle") setDiscarded(run.state === "done" || discarded);
              setRun({ state: "idle" });
              setApplied(false);
            }}
            aria-invalid={Boolean(issue)}
            aria-describedby={`${id}-count ${id}-help`}
            className="bg-surface-2 text-body focus-visible:ring-lime min-h-48 w-full resize-y rounded-lg p-4 focus-visible:ring-2"
          />
          <p id={`${id}-count`} className="text-caption text-fg-muted" aria-live="polite">
            {review.text.length} / {MAX_CLAUSE_TEXT}
            {t("clauses.ai.characters")}
          </p>
          {issue && (
            <p role="alert" className="text-label">
              {t(issue === "tooLong" ? "clauses.ai.tooLong" : "clauses.ai.required")}
            </p>
          )}
          <aside id={`${id}-help`} className="bg-surface-2 space-y-2 rounded-lg p-4">
            <p className="text-label flex items-start gap-2 font-semibold">
              <Lock className="size-5 shrink-0" aria-hidden />
              {t("clauses.ai.notice")}
            </p>
            <p className="text-caption text-fg-muted">{t("clauses.ai.privacy")}</p>
          </aside>
          <label className="text-label focus-within:ring-lime flex min-h-11 items-start gap-3 rounded-md py-3 focus-within:ring-2">
            <input
              type="checkbox"
              checked={approved}
              disabled={pending || Boolean(issue)}
              onChange={(event) => setApproved(event.target.checked)}
              className="accent-lime mt-0.5 size-5 shrink-0"
            />
            {t("clauses.ai.approve")}
          </label>
          {discarded && run.state === "idle" && (
            <p role="status" className="text-label text-amber">
              {t("clauses.ai.discarded")}
            </p>
          )}
          <ActionButton
            variant="primary"
            size="sub"
            loading={pending}
            disabled={!approved || Boolean(issue)}
            onClick={() => void find()}
          >
            {t(run.state === "error" ? "clauses.ai.retry" : "clauses.ai.run")}
          </ActionButton>
          <button
            type="button"
            disabled={pending}
            onClick={restart}
            className="text-label focus-visible:ring-lime min-h-11 rounded-sm underline focus-visible:ring-2 disabled:opacity-40"
          >
            {t("clauses.ai.restart")}
          </button>
          {pending && (
            <p role="status" className="text-label">
              {t("clauses.ai.pending")}
            </p>
          )}
          {run.state === "error" && (
            <p role="alert" className="text-label">
              {t(`clauses.ai.failure.${run.failure}`)}
            </p>
          )}
        </>
      )}
      {candidate && (
        <section aria-label={t("clauses.ai.resultTitle")} className="space-y-3">
          <h3 className="text-heading font-bold">{t("clauses.ai.resultTitle")}</h3>
          <p className="text-caption text-fg-muted">{t("clauses.ai.resultNote")}</p>
          <ul className="space-y-2">
            {ordered.map((clause) => {
              const status = candidate[clause.clauseCode]!;
              const current = selections[clause.clauseCode];
              const needsCheck = status !== "INCLUDED";
              return (
                <li
                  key={clause.clauseCode}
                  className={cn(
                    "rounded-lg p-3",
                    needsCheck ? "bg-amber-tint border-amber border" : "bg-surface-2",
                  )}
                >
                  <p className="text-label font-semibold">
                    {t("clauses.clauseNumber", { number: String(clause.order) })}
                  </p>
                  <p className={cn("text-body", needsCheck && "text-amber")}>
                    {t(`clauses.ai.candidate.${status}`)}
                  </p>
                  {current && current !== status && (
                    <p className="text-caption text-fg-muted mt-1">
                      {t("clauses.ai.currentChoice", { choice: t(`clauses.status.${current}`) })}
                    </p>
                  )}
                </li>
              );
            })}
          </ul>
          {changes.length > 0 && (
            <p role="status" className="text-label text-amber">
              {t("clauses.ai.overwrite", { total: String(changes.length) })}
            </p>
          )}
          <ActionButton
            variant="secondary"
            size="sub"
            disabled={applied}
            onClick={() => {
              onApply(candidate);
              setApplied(true);
            }}
          >
            {t(applied ? "clauses.ai.applied" : "clauses.ai.apply")}
          </ActionButton>
          {applied && (
            <p role="status" className="text-caption text-fg-muted">
              {t("clauses.ai.appliedNote")}
            </p>
          )}
        </section>
      )}
    </div>
  );
}
