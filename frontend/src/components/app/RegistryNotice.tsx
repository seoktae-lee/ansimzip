import { Info } from "lucide-react";
import { useTranslation } from "react-i18next";

/** 등기부 결과 화면에 항상 붙인다 (CLAUDE.md 표현 수위, 디자인시스템 7장) */
export function RegistryNotice() {
  const { t } = useTranslation();
  return (
    <aside className="bg-surface-2 flex gap-2 rounded-md p-4">
      <Info className="text-fg-muted mt-0.5 size-4 shrink-0" aria-hidden />
      <div className="flex flex-col gap-1">
        <p className="text-label text-fg font-semibold">{t("registryNotice.checkOriginal")}</p>
        <p className="text-caption text-fg-dim">{t("registryNotice.notLegalAdvice")}</p>
      </div>
    </aside>
  );
}
