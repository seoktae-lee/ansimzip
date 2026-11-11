import { useId, useState } from "react";
import { useTranslation } from "react-i18next";
import { useNavigate, useParams } from "react-router";
import { Placeholder } from "@/app/Placeholder";
import { BottomCTA } from "@/components/app/BottomCTA";
import { FieldError } from "@/components/app/FieldError";
import { LinkCard } from "@/components/app/LinkCard";
import { StepHeader } from "@/components/app/StepHeader";
import type { ExternalLinkKey } from "@/constants/externalLinks";
import { formatTimelineDate } from "@/features/timeline/model";
import { TaskDetailStep } from "@/features/tasks/TaskDetailStep";
import { cn } from "@/lib/utils";
import type { FieldErrorReason } from "@/types/api";
import {
  checkDoneDate,
  isAfterTaskCode,
  isRecheckCode,
  isReportCode,
  seoulToday,
  withYear,
  type LinkTaskCode,
} from "./afterModel";
import RegistryRecheckPage from "./RegistryRecheckPage";
import { useAfterTaskFinish } from "./useAfterTaskFinish";
import { useAfterTimeline } from "./useAfterTimeline";

const TIMELINE_PATH = "/timeline?phase=AFTER";

type Mode = "inApp" | "link" | "manual";
type Step = { key: string; mode: Mode; links?: ExternalLinkKey[]; date?: true };

/**
 * 할 일마다 단계만 다르다(시안 할 일 상세 틀: 쉬운 설명 한 줄 → 순서대로 할 일 → 다 했어요).
 * 문구는 i18n after.<code>.<step>Title / <step>Desc. 링크 주소는 constants/externalLinks.ts
 */
const STEPS: Record<LinkTaskCode, Step[]> = {
  MOVE_IN_REPORT: [
    { key: "pay", mode: "manual" },
    { key: "report", mode: "link", links: ["gov24"] },
    { key: "date", mode: "inApp", date: true },
  ],
  LEASE_REPORT: [
    { key: "target", mode: "inApp" },
    { key: "report", mode: "link", links: ["rtms"] },
    { key: "stamp", mode: "manual" },
  ],
  DEPOSIT_GUARANTEE: [
    { key: "condition", mode: "manual" },
    { key: "apply", mode: "link", links: ["khug"] },
  ],
  RESIDENCE_CHANGE_REPORT: [
    { key: "report", mode: "link", links: ["hikorea"] },
    { key: "date", mode: "inApp", date: true },
  ],
};

const MODE_LABEL: Record<Mode, "identity.inApp" | "identity.link" | "identity.manual"> = {
  inApp: "identity.inApp",
  link: "identity.link",
  manual: "identity.manual",
};

/** 계약 후 링크형 할 일 상세 (단계 · 상세 화면, 디자인시스템 5-1) */
export default function AfterTaskPage() {
  const { taskCode = "" } = useParams();
  if (!isAfterTaskCode(taskCode)) {
    // 아직 상세가 없는 할 일(계약 전 일부)은 지금처럼 준비 중 화면
    return <Placeholder name="할 일 상세" owner="석태(계약 중) · 동규(계약 전·후)" />;
  }
  // 잔금 전 · 전입 다음 날 등기부는 링크형이 아니라 등기부를 올리는 화면
  if (isRecheckCode(taskCode)) return <RegistryRecheckPage key={taskCode} taskCode={taskCode} />;
  return <Detail key={taskCode} taskCode={taskCode} />;
}

function Detail({ taskCode }: { taskCode: LinkTaskCode }) {
  const { t, i18n } = useTranslation();
  const navigate = useNavigate();
  const { query, timeline, guest } = useAfterTimeline();
  const row = timeline?.rows.find((r) => r.taskCode === taskCode);
  const today = query.data?.today ?? seoulToday();
  // 할 날(dueDate)이 아직 안 왔으면 아직 신고 전이라 오늘을 미리 채우지 않는다 (잔금 전에 신고한 것처럼 보이지 않게)
  const notYet = !!row?.dueDate && row.dueDate > today;
  const [draft, setDraft] = useState<string | null>(null);
  const doneDate = draft ?? (notYet ? "" : today);
  const [inputReason, setInputReason] = useState<FieldErrorReason>();
  const dateId = useId();
  const errorId = useId();

  const toTimeline = () => navigate(TIMELINE_PATH);
  const done = useAfterTaskFinish(taskCode, toTimeline);
  const reason = inputReason ?? done.dateReason;
  const asksDate = isReportCode(taskCode) && !guest;

  function submit() {
    if (asksDate) {
      const checked = checkDoneDate(doneDate, today);
      if (checked) {
        setInputReason(checked);
        return;
      }
      done.finish(doneDate || undefined);
      return;
    }
    done.finish();
  }

  return (
    <>
      <StepHeader
        position={
          row && timeline
            ? { phase: "AFTER", order: row.position, total: timeline.totalCount }
            : undefined
        }
        onBack={toTimeline}
      />
      <div className="flex flex-col gap-3 px-6 pb-6">
        <h1 className="font-display text-title text-fg whitespace-pre-line">
          {t(`after.${taskCode}.title`)}
        </h1>
        <p className="text-body text-fg-muted">{t(`after.${taskCode}.intro`)}</p>
        {row?.deadline && (
          <p className="text-label text-fg">
            {t("after.detail.deadline", {
              date: withYear(row.deadline, today, formatTimelineDate(row.deadline, i18n.language)),
            })}
          </p>
        )}

        {notYet && row?.dueDate && (
          <p role="note" className="bg-surface text-label text-fg rounded-md p-3">
            {t("after.detail.notYet", {
              date: withYear(row.dueDate, today, formatTimelineDate(row.dueDate, i18n.language)),
            })}
          </p>
        )}

        <ol className="mt-4 flex flex-col gap-6">
          {STEPS[taskCode].map((step, index) => (
            <TaskDetailStep
              key={step.key}
              number={index + 1}
              title={t(`after.${taskCode}.${step.key}Title` as "after.MOVE_IN_REPORT.payTitle")}
              mode={t(MODE_LABEL[step.mode])}
            >
              <p className="text-body text-fg-muted">
                {t(`after.${taskCode}.${step.key}Desc` as "after.MOVE_IN_REPORT.payDesc")}
              </p>
              {step.links && (
                <div className="mt-3 flex flex-col gap-2">
                  {step.links.map((key) => (
                    <LinkCard key={key} linkKey={key} />
                  ))}
                </div>
              )}
              {step.date &&
                (guest ? (
                  <p className="text-label text-fg-dim mt-2">{t("after.detail.dateGuest")}</p>
                ) : (
                  <div className="mt-3">
                    <label htmlFor={dateId} className="text-label text-fg-muted font-medium">
                      {t("after.detail.dateLabel")}
                    </label>
                    <input
                      id={dateId}
                      type="date"
                      value={doneDate}
                      max={today}
                      onChange={(event) => {
                        setDraft(event.target.value);
                        setInputReason(undefined);
                        done.clearDateReason();
                      }}
                      aria-invalid={reason ? true : undefined}
                      aria-describedby={reason ? errorId : undefined}
                      className={cn(
                        "bg-surface-2 text-fg mt-2 h-12 w-full rounded-md border px-4 text-base outline-none",
                        reason ? "border-fg" : "focus:border-lime border-transparent",
                      )}
                    />
                    <FieldError id={errorId} reason={reason} />
                    {!reason && (
                      <p className="text-caption text-fg-dim mt-1.5">
                        {t("after.detail.dateHint")}
                      </p>
                    )}
                    {reason === "OUT_OF_RANGE" && (
                      <p className="text-caption text-fg-dim mt-1">
                        {t("after.detail.dateFuture")}
                      </p>
                    )}
                  </div>
                ))}
            </TaskDetailStep>
          ))}
        </ol>

        {done.failed && (
          <p role="alert" className="text-label text-fg bg-surface mt-2 rounded-md p-3">
            {t("taskSave.failed")}
          </p>
        )}
      </div>

      <BottomCTA
        primary={{ label: t("after.detail.done"), onClick: submit, loading: done.saving }}
        note={t("after.detail.legal")}
      />
    </>
  );
}
