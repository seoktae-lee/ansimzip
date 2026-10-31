import { ExternalLink } from "lucide-react";
import { useTranslation } from "react-i18next";
import { EXTERNAL_LINKS, type ExternalLinkKey } from "@/constants/externalLinks";

/** 밖으로 나가는 링크 카드. 주소는 constants/externalLinks.ts, 이름·설명은 i18n link.<key> */
export function LinkCard({
  linkKey,
  description,
}: {
  linkKey: ExternalLinkKey;
  description?: string;
}) {
  const { t } = useTranslation();
  return (
    <a
      href={EXTERNAL_LINKS[linkKey]}
      target="_blank"
      rel="noopener noreferrer"
      className="bg-surface flex min-h-11 items-center gap-3 rounded-lg p-4"
    >
      <span className="flex min-w-0 flex-1 flex-col gap-0.5">
        <span className="text-heading text-fg font-bold">{t(`link.${linkKey}.title`)}</span>
        <span className="text-label text-fg-muted">{description ?? t(`link.${linkKey}.desc`)}</span>
      </span>
      <ExternalLink className="text-fg-muted size-5 shrink-0" aria-label={t("link.open")} />
    </a>
  );
}
