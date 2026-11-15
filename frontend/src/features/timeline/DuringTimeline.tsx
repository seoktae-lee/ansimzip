import type { ReactNode } from "react";
import { ArrowRight, Check, CircleAlert } from "lucide-react";
import { useTranslation } from "react-i18next";
import { Link } from "react-router";
import { formatDDay } from "@/lib/dday";
import { cn } from "@/lib/utils";
import type { TimelineEvent, TimelineTask } from "@/types/api";
import {
  formatTimelineDate,
  getDuringProgress,
  groupTimelineEvents,
  type DuringTimelineData,
  type TimelineBoundary,
} from "./model";

type Props = {
  data: DuringTimelineData;
  onAfter: () => void;
  taskHref?: (task: TimelineTask) => string;
  scheduleHref?: string;
};

/** 석태 담당 시안 1·7·7-1: 왼쪽 내 일정, 가운데 진행 선, 오른쪽 할 일. */
export function DuringTimeline({
  data,
  onAfter,
  taskHref,
  scheduleHref = "/schedule?mode=manual",
}: Props) {
  const { t, i18n } = useTranslation();
  const progress = getDuringProgress(data.tasks);
  const eventGroups = groupTimelineEvents(data.events);
  const contractEvents = data.contract.date ? (eventGroups.get(data.contract.date) ?? []) : [];
  const otherGroups = [...eventGroups].filter(([date]) => date !== data.contract.date);
  const balanceIsGrouped = otherGroups.some(([date]) => date === data.balance.date);

  function taskTitle(task: TimelineTask) {
    const code = task.taskCode;
    if (code === "AGENT_LICENSE") return t("timeline.taskTitle.AGENT_LICENSE");
    if (code === "CONTRACT_LEDGER_MATCH") return t("timeline.taskTitle.CONTRACT_LEDGER_MATCH");
    return t(`task.${code}.title`);
  }

  const balanceNote = (
    <div className="space-y-2">
      <p className="text-caption text-fg-muted">{t("timeline.balanceRegistryNote")}</p>
      <Link
        to="/tasks/REGISTRY_BEFORE_BALANCE"
        className="text-label text-lime focus-visible:ring-lime inline-flex min-h-11 items-center gap-1 rounded-sm font-semibold focus-visible:ring-2"
      >
        {t("task.REGISTRY_BEFORE_BALANCE.title")}
        <ArrowRight className="size-4 shrink-0" aria-hidden />
      </Link>
      <p className="text-caption text-fg-muted">{t("timeline.balanceNote")}</p>
    </div>
  );

  return (
    <section aria-label={t("timeline.duringTitle")} className="flex flex-col gap-4">
      <div className="flex items-baseline justify-between gap-3">
        <h1 className="font-display text-title text-fg">{t("timeline.duringHeading")}</h1>
        <p className="text-label text-fg-muted shrink-0">
          {progress.doneCount} / {progress.totalCount}
        </p>
      </div>
      {(data.contract.date || progress.doneCount > 0) && (
        <div
          className={cn(
            "bg-surface flex min-h-16 items-center gap-3 rounded-lg p-4",
            progress.isComplete && "border-lime border",
          )}
          role="status"
        >
          {progress.isComplete ? (
            <span className="bg-lime text-ink flex size-8 shrink-0 items-center justify-center rounded-full">
              <Check className="size-5" aria-hidden />
            </span>
          ) : (
            <span className="font-display text-figure text-lime shrink-0">
              {data.contract.dDay === 0
                ? t("timeline.today")
                : (formatDDay(data.contract.dDay) ?? t("phase.DURING"))}
            </span>
          )}
          <div className="min-w-0 flex-1">
            <p className="text-label font-semibold">
              {progress.isComplete
                ? t("timeline.complete", { count: progress.totalCount })
                : t("timeline.contractDay")}
            </p>
            <p className="text-caption text-fg-muted mt-1">
              {progress.isComplete
                ? data.balance.date
                  ? t("timeline.nextBalance", {
                      date: formatTimelineDate(data.balance.date, i18n.language),
                    })
                  : t("timeline.nextAfter")
                : progress.nextTask
                  ? t("timeline.nextTask", {
                      order: String(progress.nextTask.order),
                      title: taskTitle(progress.nextTask),
                    })
                  : t("timeline.skippedRemain")}
            </p>
          </div>
          {progress.isComplete && (
            <button
              type="button"
              onClick={onAfter}
              className="text-label text-lime focus-visible:ring-lime inline-flex min-h-11 shrink-0 items-center gap-1 rounded-sm font-semibold focus-visible:ring-2"
            >
              {t("phase.AFTER")}
              <ArrowRight className="size-4" aria-hidden />
            </button>
          )}
        </div>
      )}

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

      <div>
        <BoundaryBadge
          boundary={data.contract}
          label={t("timeline.contractDay")}
          active={data.contract.date !== null && !progress.isComplete}
          complete={progress.isComplete}
        />
        <div className="relative flex pb-3">
          <span
            className="bg-line absolute inset-y-0 left-1/2 w-0.5 -translate-x-1/2"
            aria-hidden
          />
          <div className="min-w-0 flex-1 pr-5">
            {data.events.length === 0 ? (
              <Link
                to={scheduleHref}
                className="border-pink/60 text-label focus-visible:ring-lime block rounded-lg border border-dashed p-3 focus-visible:ring-2"
              >
                <span className="block">{t("timeline.emptyEvents")}</span>
                <span className="text-pink mt-2 inline-flex min-h-11 items-center gap-1 font-semibold">
                  {t("app.schedule")}
                  <ArrowRight className="size-4" aria-hidden />
                </span>
              </Link>
            ) : (
              <EventList events={contractEvents} scheduleHref={scheduleHref} />
            )}
          </div>
          <ol aria-label={t("timeline.myTasks")} className="min-w-0 flex-1 space-y-2 pl-5">
            {progress.tasks.map((task) => {
              const current = task.taskCode === progress.nextTask?.taskCode;
              return (
                <li key={task.taskCode} className="relative">
                  <span
                    className={cn(
                      "absolute top-3 -left-8 flex size-6 items-center justify-center rounded-full",
                      task.status === "DONE" && "bg-lime text-ink",
                      task.status === "SKIPPED" && "border-fg-muted bg-ink border-2 border-dashed",
                      task.status === "TODO" &&
                        (current ? "bg-ink ring-lime ring-2 ring-inset" : "bg-surface-2"),
                    )}
                    aria-hidden
                  >
                    {task.status === "DONE" && <Check className="size-4" strokeWidth={3} />}
                  </span>
                  <Link
                    to={taskHref?.(task) ?? `/tasks/${task.taskCode}`}
                    aria-current={current ? "step" : undefined}
                    aria-label={`${t(`task.${task.taskCode}.title`)} · ${t(`taskStatus.${task.status}`)}`}
                    className={cn(
                      "text-label focus-visible:ring-lime flex min-h-12 items-center rounded-md px-3 py-2 focus-visible:ring-2",
                      current ? "bg-surface-2 font-semibold" : "bg-surface",
                      task.status === "TODO" ? "text-fg" : "text-fg-muted",
                    )}
                  >
                    {taskTitle(task)}
                  </Link>
                </li>
              );
            })}
          </ol>
        </div>

        {otherGroups.map(([date, events]) => {
          const isBalance = date === data.balance.date;
          return (
            <div key={date}>
              <BoundaryBadge
                boundary={isBalance ? data.balance : { date, dDay: events[0]?.dDay ?? null }}
                label={isBalance ? t("timeline.balanceDay") : undefined}
                active={isBalance && progress.isComplete}
              />
              <EventRow events={events} scheduleHref={scheduleHref}>
                {isBalance && balanceNote}
              </EventRow>
            </div>
          );
        })}
        {!balanceIsGrouped && (
          <>
            <BoundaryBadge
              boundary={data.balance}
              label={t("timeline.balanceDay")}
              active={progress.isComplete && data.balance.date !== null}
            />
            <EventRow events={[]} scheduleHref={scheduleHref}>
              {balanceNote}
            </EventRow>
          </>
        )}
      </div>
    </section>
  );
}

function BoundaryBadge({
  boundary,
  label,
  active = false,
  complete = false,
}: {
  boundary: TimelineBoundary;
  label?: string;
  active?: boolean;
  complete?: boolean;
}) {
  const { t, i18n } = useTranslation();
  const parts = [
    boundary.date ? formatTimelineDate(boundary.date, i18n.language) : null,
    label,
    complete
      ? t("timeline.finished")
      : boundary.date
        ? boundary.dDay === 0
          ? t("timeline.today")
          : formatDDay(boundary.dDay)
        : t("timeline.dateUnknown"),
  ].filter(Boolean);
  return (
    <h2 className="relative z-10 flex justify-center pb-3">
      <span
        className={cn(
          "text-caption max-w-full rounded-full px-4 py-2 text-center font-semibold",
          active ? "bg-lime text-ink" : "bg-surface-2 text-fg",
        )}
      >
        {parts.join(" · ")}
      </span>
    </h2>
  );
}

function EventRow({
  events,
  children,
  scheduleHref,
}: {
  events: TimelineEvent[];
  children: ReactNode;
  scheduleHref: string;
}) {
  return (
    <div className="relative flex pb-4">
      <span className="bg-line absolute inset-y-0 left-1/2 w-0.5 -translate-x-1/2" aria-hidden />
      <div className="min-w-0 flex-1 pr-5">
        <EventList events={events} scheduleHref={scheduleHref} />
      </div>
      <div className="min-w-0 flex-1 pl-5">{children}</div>
    </div>
  );
}

function EventList({ events, scheduleHref }: { events: TimelineEvent[]; scheduleHref: string }) {
  const { t } = useTranslation();
  return (
    <ul className="space-y-2" aria-label={t("timeline.myEvents")}>
      {events.map((event) => (
        <li key={event.id}>
          <Link
            to={scheduleHref}
            className="bg-surface text-label focus-visible:ring-lime block min-h-12 rounded-md p-3 focus-visible:ring-2"
          >
            <span className="text-pink text-caption block font-semibold">
              {event.time ?? t(`timeline.source.${event.source}`)}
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
      ))}
    </ul>
  );
}
