import type { ReactNode } from "react";
import { useTranslation } from "react-i18next";
import { cn } from "@/lib/utils";
import type { CheckResult } from "@/types/api";

/**
 * 확인 결과 카드 (등기부 주소·소유자·근저당·압류, 계약 중 대조 등). 위험이라고 단정하지 않고 사실과 숫자만 담는다.
 * - NO_ISSUE: 회색 배지
 * - NEEDS_CHECK: amber-tint 바탕 + amber 테두리 (확인 필요)
 * - VIOLATION: coral 테두리 (③ 특약 위반 전용)
 */
export function CheckResultCard({
  title,
  result,
  children,
}: {
  title: ReactNode;
  result: CheckResult;
  children?: ReactNode;
}) {
  return (
    <section
      className={cn(
        "flex flex-col gap-3 rounded-lg p-5",
        result === "NO_ISSUE" && "bg-surface",
        result === "NEEDS_CHECK" && "border-amber bg-amber-tint border",
        result === "VIOLATION" && "border-coral bg-surface border",
      )}
    >
      <div className="flex items-start justify-between gap-3">
        <h3 className="text-heading text-fg font-bold">{title}</h3>
        <ResultBadge result={result} />
      </div>
      {children && <div className="text-body text-fg">{children}</div>}
    </section>
  );
}

export function ResultBadge({ result }: { result: CheckResult }) {
  const { t } = useTranslation();
  return (
    <span
      className={cn(
        "text-label shrink-0 rounded-sm px-2 py-1 font-semibold",
        result === "NO_ISSUE" && "bg-surface-2 text-fg-muted",
        result === "NEEDS_CHECK" && "bg-amber text-ink",
        result === "VIOLATION" && "bg-coral text-ink",
      )}
    >
      {t(`checkResult.${result}`)}
    </span>
  );
}
