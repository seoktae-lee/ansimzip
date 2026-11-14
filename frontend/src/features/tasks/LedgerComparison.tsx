import type { ReactNode } from "react";
import { TaskCompletionNotice } from "./TaskCompletionNotice";
import { useState } from "react";
import { ExternalLink } from "lucide-react";
import { Link } from "react-router";
import { useTranslation } from "react-i18next";
import { StepHeader } from "@/components/app/StepHeader";
import { BottomCTA } from "@/components/app/BottomCTA";
import { TaskDetailStep } from "./TaskDetailStep";
import { EXTERNAL_LINKS } from "@/constants/externalLinks";
import { cn } from "@/lib/utils";
import { canCompleteLedger, compareLedger, type LedgerEvidence } from "./comparisonModel";
import type { ContractLedgerDraft } from "./ledgerModel";

type Props = {
  ownerCheck?: ReactNode;
  ownerConfirmed?: boolean;
  saveFeedback?: ReactNode;
  saving?: boolean;
  draft: ContractLedgerDraft;
  evidence: LedgerEvidence;
  state?: "ready" | "loading" | "error";
  onEdit: () => void;
  onDone?: () => void;
  onNext: () => void;
  onSkip?: () => void;
  onRetry?: () => void;
};
export function LedgerComparison({
  ownerCheck,
  ownerConfirmed = true,
  saveFeedback,
  saving = false,
  draft,
  evidence,
  state = "ready",
  onEdit,
  onDone,
  onNext,
  onSkip,
  onRetry,
}: Props) {
  const { t, i18n } = useTranslation();
  const [datesConfirmed, setDatesConfirmed] = useState(false);
  const rows = compareLedger(draft, evidence);
  const allMatch = rows.every((row) => row.matches);
  const ready = state === "ready";
  const completable = canCompleteLedger(rows, ready, datesConfirmed, ownerConfirmed);
  return (
    <>
      <StepHeader position={{ phase: "DURING", order: 4, total: 5 }} onBack={onEdit} />
      <div className="px-6 pt-4 pb-8">
        <h1 className="font-display text-title">{t("ledgerCompare.title")}</h1>
        <p className="text-body text-fg-muted mt-4">{t("ledgerCompare.intro")}</p>
        {saveFeedback ?? (!onDone && <TaskCompletionNotice />)}
        <ol className="mt-6 space-y-6">
          <TaskDetailStep
            number={1}
            title={t("ledgerCompare.sourceTitle")}
            mode={t("identity.inApp")}
          >
            <p className="text-label text-fg-muted break-words">
              {draft.address.roadAddress} {draft.dong} {draft.ho}
            </p>
            <button
              type="button"
              onClick={onEdit}
              className="text-label text-lime focus-visible:ring-lime inline-flex min-h-11 items-center rounded-sm font-semibold focus-visible:ring-2"
            >
              {t("ledgerCompare.change")}
            </button>
            {state === "loading" && (
              <p role="status" className="text-label text-fg-muted">
                {t("ledgerCompare.loading")}
              </p>
            )}
            {state === "error" && (
              <div role="alert" className="bg-surface rounded-lg p-4">
                <h3 className="text-heading font-bold">{t("ledgerCompare.error")}</h3>
                {onRetry && (
                  <button
                    type="button"
                    onClick={onRetry}
                    className="text-label focus-visible:ring-lime mt-2 min-h-11 rounded-sm underline focus-visible:ring-2"
                  >
                    {t("ledgerCompare.retry")}
                  </button>
                )}
              </div>
            )}
            {ready && evidence.building && (
              <div className="mt-3 space-y-2">
                {evidence.building.buildingName && (
                  <p className="text-label">{evidence.building.buildingName}</p>
                )}
                <p className="text-caption text-fg-muted">
                  {t("ledgerLookup.source", {
                    time: new Intl.DateTimeFormat(i18n.language, {
                      dateStyle: "short",
                      timeStyle: "short",
                      timeZone: "Asia/Seoul",
                    }).format(new Date(evidence.building.checkedAt)),
                  })}
                </p>
                {!evidence.building.isUnitFound && (
                  <p className="bg-surface-2 text-label rounded-md p-3">
                    {t(`ledgerLookup.status.${evidence.building.unitMatchStatus}`)}
                  </p>
                )}
              </div>
            )}
            {ready && !evidence.building && (
              <p className="border-lime text-label rounded-lg border p-4">
                {t("ledgerCompare.noBuilding")}
              </p>
            )}
            {ready && !ownerCheck && evidence.ownerMatch === "NO_REGISTRY" && (
              <div className="border-lime mt-3 rounded-lg border p-4">
                <p className="text-label">{t("ledgerCompare.noRegistry")}</p>
                <Link
                  to="/tasks/REGISTRY_BEFORE_CONTRACT"
                  className="text-label text-lime focus-visible:ring-lime mt-2 inline-flex min-h-11 items-center rounded-sm underline focus-visible:ring-2"
                >
                  {t("identity.openRegistry")}
                </Link>
              </div>
            )}
            {evidence.registryDate && (
              <p className="text-caption text-fg-muted mt-2">
                {t("ledgerCompare.registryDate", { date: evidence.registryDate })}
              </p>
            )}
          </TaskDetailStep>
          {ownerCheck && <li className="space-y-3">{ownerCheck}</li>}
          <TaskDetailStep
            number={2}
            title={t("ledgerCompare.tableTitle")}
            mode={t("identity.inApp")}
          >
            <div className="bg-surface rounded-lg p-3">
              <table className="text-label w-full table-fixed border-collapse">
                <caption className="sr-only">{t("ledgerCompare.tableTitle")}</caption>
                <thead>
                  <tr className="text-caption text-fg-muted border-line border-b">
                    <th scope="col" className="w-1/4 py-3 text-left">
                      {t("ledgerCompare.item")}
                    </th>
                    <th scope="col" className="px-2 py-3 text-left">
                      {t("ledgerCompare.contract")}
                    </th>
                    <th scope="col" className="px-2 py-3 text-left">
                      {t("ledgerCompare.official")}
                    </th>
                  </tr>
                </thead>
                <tbody>
                  {rows.map((row) => (
                    <tr
                      key={row.key}
                      className={cn(
                        "border-line border-b last:border-b-0",
                        ready && !row.matches && "text-amber",
                      )}
                    >
                      <th scope="row" className="py-3 text-left font-medium break-words">
                        {t(`ledgerCompare.row.${row.key}`)}
                      </th>
                      <td className="px-2 py-3 break-words">
                        {row.key === "owner"
                          ? t("ledgerCompare.identityResult")
                          : row.contract
                            ? `${row.contract}${row.key === "area" ? "㎡" : ""}`
                            : t("ledgerCompare.blank")}
                      </td>
                      <td className="px-2 py-3 break-words">
                        {!ready
                          ? t("ledgerCompare.unchecked")
                          : row.key === "owner"
                            ? t(`ledgerCompare.owner.${evidence.ownerMatch}`)
                            : row.official
                              ? `${row.official}${row.key === "area" ? "㎡" : ""}`
                              : t("ledgerCompare.unchecked")}
                        {ready && !row.matches && (
                          <span className="text-caption mt-1 block">
                            {t("checkResult.NEEDS_CHECK")}
                          </span>
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            {ready && !allMatch && (
              <p className="bg-amber-tint text-label text-amber mt-3 rounded-md p-3">
                {t("ledgerCompare.checkNote")}
              </p>
            )}
          </TaskDetailStep>
          <TaskDetailStep
            number={3}
            title={t("ledgerCompare.datesTitle")}
            mode={t("identity.manual")}
          >
            <p className="text-body text-fg-muted">{t("ledgerCompare.datesDesc")}</p>
            <label className="text-label mt-3 flex min-h-11 items-start gap-3 py-2">
              <input
                type="checkbox"
                checked={datesConfirmed}
                onChange={(event) => setDatesConfirmed(event.target.checked)}
                className="accent-lime mt-1 size-5 shrink-0"
              />
              {t("ledgerCompare.datesConfirmed")}
            </label>
          </TaskDetailStep>
          <TaskDetailStep
            number={4}
            title={t("ledgerCompare.violationTitle")}
            mode={t("identity.link")}
          >
            <a
              href={EXTERNAL_LINKS.gov24}
              target="_blank"
              rel="noopener noreferrer"
              className="bg-surface-2 text-label focus-visible:ring-lime flex min-h-12 items-center justify-between gap-2 rounded-md p-3 font-semibold focus-visible:ring-2"
            >
              {t("ledgerCompare.gov24")}
              <ExternalLink className="size-4 shrink-0" aria-label={t("link.open")} />
            </a>
            <p className="text-caption text-fg-muted mt-2">{t("registryNotice.notLegalAdvice")}</p>
          </TaskDetailStep>
        </ol>
      </div>
      <BottomCTA
        primary={{
          loading: saving,
          label: saving ? t("taskSave.saving") : t("taskStatus.DONE"),
          onClick: () => {
            if (completable && !saving) onDone?.();
          },
          disabled: saving || !completable || !onDone,
        }}
        secondary={{
          label: onSkip ? t("taskStatus.SKIPPED") : t("taskDetail.nextClauses"),
          onClick: onSkip ?? onNext,
          disabled: saving,
        }}
        note={t("registryNotice.checkOriginal")}
      />
    </>
  );
}
