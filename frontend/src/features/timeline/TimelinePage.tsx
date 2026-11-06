import { useQuery, useQueryClient } from "@tanstack/react-query";
import { getMe, meQueryKey, useMe } from "@/lib/api/auth";
import { getDuringTimeline, timelineKey } from "@/lib/api/timeline";
import { ActionButton } from "@/components/app/ActionButton";
import { useTranslation } from "react-i18next";
import { useSearchParams } from "react-router";
import { Placeholder } from "@/app/Placeholder";
import { BeforeTimeline } from "@/features/before/BeforeTimeline";
import type { MeResponse, Phase } from "@/types/api";
import { DuringTimeline } from "./DuringTimeline";
import { TimelinePhaseBar } from "./TimelinePhaseBar";

export default function TimelinePage() {
  const { t } = useTranslation();
  const [params, setParams] = useSearchParams();
  const requestedPhase = params.get("phase");
  // 계약 날짜가 아직 없으면 현재 단계는 BEFORE 다 (API.md 8-3)
  const phase: Phase =
    requestedPhase === "DURING" || requestedPhase === "AFTER" ? requestedPhase : "BEFORE";

  const me = useMe({ staleTime: 0, refetchOnWindowFocus: true });
  const queryClient = useQueryClient();
  const query = useQuery({
    queryKey: timelineKey(me.data?.id),
    queryFn: async ({ signal }) => {
      // 다른 탭에서 세션이 바뀐 경우 이전 사용자 캐시 아래에 새 계정 결과를 넣지 않는다.
      const session = await getMe();
      if (signal.aborted) throw new DOMException("Cancelled", "AbortError");
      if (session?.id !== me.data?.id) {
        queryClient.setQueryData(meQueryKey, session);
        throw new Error("Session changed");
      }
      const value = await getDuringTimeline(signal);
      if (queryClient.getQueryData<MeResponse | null>(meQueryKey)?.id !== session?.id)
        throw new Error("Session changed");
      return value;
    },
    staleTime: 0,
    enabled: !me.isPending && !me.isError && phase === "DURING",
    retry: false,
    refetchOnWindowFocus: true,
  });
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
          {(me.isPending || (!me.isError && query.isPending)) && (
            <p role="status" className="text-label text-fg-muted mb-4">
              {t("taskSave.loading")}
            </p>
          )}
          {(me.isError || query.isError) && (
            <aside role="alert" className="bg-surface mb-4 space-y-3 rounded-lg p-4">
              <p className="text-label">{t("taskSave.loadError")}</p>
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
          {!me.isError && query.data && (
            <DuringTimeline data={query.data} onAfter={() => changePhase("AFTER")} />
          )}
        </div>
      ) : (
        <Placeholder name={`${t(`phase.${phase}`)} ${t("tab.timeline")}`} owner="동규" />
      )}
    </>
  );
}
