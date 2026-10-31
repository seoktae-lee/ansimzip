import { useTranslation } from "react-i18next";

/** 아직 만들지 않은 화면 자리. 담당자가 features/ 에 화면을 만들면 router.tsx 에서 바꿔 끼운다 */
export function Placeholder({ name, owner }: { name: string; owner: string }) {
  const { t } = useTranslation();
  return (
    <div className="flex flex-col gap-2 px-6 pt-8">
      <h1 className="font-display text-title text-fg">{t("placeholder.title", { name })}</h1>
      <p className="text-body text-fg-muted">{t("placeholder.desc", { owner })}</p>
    </div>
  );
}
