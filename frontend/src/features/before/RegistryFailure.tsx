import { useTranslation } from "react-i18next";
import { BottomCTA } from "@/components/app/BottomCTA";
import { LinkCard } from "@/components/app/LinkCard";
import { RegistryNotice } from "@/components/app/RegistryNotice";
import { StepHeader } from "@/components/app/StepHeader";
import type { Phase } from "@/types/api";
import type { FailureCode } from "./registryFailureCode";

export type StepPosition = { phase: Phase; order: number; total: number };

/**
 * 3-4 등기부 읽기 실패: 신호색 없이 남아 있는 것 → 왜 → 어떻게 → 다시 시도 (디자인시스템 5-3).
 * kept 는 화면마다 남겨 두는 입력이 달라서 받는다(계약 전 = 이름 · 주소, 다시 보기 = 이름).
 */
export function RegistryFailure({
  code,
  kept,
  position,
  onBack,
  onRetry,
}: {
  code: FailureCode;
  kept: string;
  position?: StepPosition;
  onBack: () => void;
  onRetry: () => void;
}) {
  const { t } = useTranslation();
  return (
    <>
      <StepHeader position={position} onBack={onBack} />
      <div className="flex flex-col gap-3 px-6 pb-6">
        <h1 className="font-display text-title text-fg">{t("before.registry.failed.title")}</h1>
        <p className="text-body text-fg-muted">{kept}</p>
        <p className="text-body text-fg">{t(`before.registry.failed.${code}`)}</p>
        <LinkCard linkKey="iros" />
        <RegistryNotice />
      </div>
      <BottomCTA primary={{ label: t("before.registry.otherFile"), onClick: onRetry }} />
    </>
  );
}
