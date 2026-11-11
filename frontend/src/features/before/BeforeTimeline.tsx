import { ArrowRight, Check } from "lucide-react";
import { useQuery } from "@tanstack/react-query";
import { useTranslation } from "react-i18next";
import { Link } from "react-router";
import { ActionButton } from "@/components/app/ActionButton";
import { useMe } from "@/lib/api/auth";
import { beforeTimelineKey, getBeforeTimelineResponse } from "@/lib/api/timeline";
import { readStorage } from "@/lib/storage";
import { cn } from "@/lib/utils";
import { getBeforeTimeline, statusesFromServer, type BeforeRow } from "./beforeTimelineModel";

/**
 * 계약 전 타임라인 고정 템플릿. 계약 날짜 전이라 D-Day 를 보여주지 않는다.
 * 로그인했으면 서버 상태(GET /timeline?phase=BEFORE), 아니면 브라우저 완료 상태로 그린다 (API.md 8-4).
 */
export function BeforeTimeline() {
  const { t } = useTranslation();
  const me = useMe({ staleTime: 0, refetchOnWindowFocus: true });
  const owner = me.data?.id;
  const server = useQuery({
    queryKey: beforeTimelineKey(owner ?? 0),
    queryFn: ({ signal }) => getBeforeTimelineResponse(signal),
    enabled: owner !== undefined,
    staleTime: 0,
    retry: false,
    refetchOnWindowFocus: true,
  });
  const isLoading = me.isPending || (owner !== undefined && server.isPending);
  const loadFailed = (me.isError && !me.data) || (owner !== undefined && server.isError);
  // 로그인한 사람에게 브라우저 값을 보여 주면 서버와 다른 완료 수가 잠깐 보인다. 받을 때까지 비워 둔다.
  const stored =
    owner === undefined
      ? readStorage("tasks")
      : server.data
        ? statusesFromServer(server.data.tasks)
        : null;
  const { rows, doneCount, totalCount } = getBeforeTimeline(stored);

  return (
    <>
      <div className="px-6 pb-6">
        {isLoading && !loadFailed && (
          <p role="status" className="text-label text-fg-muted mb-4">
            {t("taskSave.loading")}
          </p>
        )}
        {loadFailed && (
          <aside role="alert" className="bg-surface mb-4 space-y-3 rounded-lg p-4">
            <p className="text-label">{t("taskSave.loadError")}</p>
            <ActionButton
              variant="secondary"
              size="sub"
              onClick={() => {
                if (me.isError) void me.refetch();
                else void server.refetch();
              }}
            >
              {t("scheduleStorage.retry")}
            </ActionButton>
          </aside>
        )}
        <div className="flex items-baseline justify-between gap-3">
          <h1 className="font-display text-title text-fg">{t("before.timeline.heading")}</h1>
          {/* 서버 값을 받기 전에는 "0 / 5"가 틀린 숫자일 수 있어 숨긴다 */}
          {(owner === undefined ? !me.isPending : server.data) && (
            <p className="text-label text-fg-muted shrink-0">
              {doneCount} / {totalCount}
            </p>
          )}
        </div>

        <div
          className="text-caption text-fg-muted mt-6 flex items-center justify-between"
          aria-hidden
        >
          <span className="flex items-center gap-1.5">
            <span className="bg-pink size-2 rounded-full" />
            {t("timeline.myEvents")}
          </span>
          <span className="flex items-center gap-1.5">
            {t("timeline.myTasks")}
            <span className="bg-lime size-2 rounded-full" />
          </span>
        </div>

        <div className="relative mt-4 flex pb-3">
          <span
            className="bg-line absolute inset-y-0 left-1/2 w-0.5 -translate-x-1/2"
            aria-hidden
          />
          <div className="min-w-0 flex-1 pr-5">
            <Link
              to="/schedule"
              className="border-pink/60 text-label focus-visible:ring-lime block rounded-lg border border-dashed p-3 focus-visible:ring-2"
            >
              <span className="block font-semibold">{t("before.timeline.laterTitle")}</span>
              <span className="text-caption text-fg-muted mt-1.5 block">
                {t("before.timeline.laterDesc")}
              </span>
              <span className="text-pink mt-2 inline-flex min-h-11 items-center gap-1 font-semibold">
                {t("app.schedule")}
                <ArrowRight className="size-4" aria-hidden />
              </span>
            </Link>
          </div>
          <ol className="min-w-0 flex-1 space-y-2 pl-5">
            {rows.map((row) => (
              <li key={row.taskCode} className="relative">
                <TaskDot row={row} />
                <TaskCard row={row} />
              </li>
            ))}
          </ol>
        </div>

        <h2 className="relative z-10 flex justify-center">
          <span
            className={cn(
              "text-caption max-w-full rounded-full px-4 py-2 text-center font-semibold",
              "bg-surface-2 text-fg",
            )}
          >
            {t("timeline.contractDay")}
          </span>
        </h2>
      </div>
    </>
  );
}

function TaskDot({ row }: { row: BeforeRow }) {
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

function TaskCard({ row }: { row: BeforeRow }) {
  const { t } = useTranslation();
  const className = cn(
    "flex min-h-12 flex-col justify-center gap-1 rounded-md px-3 py-2",
    row.isCurrent ? "border-lime bg-surface border" : "bg-surface",
  );
  const content = (
    <>
      <span className="flex flex-col gap-1">
        {row.isCurrent && (
          <span className="text-caption text-lime font-semibold">{t("before.timeline.first")}</span>
        )}
        <span
          className={cn(
            "text-label font-semibold break-keep",
            row.status === "TODO" && row.isReady ? "text-fg" : "text-fg-muted",
          )}
        >
          {t(`task.${row.taskCode}.title`)}
        </span>
      </span>
      {!row.isReady && (
        <span className="text-caption text-fg-dim">{t("before.timeline.preparing")}</span>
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
