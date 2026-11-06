import { PhaseToggle } from "@/components/app/PhaseToggle";
import type { Phase } from "@/types/api";

/** main 안에서 고정해 로고 줄 아래에 붙이고, 진행률·일정만 스크롤한다. */
export function TimelinePhaseBar({
  value,
  onChange,
}: {
  value: Phase;
  onChange: (phase: Phase) => void;
}) {
  return (
    <div className="bg-ink sticky top-0 z-20 shrink-0 px-6 pt-3 pb-4">
      <PhaseToggle value={value} onChange={onChange} />
    </div>
  );
}
