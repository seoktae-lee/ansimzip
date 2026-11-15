import { useTranslation } from "react-i18next";
import { cn } from "@/lib/utils";
import type { Phase } from "@/types/api";

const PHASES: Phase[] = ["BEFORE", "DURING", "AFTER"];

type Props = {
  value: Phase;
  onChange: (phase: Phase) => void;
  /** 서버가 판단한 지금 단계. 작은 점으로 표시한다 */
  currentPhase?: Phase;
};

/** 타임라인 위 계약 전 · 중 · 후 토글. 고른 것만 lime (칩 on) */
export function PhaseToggle({ value, onChange, currentPhase }: Props) {
  const { t } = useTranslation();
  return (
    <div role="tablist" className="bg-surface grid grid-cols-3 gap-1 rounded-full p-1">
      {PHASES.map((phase) => {
        const selected = phase === value;
        return (
          <button
            key={phase}
            type="button"
            role="tab"
            aria-selected={selected}
            onClick={() => onChange(phase)}
            className={cn(
              "text-label relative min-h-11 rounded-full px-2 py-2 font-semibold transition-colors",
              selected ? "bg-lime text-ink" : "text-fg-muted",
            )}
          >
            {t(`phase.${phase}`)}
            {phase === currentPhase && (
              <span
                className={cn(
                  "absolute top-2 right-3 size-1.5 rounded-full",
                  selected ? "bg-ink" : "bg-lime",
                )}
                aria-hidden
              />
            )}
          </button>
        );
      })}
    </div>
  );
}
