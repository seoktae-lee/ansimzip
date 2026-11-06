import { useTranslation } from "react-i18next";

/** 완료 저장이 연결되기 전에도 화면 이동과 완료를 혼동하지 않게 한다. */
export function TaskCompletionNotice() {
  const { t } = useTranslation();
  return (
    <aside
      className="bg-surface text-label mt-4 space-y-2 rounded-lg p-4"
      aria-label={t("taskDetail.noticeTitle")}
    >
      <p className="font-semibold">{t("taskDetail.noticeTitle")}</p>
      <p className="text-fg-muted">{t("taskDetail.notSaved")}</p>
    </aside>
  );
}
