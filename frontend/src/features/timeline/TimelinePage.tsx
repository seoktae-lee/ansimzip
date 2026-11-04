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
          <DuringTimeline data={emptyTimeline} onAfter={() => changePhase("AFTER")} />
        </div>
      ) : (
        <Placeholder name={`${t(`phase.${phase}`)} ${t("tab.timeline")}`} owner="동규" />
      )}
    </>
  );
}
