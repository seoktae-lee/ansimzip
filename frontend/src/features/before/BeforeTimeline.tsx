import { CalendarDays, Check } from "lucide-react";
import { useTranslation } from "react-i18next";
import { Link, useNavigate } from "react-router";
import { BottomCTA } from "@/components/app/BottomCTA";
import { readStorage } from "@/lib/storage";
import { cn } from "@/lib/utils";
import { getBeforeTimeline, type BeforeRow } from "./beforeTimelineModel";

/** 계약 전 타임라인 고정 템플릿. 계약 날짜 전이라 D-Day 를 보여주지 않는다 */
export function BeforeTimeline() {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const { rows, doneCount, totalCount } = getBeforeTimeline(readStorage("tasks"));
  const next = rows.find((row) => row.isCurrent && row.isReady) ?? rows.find(canContinue);

  return (
    <>
      <div className="px-6 pb-6">
        <h1 className="font-display text-title text-fg">
          {t("before.timeline.title", { total: String(totalCount) })}
        </h1>
        <p className="text-label text-fg-muted mt-1">
          {t("before.timeline.progress", { done: String(doneCount), total: String(totalCount) })}
        </p>

        <ol className="mt-6">
          {rows.map((row, index) => (
            <li key={row.taskCode} className="relative flex items-center gap-3 pb-3 last:pb-0">
              {index < rows.length - 1 && (
                <span
                  className="bg-line absolute top-1/2 -bottom-1/2 left-2.75 w-0.5"
                  aria-hidden
                />
              )}
              <TaskDot row={row} />
              <TaskCard row={row} />
            </li>
          ))}
        </ol>

        <div className="border-line mt-5 rounded-lg border border-dashed p-4">
          <p className="text-label text-fg flex items-center gap-2 font-semibold">
            <CalendarDays className="text-fg-muted size-4" aria-hidden />
            {t("before.timeline.laterTitle")}
          </p>
          <p className="text-caption text-fg-muted mt-1.5">{t("before.timeline.laterDesc")}</p>
        </div>
      </div>

      {next && (
        <BottomCTA
          primary={{
            label: t("before.timeline.start", { title: t(`task.${next.taskCode}.title`) }),
            onClick: () => navigate(`/tasks/${next.taskCode}`),
          }}
        />
      )}
    </>
  );
}

function canContinue(row: BeforeRow) {
  return row.isReady && row.status === "TODO";
}

function TaskDot({ row }: { row: BeforeRow }) {
  return (
    <span
      className={cn(
        "relative z-10 flex size-6 shrink-0 items-center justify-center rounded-full",
        row.status === "DONE" && "bg-lime text-ink",
        row.status === "SKIPPED" && "border-fg-dim bg-ink border-2 border-dashed",
        row.status === "TODO" && (row.isCurrent ? "bg-ink ring-lime ring-2" : "bg-surface-2"),
      )}
      aria-hidden
    >
      {row.status === "DONE" && <Check className="size-4" strokeWidth={3} />}
    </span>
  );
}

function TaskCard({ row }: { row: BeforeRow }) {
  const { t } = useTranslation();
  const className = cn(
    "flex min-h-14 min-w-0 flex-1 items-center justify-between gap-2 rounded-md p-4",
    row.isCurrent ? "border-lime bg-surface border" : "bg-surface",
  );
  const content = (
    <>
      <span className="flex min-w-0 flex-col gap-1">
        {row.isCurrent && (
          <span className="text-caption text-lime font-semibold">{t("before.timeline.first")}</span>
        )}
        <span
          className={cn(
            "text-label font-semibold",
            row.status === "TODO" && row.isReady ? "text-fg" : "text-fg-muted",
          )}
        >
          {t(`task.${row.taskCode}.title`)}
        </span>
      </span>
      {!row.isReady && (
        <span className="bg-surface-2 text-caption text-fg-muted shrink-0 rounded-sm px-2 py-1">
          {t("before.timeline.preparing")}
        </span>
      )}
    </>
  );
  return row.isReady ? (
    <Link
      to={`/tasks/${row.taskCode}`}
      aria-label={`${t(`task.${row.taskCode}.title`)} · ${t(`taskStatus.${row.status}`)}`}
      aria-current={row.isCurrent ? "step" : undefined}
      className={cn(className, "focus-visible:ring-lime focus-visible:ring-2")}
    >
      {content}
    </Link>
  ) : (
    <div className={className}>{content}</div>
  );
}
