import { ChevronLeft } from "lucide-react";
import { useTranslation } from "react-i18next";
import { useNavigate } from "react-router";
import type { Phase } from "@/types/api";

type Props = {
  /** "계약 후 · 3/5" 처럼 흐름 속 위치를 보여줄 때 (order 는 서버가 준 값, total 은 그 단계 할 일 수) */
  position?: { phase: Phase; order: number; total: number };
  /** 위치 대신 맥락을 보여줄 때. 예: "11.28 잔금일" */
  context?: string;
  onBack?: () => void;
};

/** 단계 · 상세 화면 상단 줄: 왼쪽 뒤로가기, 오른쪽 위치 (디자인시스템 5-1) */
export function StepHeader({ position, context, onBack }: Props) {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const right = position
    ? t("step.position", {
        phase: t(`phase.${position.phase}`),
        order: String(position.order),
        total: String(position.total),
      })
    : context;
  return (
    <header className="flex h-14 items-center justify-between px-3">
      <button
        type="button"
        onClick={onBack ?? (() => navigate(-1))}
        className="text-fg flex size-11 items-center justify-center rounded-full"
        aria-label={t("app.back")}
      >
        <ChevronLeft className="size-6" />
      </button>
      {right && <span className="text-label text-fg-muted px-3 font-medium">{right}</span>}
    </header>
  );
}
