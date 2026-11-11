import { ArrowRight, Check, CircleAlert, Clock } from "lucide-react";
import { useTranslation } from "react-i18next";
import { Link } from "react-router";
import { ActionButton } from "@/components/app/ActionButton";
import { formatDDay } from "@/lib/dday";
import { cn } from "@/lib/utils";
import { formatTimelineDate, groupTimelineEvents } from "@/features/timeline/model";
import type { TimelineEvent, TimelineResponse } from "@/types/api";
import { effectiveDate, withYear, type AfterRow } from "./afterModel";
import { useAfterTimeline } from "./useAfterTimeline";

/**
 * 계약 후 타임라인 (API.md 4장 AFTER 5개 · 8-4). 계약 중 화면과 같은 틀: 왼쪽 내 일정, 가운데 선, 오른쪽 할 일.
 * 맨 위에 "전입신고 효력은 다음 날 0시" 안내를 늘 둔다 — 이 서비스의 핵심 (API.md 5-1).
 */
export function AfterTimeline() {
  const { t } = useTranslation();
  const { query, timeline, isLoading, loadFailed, retry } = useAfterTimeline();

  return (
    <section aria-label={t("after.timeline.title")} className="flex flex-col gap-4 px-6 pb-8">
      <div className="flex items-baseline justify-between gap-3">
        <h1 className="font-display text-title text-fg">{t("after.timeline.heading")}</h1>
        {timeline && (
          <p className="text-label text-fg-muted shrink-0">
            {timeline.doneCount} / {timeline.totalCount}
          </p>
        )}
      </div>

      {isLoading && !loadFailed && (
        <p role="status" className="text-label text-fg-muted">
          {t("taskSave.loading")}
        </p>
      )}
      {loadFailed && (
        <aside role="alert" className="bg-surface space-y-3 rounded-lg p-4">
          <p className="text-label">{t("taskSave.loadError")}</p>
          <ActionButton variant="secondary" size="sub" onClick={retry}>
            {t("scheduleStorage.retry")}
          </ActionButton>
        </aside>
      )}

      <EffectiveNotice effectiveAt={timeline?.effectiveAt ?? null} />

      {query.data && timeline && <Rail data={query.data} rows={timeline.rows} />}
    </section>
  );
}

/** 신고 전에도 고정 문구를 보여 준다. 신고한 날을 넣었으면 실제 효력 시작일을 같이 보여 준다 */
function EffectiveNotice({ effectiveAt }: { effectiveAt: string | null }) {
  const { t, i18n } = useTranslation();
  return (
    <aside className="bg-surface flex gap-3 rounded-lg p-4">
      <Clock className="text-lime mt-0.5 size-5 shrink-0" aria-hidden />
      <div className="flex min-w-0 flex-col gap-1">
        <p className="text-body text-fg font-semibold">{t("after.effective.title")}</p>
        <p className="text-label text-fg-muted">{t("after.effective.desc")}</p>
        {effectiveAt && (
          <p className="text-label text-lime font-semibold">
            {t("after.effective.from", {
              date: formatTimelineDate(effectiveDate(effectiveAt), i18n.language),
            })}
          </p>
        )}
      </div>
    </aside>
  );
}

function Rail({ data, rows }: { data: TimelineResponse; rows: AfterRow[] }) {
  const { t, i18n } = useTranslation();
  const balance = data.balance;
  const badge = [
    balance.date ? formatTimelineDate(balance.date, i18n.language) : null,
    t("timeline.balanceDay"),
    balance.date
      ? balance.dDay === 0
        ? t("timeline.today")
        : formatDDay(balance.dDay)
      : t("timeline.dateUnknown"),
  ]
    .filter(Boolean)
    .join(" · ");

  return (
    <div>
      <div className="text-caption text-fg-muted flex items-center justify-between" aria-hidden>
        <span className="flex items-center gap-1.5">
          <span className="bg-pink size-2 rounded-full" />
          {t("timeline.myEvents")}
        </span>
        <span className="flex items-center gap-1.5">
          {t("timeline.myTasks")}
          <span className="bg-lime size-2 rounded-full" />
        </span>
      </div>

      <h2 className="relative z-10 flex justify-center pt-4 pb-3">
        <span className="text-caption bg-surface-2 text-fg max-w-full rounded-full px-4 py-2 text-center font-semibold">
          {badge}
        </span>
      </h2>

      <div className="relative flex pb-3">
        <span className="bg-line absolute inset-y-0 left-1/2 w-0.5 -translate-x-1/2" aria-hidden />
        <div className="min-w-0 flex-1 pr-5">
          <Events events={data.events} />
        </div>
        <ol aria-label={t("timeline.myTasks")} className="min-w-0 flex-1 space-y-2 pl-5">
          {rows.map((row) => (
            <li key={row.taskCode} className="relative">
              <TaskDot row={row} />
              <TaskCard row={row} today={data.today} />
            </li>
          ))}
        </ol>
      </div>
    </div>
  );
}

function Events({ events }: { events: TimelineEvent[] }) {
  const { t, i18n } = useTranslation();
  if (events.length === 0) {
    return (
      <Link
        to="/schedule?mode=manual"
        className="border-pink/60 text-label focus-visible:ring-lime block rounded-lg border border-dashed p-3 focus-visible:ring-2"
      >
        <span className="block">{t("after.timeline.emptyEvents")}</span>
        <span className="text-pink mt-2 inline-flex min-h-11 items-center gap-1 font-semibold">
          {t("app.schedule")}
          <ArrowRight className="size-4" aria-hidden />
        </span>
      </Link>
    );
  }
  return (
    <ul className="space-y-2" aria-label={t("timeline.myEvents")}>
      {[...groupTimelineEvents(events)].flatMap(([date, group]) =>
        group.map((event) => (
          <li key={event.id}>
            <Link
              to="/schedule?mode=manual"
              className="bg-surface text-label focus-visible:ring-lime block min-h-12 rounded-md p-3 focus-visible:ring-2"
            >
              <span className="text-pink text-caption block font-semibold">
                {formatTimelineDate(date, i18n.language)}
                {event.time ? ` ${event.time}` : ""}
              </span>
              <span className="mt-1 block break-words">
                {event.title ?? t(`eventType.${event.eventType}`)}
              </span>
              {event.flag && (
                <span className="text-amber text-caption mt-2 inline-flex items-center gap-1">
                  <CircleAlert className="size-3 shrink-0" aria-hidden />
                  {t("checkResult.NEEDS_CHECK")}
                </span>
              )}
            </Link>
          </li>
        )),
      )}
    </ul>
  );
}

function TaskDot({ row }: { row: AfterRow }) {
  return (
    <span
      className={cn(
        "absolute top-3 -left-8 z-10 flex size-6 items-center justify-center rounded-full",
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

/** 카드 아래 줄: "11.28(금) · D-1", 법정 기한이 있으면 "12.12까지" */
function TaskCard({ row, today }: { row: AfterRow; today: string }) {
  const { t, i18n } = useTranslation();
  const date = (value: string) => withYear(value, today, formatTimelineDate(value, i18n.language));
  const due = row.dueDate
    ? [date(row.dueDate), row.dDay === 0 ? t("timeline.today") : formatDDay(row.dDay)]
        .filter(Boolean)
        .join(" · ")
    : t("timeline.dateUnknown");
  const className = cn(
    "flex min-h-12 flex-col justify-center gap-1 rounded-md px-3 py-2",
    row.isCurrent ? "border-lime bg-surface border" : "bg-surface",
  );
  const content = (
    <>
      {row.isCurrent && (
        <span className="text-caption text-lime font-semibold">{t("after.timeline.now")}</span>
      )}
      <span
        className={cn(
          "text-label font-semibold break-keep",
          row.status === "TODO" && row.isReady ? "text-fg" : "text-fg-muted",
        )}
      >
        {t(`task.${row.taskCode}.title`)}
      </span>
      {row.status === "TODO" && <span className="text-caption text-fg-muted">{due}</span>}
      {row.status === "TODO" && row.deadline && (
        <span className="text-caption text-fg-dim">
          {t("after.timeline.deadline", {
            date: date(row.deadline),
          })}
        </span>
      )}
      {!row.isReady && (
        <span className="text-caption text-fg-dim">{t("before.timeline.preparing")}</span>
      )}
    </>
  );
  return row.isReady ? (
    <Link
      to={`/tasks/${row.taskCode}`}
      aria-label={`${t(`task.${row.taskCode}.title`)} · ${t(`taskStatus.${row.status}`)} · ${due}`}
      aria-current={row.isCurrent ? "step" : undefined}
      className={cn(className, "focus-visible:ring-lime focus-visible:ring-2")}
    >
      {content}
    </Link>
  ) : (
    <div className={className}>{content}</div>
  );
}
