import { useSearchParams } from "react-router";
import { useTranslation } from "react-i18next";
import { Placeholder } from "@/app/Placeholder";
import { PhaseToggle } from "@/components/app/PhaseToggle";
import type { Phase } from "@/types/api";
import { BeforeTimeline } from "./BeforeTimeline";

/**
 * 타임라인 탭 입구. 석태 #71 의 TimelinePage 가 머지되면 이 파일은 지우고,
 * 그 화면의 BEFORE Placeholder 자리에 BeforeTimeline 을 넣는다.
 */
export default function TimelineEntryPage() {
  const { t } = useTranslation();
  const [params, setParams] = useSearchParams();
  const requested = params.get("phase");
  // 계약 날짜가 아직 없으면 현재 단계는 BEFORE 다 (API.md 8-3)
  const phase: Phase = requested === "DURING" || requested === "AFTER" ? requested : "BEFORE";

  return (
    <>
      <div className="bg-ink sticky top-0 z-20 shrink-0 px-6 pt-3 pb-4">
        <PhaseToggle value={phase} onChange={(next) => setParams({ phase: next })} />
      </div>
      {phase === "BEFORE" ? (
        <BeforeTimeline />
      ) : (
        <Placeholder
          name={`${t(`phase.${phase}`)} ${t("tab.timeline")}`}
          owner={phase === "DURING" ? "석태" : "동규"}
        />
      )}
    </>
  );
}
