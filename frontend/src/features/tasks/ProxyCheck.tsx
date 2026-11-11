import type { ReactNode } from "react";
import type { OwnerMatchResponse } from "@/types/api";
import { TaskCompletionNotice } from "./TaskCompletionNotice";
import { useState } from "react";
import { Check, ExternalLink } from "lucide-react";
import { useTranslation } from "react-i18next";
import { Link } from "react-router";
import { StepHeader } from "@/components/app/StepHeader";
import { BottomCTA } from "@/components/app/BottomCTA";
import { EXTERNAL_LINKS } from "@/constants/externalLinks";
import { cn } from "@/lib/utils";
import { TaskDetailStep } from "./TaskDetailStep";

export type ProxyVisitor = "LANDLORD" | "PROXY";
export type AccountNameResult = "MATCHED" | "NOT_MATCHED";

type Props = {
  saveFeedback?: ReactNode;
  saving?: boolean;
  registryName: string | null;
  comparison?: ReactNode;
  comparisonResult?: OwnerMatchResponse | null;
  onVisitorChange?: () => void;
  /** 실제 API 연결 전에는 개발 예시에서만 이름 비교 함수를 전달한다. */
  compareAccountName?: (name: string) => AccountNameResult;
  contract?: { deposit: string; term: string };
  initialVisitor?: ProxyVisitor;
  initialAccountName?: string;
  identityHref: string;
  onBack: () => void;
  onDone?: () => void;
  onSkip?: () => void;
  onNext?: () => void;
};

export function ProxyCheck({
  saveFeedback,
  saving = false,
  registryName,
  comparison,
  comparisonResult,
  onVisitorChange,
  compareAccountName,
  contract,
  initialVisitor = "PROXY",
  initialAccountName = "",
  identityHref,
  onBack,
  onDone,
  onSkip,
  onNext,
}: Props) {
  const { t } = useTranslation();
  const [visitor, setVisitor] = useState(initialVisitor);
  // 이름은 이 컴포넌트의 메모리에만 둔다. 경로·저장소·분석 이벤트에 넣지 않는다.
  const [accountName, setAccountName] = useState(initialAccountName);
  const canCompare = Boolean(registryName && compareAccountName);
  const result =
    comparison !== undefined
      ? comparisonResult?.ownerNameMatch
      : registryName && compareAccountName && accountName.trim()
        ? compareAccountName(accountName)
        : null;
  const landlordCame = visitor === "LANDLORD";

  return (
    <>
      <StepHeader position={{ phase: "DURING", order: 2, total: 5 }} onBack={onBack} />
      <div className="px-6 pt-4 pb-8">
        <h1 className="font-display text-title">{t("proxy.title")}</h1>
        <p className="text-body text-fg-muted mt-4">{t("proxy.intro")}</p>
        {comparison === undefined && (saveFeedback ?? (!onDone && <TaskCompletionNotice />))}
        <fieldset className="bg-surface mt-6 rounded-full p-1">
          <legend className="sr-only">{t("proxy.visitorQuestion")}</legend>
          <div className="grid grid-cols-2 gap-1">
            {(["LANDLORD", "PROXY"] as const).map((value) => (
              <button
                key={value}
                type="button"
                aria-pressed={visitor === value}
                onClick={() => {
                  if (visitor === value) return;
                  onVisitorChange?.();
                  setVisitor(value);
                  setAccountName("");
                }}
                className={cn(
                  "text-label focus-visible:ring-lime min-h-12 rounded-full px-3 py-2 font-semibold focus-visible:ring-2",
                  visitor === value ? "bg-lime text-ink" : "text-fg-muted",
                )}
              >
                {t(`proxy.visitor.${value}`)}
              </button>
            ))}
          </div>
        </fieldset>

        {landlordCame && (
          <div className="bg-surface mt-6 flex items-start gap-3 rounded-lg p-4">
            <Check className="text-lime mt-1 size-5 shrink-0" aria-hidden />
            <div>
              <h2 className="text-heading font-bold">{t("proxy.noDelegation")}</h2>
              <Link
                to={identityHref}
                className="text-label text-fg-muted focus-visible:ring-lime mt-1 inline-flex min-h-11 items-center rounded-sm underline underline-offset-4 focus-visible:ring-2"
              >
                {t("proxy.checkIdentity")}
              </Link>
            </div>
          </div>
        )}

        <ol className="mt-6 space-y-6">
          {!landlordCame && (
            <>
              <TaskDetailStep
                number={1}
                title={t("proxy.authorizationTitle")}
                mode={t("identity.manual")}
              >
                <p className="text-body text-fg-muted">{t("proxy.authorizationDesc")}</p>
              </TaskDetailStep>
              <TaskDetailStep number={2} title={t("proxy.sealTitle")} mode={t("identity.link")}>
                <p className="text-body text-fg-muted">{t("proxy.sealDesc")}</p>
                <a
                  href={EXTERNAL_LINKS.gov24}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="bg-surface-2 text-label focus-visible:ring-lime mt-3 flex min-h-12 items-center justify-between gap-2 rounded-md p-3 font-semibold focus-visible:ring-2"
                >
                  {t("proxy.openSeal")}
                  <ExternalLink className="size-4 shrink-0" aria-label={t("link.open")} />
                </a>
                <p className="text-caption text-fg-muted mt-2">{t("proxy.sealMenu")}</p>
              </TaskDetailStep>
              <TaskDetailStep number={3} title={t("proxy.phoneTitle")} mode={t("identity.inApp")}>
                <ul className="bg-surface text-body space-y-2 rounded-lg p-4">
                  <li>{t("proxy.phoneQuestion1")}</li>
                  <li>
                    {contract
                      ? t("proxy.phoneQuestion2", {
                          deposit: contract.deposit,
                          term: contract.term,
                        })
                      : t("proxy.phoneQuestion2Empty")}
                  </li>
                  <li>{t("proxy.phoneQuestion3")}</li>
                </ul>
              </TaskDetailStep>
            </>
          )}
          <TaskDetailStep
            number={landlordCame ? 1 : 4}
            title={landlordCame ? t("proxy.accountOnlyTitle") : t("proxy.accountTitle")}
            mode={t("identity.inApp")}
          >
            {landlordCame && (
              <p className="text-body text-fg-muted mb-4">{t("proxy.accountOnlyDesc")}</p>
            )}
            {comparison ?? (
              <>
                {!registryName && (
                  <div className="border-lime mb-4 rounded-lg border p-4">
                    <span className="text-caption text-lime font-semibold">
                      {t("identity.first")}
                    </span>
                    <h3 className="text-heading mt-2 font-bold">{t("identity.emptyTitle")}</h3>
                    <p className="text-label text-fg-muted mt-2">{t("proxy.emptyDesc")}</p>
                    <Link
                      to="/tasks/REGISTRY_BEFORE_CONTRACT"
                      className="bg-lime text-ink text-label focus-visible:ring-lime mt-4 flex min-h-11 items-center justify-center rounded-full px-3 text-center font-semibold focus-visible:ring-2"
                    >
                      {t("identity.openRegistry")}
                    </Link>
                  </div>
                )}
                <label htmlFor="proxy-account-name" className="text-label text-fg-muted block">
                  {t("proxy.accountLabel")}
                </label>
                <div className="mt-2 grid grid-cols-2 gap-2">
                  <input
                    id="proxy-account-name"
                    type="text"
                    value={accountName}
                    onChange={(event) => setAccountName(event.target.value)}
                    disabled={!canCompare}
                    autoComplete="off"
                    autoCorrect="off"
                    spellCheck={false}
                    maxLength={100}
                    placeholder={t("proxy.accountPlaceholder")}
                    aria-describedby="proxy-name-result proxy-name-privacy"
                    className="bg-surface-2 text-body focus-visible:ring-lime min-h-14 w-full min-w-0 rounded-md px-3 py-2 focus-visible:ring-2 disabled:opacity-40"
                  />
                  <div className="bg-surface-2 flex min-h-14 min-w-0 flex-col justify-center rounded-md px-3 py-2">
                    <span className="text-caption text-fg-muted">{t("proxy.registryOwner")}</span>
                    <span className="text-body mt-1 font-semibold break-words">
                      {registryName ?? t("proxy.notChecked")}
                    </span>
                  </div>
                </div>
                <div id="proxy-name-result" className="mt-3" role="status" aria-live="polite">
                  {result === "MATCHED" && (
                    <p className="text-label text-lime flex items-center gap-2">
                      <Check className="size-4 shrink-0" aria-hidden />
                      {t("proxy.matched")}
                    </p>
                  )}
                  {result === "NOT_MATCHED" && (
                    <div className="bg-amber-tint border-amber rounded-lg border p-4">
                      <h3 className="text-label text-amber font-semibold">
                        {t("checkResult.NEEDS_CHECK")}
                      </h3>
                      <p className="text-body mt-2">{t("proxy.notMatched")}</p>
                    </div>
                  )}
                </div>
                <p id="proxy-name-privacy" className="text-caption text-fg-muted mt-2">
                  {t("proxy.namePrivacy")}
                </p>
              </>
            )}
            {comparison !== undefined && saveFeedback}
            <p className="text-caption text-fg-muted mt-2">{t("registryNotice.checkOriginal")}</p>
          </TaskDetailStep>
        </ol>
      </div>
      <BottomCTA
        primary={{
          loading: saving,
          label: saving ? t("taskSave.saving") : t("taskStatus.DONE"),
          onClick: onDone,
          disabled: saving || result !== "MATCHED" || !onDone,
        }}
        secondary={
          onSkip
            ? { label: t("taskStatus.SKIPPED"), onClick: onSkip }
            : onNext
              ? { label: t("taskDetail.nextAgent"), onClick: onNext }
              : undefined
        }
        note={t("proxy.note")}
      />
    </>
  );
}
