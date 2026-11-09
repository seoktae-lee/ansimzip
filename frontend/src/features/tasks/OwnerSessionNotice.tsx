import { useTranslation } from "react-i18next";
import { ActionButton } from "@/components/app/ActionButton";
import type { useOwnerNameCheck } from "./useOwnerNameCheck";

export function OwnerSessionNotice({ check }: { check: ReturnType<typeof useOwnerNameCheck> }) {
  const { t } = useTranslation();
  if (!check.blocked) return null;
  const failed = check.sessionState === "failed";
  return (
    <aside role={failed ? "alert" : "status"} className="bg-surface text-label mb-4 rounded-lg p-4">
      <p>{t(failed ? "taskSave.sessionError" : "taskSave.checking")}</p>
      {failed && (
        <ActionButton
          variant="secondary"
          size="sub"
          className="mt-3"
          onClick={check.recheckSession}
        >
          {t("schedulePaste.retryLoad")}
        </ActionButton>
      )}
    </aside>
  );
}
