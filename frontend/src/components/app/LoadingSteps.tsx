import { Check, LoaderCircle, X } from "lucide-react";
import type { ReactNode } from "react";
import { useTranslation } from "react-i18next";
import { cn } from "@/lib/utils";
import type { JobStep } from "@/types/api";

type Props = {
  /** "등기부를 읽고 있어요" 처럼 "~하고 있어요" */
  title: ReactNode;
  /** job 응답의 steps 그대로. 이름은 i18n jobStep.<code> 또는 labels 로 */
  steps: JobStep[];
  labels?: Record<string, ReactNode>;
  isTimedOut?: boolean;
};

/** 기다리는 중 화면: 제목 + 진행 막대(lime) + 단계 체크 목록 (디자인시스템 5-3) */
export function LoadingSteps({ title, steps, labels, isTimedOut }: Props) {
  const { t } = useTranslation();
  const done = steps.filter((s) => s.status === "DONE").length;
  const percent = steps.length === 0 ? 0 : Math.round((done / steps.length) * 100);
  return (
    <section className="flex flex-col gap-6" aria-live="polite">
      <h2 className="font-display text-title text-fg">{title}</h2>
      <div className="bg-surface-2 h-1.5 overflow-hidden rounded-full">
        {steps.length === 0 ? (
          <div className="bg-lime h-full w-1/3 animate-pulse rounded-full" />
        ) : (
          <div
            className="bg-lime h-full rounded-full transition-all"
            style={{ width: `${percent}%` }}
          />
        )}
      </div>
      {steps.length > 0 && (
        <ul className="flex flex-col gap-3">
          {steps.map((step) => (
            <li key={step.code} className="flex items-center gap-3">
              <StepIcon status={step.status} />
              <span
                className={cn(
                  "text-body",
                  step.status === "RUNNING" ? "text-fg font-semibold" : "text-fg-muted",
                )}
              >
                {labels?.[step.code] ?? t(`jobStep.${step.code}`, { defaultValue: step.code })}
              </span>
            </li>
          ))}
        </ul>
      )}
      <p className="text-caption text-fg-dim">
        {isTimedOut ? t("loading.timedOut") : t("loading.keepOpen")}
      </p>
    </section>
  );
}

function StepIcon({ status }: { status: JobStep["status"] }) {
  const base = "flex size-6 shrink-0 items-center justify-center rounded-full";
  switch (status) {
    case "DONE":
      return (
        <span className={cn(base, "bg-lime text-ink")} aria-hidden>
          <Check className="size-4" strokeWidth={3} />
        </span>
      );
    case "RUNNING":
      return (
        <span className={base} aria-hidden>
          <LoaderCircle className="text-lime size-5 animate-spin" />
        </span>
      );
    case "FAILED":
      return (
        <span className={cn(base, "bg-surface-2 text-fg-muted")} aria-hidden>
          <X className="size-4" />
        </span>
      );
    default:
      return <span className={cn(base, "bg-surface-2")} aria-hidden />;
  }
}
