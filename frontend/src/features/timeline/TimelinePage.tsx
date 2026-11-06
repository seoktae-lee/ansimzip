import { useQuery } from "@tanstack/react-query";
import { useMe } from "@/lib/api/auth";
import { getManualSchedule, manualScheduleKey } from "@/lib/api/manualSchedule";
import { ActionButton } from "@/components/app/ActionButton";
import { useTranslation } from "react-i18next";
import { useSearchParams } from "react-router";
import { Placeholder } from "@/app/Placeholder";
import { BeforeTimeline } from "@/features/before/BeforeTimeline";
import type { Phase } from "@/types/api";
import { DuringTimeline } from "./DuringTimeline";
import { createEmptyDuringTimeline } from "./model";
import { TimelinePhaseBar } from "./TimelinePhaseBar";

/** 첫 단위는 계약 중 템플릿. 실제 조회·완료 저장은 다음 단위에서 연결한다. */
const emptyTimeline = createEmptyDuringTimeline();

export default function TimelinePage() {
  const { t } = useTranslation();
  const [params, setParams] = useSearchParams();
  const requestedPhase = params.get("phase");
  // 계약 날짜가 아직 없으면 현재 단계는 BEFORE 다 (API.md 8-3)
  const phase: Phase =
    requestedPhase === "DURING" || requestedPhase === "AFTER" ? requestedPhase : "BEFORE";

  const me = useMe();
  const query = useQuery({
    queryKey: manualScheduleKey(me.data?.id),
    queryFn: getManualSchedule,
    enabled: Boolean(me.data) && phase === "DURING",
    retry: false,
    refetchOnWindowFocus: true,
  });
  const data =
    query.data && me.data
      ? {
          ...createEmptyDuringTimeline(),
          contract: query.data.contract,
          balance: query.data.balance,
          events: query.data.events,
        }
      : emptyTimeline;
  function changePhase(nextPhase: Phase) {
    setParams((previous) => {
      const next = new URLSearchParams(previous);
      next.set("phase", nextPhase);
      return next;
    });
  }

  return (
    <>
      <TimelinePhaseBar value={phase} onChange={changePhase} />
      {phase === "BEFORE" ? (
        <BeforeTimeline />
      ) : phase === "DURING" ? (
        <div className="px-6 pb-8">
          {(me.isPending || (me.data && query.isPending)) && (
            <p role="status" className="text-label text-fg-muted mb-4">
              {t("scheduleStorage.loading")}
            </p>
          )}
          {(me.isError || (me.data && query.isError)) && (
            <aside role="alert" className="bg-surface mb-4 space-y-3 rounded-lg p-4">
              <p className="text-label">{t("scheduleStorage.loadError")}</p>
              <ActionButton
                variant="secondary"
                size="sub"
                onClick={() => {
                  if (me.isError) void me.refetch();
                  else void query.refetch();
                }}
              >
                {t("scheduleStorage.retry")}
              </ActionButton>
            </aside>
          )}
          {me.data && query.data && (
            <p className="text-caption text-fg-muted mb-4">{t("scheduleStorage.taskPending")}</p>
          )}
          <DuringTimeline data={data} onAfter={() => changePhase("AFTER")} />
        </div>
      ) : (
        <Placeholder name={`${t(`phase.${phase}`)} ${t("tab.timeline")}`} owner="동규" />
      )}
    </>
  );
}
