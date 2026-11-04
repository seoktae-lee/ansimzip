import { useTranslation } from "react-i18next";
import { CheckResultCard } from "@/components/app/CheckResultCard";
import { RegistryNotice } from "@/components/app/RegistryNotice";
import { formatShortDate } from "@/lib/dday";
import { formatKrw } from "@/lib/money";
import type { RegistryCheckResponse } from "@/types/api";

/**
 * 등기부 확인 결과 카드 4개 (API.md 8-7, 시안 "등기부 업로드 결과").
 * 위험이라고 단정하지 않고 기록된 사실과 숫자만 보여 준다 (디자인시스템 7장). 이름·주소는 서버가 돌려주지 않는다.
 */
export function RegistryResultView({ result }: { result: RegistryCheckResponse }) {
  const { t } = useTranslation();
  const needsCheck = result.summary.needsCheckCount;
  const { address, ownership, mortgage, restriction } = result;

  return (
    <div className="flex flex-col gap-3">
      <div className="flex flex-col gap-2">
        {needsCheck > 0 && (
          <span className="bg-amber text-ink text-label self-start rounded-sm px-2 py-1 font-semibold">
            {t("before.registry.result.needsCheckChip", { count: needsCheck })}
          </span>
        )}
        <h1 className="font-display text-title text-fg">
          {needsCheck > 0
            ? t("before.registry.result.needsCheckTitle")
            : t("before.registry.result.noIssueTitle")}
        </h1>
        {result.issuedAt && (
          <p className="text-caption text-fg-muted">
            {t("before.registry.result.issuedAt", {
              date: formatShortDate(result.issuedAt.slice(0, 10)),
            })}
          </p>
        )}
      </div>

      {result.pendingApplication && (
        <p
          role="status"
          className="border-amber bg-amber-tint text-body text-fg rounded-md border p-4"
        >
          {t("before.registry.result.pending")}
        </p>
      )}

      <CheckResultCard title={t("before.registry.result.address.title")} result={address.result}>
        <p className="text-fg-muted">
          {address.isMatched
            ? t("before.registry.result.address.matched")
            : t("before.registry.result.address.notMatched")}
        </p>
      </CheckResultCard>

      <CheckResultCard
        title={t("before.registry.result.ownership.title")}
        result={ownership.result}
      >
        <p className="text-fg-muted">
          {t(`before.registry.result.ownership.${ownership.ownerNameMatch}`)}
          {" · "}
          {ownership.hasTrust ? (
            <span className="text-amber">{t("before.registry.result.ownership.trust")}</span>
          ) : (
            t("before.registry.result.ownership.noTrust")
          )}
        </p>
      </CheckResultCard>

      <CheckResultCard title={t("before.registry.result.mortgage.title")} result={mortgage.result}>
        {mortgage.count === 0 ? (
          <p className="text-fg-muted">{t("before.registry.result.mortgage.none")}</p>
        ) : (
          <div className="flex flex-col gap-2">
            <p>
              {t("before.registry.result.mortgage.some", {
                count: mortgage.count,
                total: formatKrw(mortgage.maxClaimTotal),
              })}
            </p>
            <ul className="text-label text-fg-muted flex flex-col gap-1">
              {mortgage.items.map((item) => (
                <li key={item.receiptNo}>
                  {t("before.registry.result.mortgage.item", {
                    rank: item.rankNo,
                    date: formatShortDate(item.receiptDate),
                    amount:
                      item.maxClaimAmount === null
                        ? t("before.registry.result.mortgage.unknownAmount")
                        : formatKrw(item.maxClaimAmount),
                  })}
                </li>
              ))}
            </ul>
          </div>
        )}
        {mortgage.isSourceMismatch && <SourceMismatch />}
      </CheckResultCard>

      <CheckResultCard
        title={t("before.registry.result.restriction.title")}
        result={restriction.result}
      >
        {restriction.items.length === 0 ? (
          <p className="text-fg-muted">{t("before.registry.result.restriction.none")}</p>
        ) : (
          <div className="flex flex-col gap-2">
            <p>
              {t("before.registry.result.restriction.some", { count: restriction.items.length })}
            </p>
            <ul className="text-label text-fg-muted flex flex-col gap-1">
              {restriction.items.map((item) => (
                <li key={item.receiptNo}>
                  {t("before.registry.result.restriction.item", {
                    type: t(`before.registry.result.restriction.${item.type}`),
                    date: formatShortDate(item.receiptDate),
                  })}
                </li>
              ))}
            </ul>
            <p className="text-caption text-fg-muted">
              {t("before.registry.result.restriction.ask")}
            </p>
          </div>
        )}
        {restriction.isSourceMismatch && <SourceMismatch />}
      </CheckResultCard>

      <RegistryNotice />
    </div>
  );
}

function SourceMismatch() {
  const { t } = useTranslation();
  return (
    <p className="text-caption text-amber mt-2">{t("before.registry.result.sourceMismatch")}</p>
  );
}
