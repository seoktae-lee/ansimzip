import type { ReactNode } from "react";
import type { OwnerMatchResponse } from "@/types/api";
import { formatOwnerIssuedAt } from "./identityModel";
import { TaskCompletionNotice } from "./TaskCompletionNotice";
import { useRef, useState } from "react";
import { Copy, ExternalLink } from "lucide-react";
import { useTranslation } from "react-i18next";
import { Link } from "react-router";
import { StepHeader } from "@/components/app/StepHeader";
import { BottomCTA } from "@/components/app/BottomCTA";
import { EXTERNAL_LINKS } from "@/constants/externalLinks";
import { cn } from "@/lib/utils";
import { TaskDetailStep } from "./TaskDetailStep";

/** 표시용 요약에는 실명·신분증 번호를 추가하지 않는다. 서버 대조는 별도 입력 영역을 쓴다. */
export type IdentityRegistrySummary = {
  displayName: string;
  ownerCount: number;
  sourceDate: string;
};

type Props = {
  saveFeedback?: ReactNode;
  saving?: boolean;
  registry: IdentityRegistrySummary | null;
  comparison?: ReactNode;
  comparisonResult?: OwnerMatchResponse | null;
  initialAnswer?: "same" | "different" | null;
  onBack: () => void;
  onDone?: () => void;
  onSkip?: () => void;
  onNext?: () => void;
  onProxy: () => void;
};

export function LandlordIdentity({
  saveFeedback,
  saving = false,
  registry,
  comparison,
  comparisonResult,
  initialAnswer = null,
  onBack,
  onDone,
  onSkip,
  onNext,
  onProxy,
}: Props) {
  const { t, i18n } = useTranslation();
  const [answer, setAnswer] = useState<"same" | "different" | null>(initialAnswer);
  const [copyState, setCopyState] = useState<"idle" | "copied" | "manual">("idle");
  const copyText = useRef<HTMLTextAreaElement>(null);
  const live = comparison !== undefined;
  const matched = live
    ? comparisonResult?.ownerNameMatch === "MATCHED"
    : !!registry && answer === "same";
  const mismatch = live
    ? comparisonResult?.ownerNameMatch === "NOT_MATCHED"
    : answer === "different";

  async function copyQuestion() {
    try {
      await navigator.clipboard.writeText(t("identity.question"));
      setCopyState("copied");
    } catch {
      // LAN HTTP 등 클립보드를 쓸 수 없는 환경에서는 직접 복사할 수 있게 한다.
      setCopyState("manual");
      copyText.current?.focus();
      copyText.current?.select();
    }
  }

  return (
    <>
      <StepHeader position={{ phase: "DURING", order: 1, total: 5 }} onBack={onBack} />
      <div className="px-6 pt-4 pb-8">
        <h1 className="font-display text-title">{t("identity.title")}</h1>
        <p className="text-body text-fg-muted mt-4">{t("identity.intro")}</p>
        {saveFeedback ?? (!onDone && <TaskCompletionNotice />)}
        <ol className="mt-6 space-y-6">
          <TaskDetailStep number={1} title={t("identity.ownerTitle")} mode={t("identity.inApp")}>
            {live && comparisonResult?.ownerNameMatch !== "NO_REGISTRY" ? (
              <div className="bg-surface rounded-lg p-4">
                <p className="text-label">{t("identity.basisHelp")}</p>
                {comparisonResult && (
                  <>
                    <p className="text-label mt-3 font-semibold">
                      {t("identity.basisId", { id: String(comparisonResult.registryCheckId) })}
                    </p>
                    <p className="text-caption text-fg-muted mt-1">
                      {comparisonResult.issuedAt
                        ? t("identity.issuedAt", {
                            date: formatOwnerIssuedAt(comparisonResult.issuedAt, i18n.language),
                          })
                        : t("identity.issuedAtUnknown")}
                    </p>
                    <p className="text-caption text-fg-muted mt-2">{t("identity.basisCaution")}</p>
                  </>
                )}
              </div>
            ) : registry ? (
              <div className="bg-surface rounded-lg p-4">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <p className="text-heading font-bold">
                    {t("identity.ownerSummary", {
                      name: registry.displayName,
                      count: registry.ownerCount,
                    })}
                  </p>
                  <span className="text-caption text-fg-muted">{t("identity.ownerSection")}</span>
                </div>
                <p className="text-caption text-fg-muted mt-1">
                  {t("identity.registrySource", { date: registry.sourceDate })}
                </p>
              </div>
            ) : (
              <div className="border-lime rounded-lg border p-4">
                <span className="text-caption text-lime font-semibold">{t("identity.first")}</span>
                <h3 className="text-heading mt-2 font-bold">{t("identity.emptyTitle")}</h3>
                <p className="text-label text-fg-muted mt-2">{t("identity.emptyDesc")}</p>
                <Link
                  to="/tasks/REGISTRY_BEFORE_CONTRACT"
                  className="bg-lime text-ink focus-visible:ring-lime text-label mt-4 flex min-h-11 items-center justify-center rounded-full px-3 text-center font-semibold focus-visible:ring-2"
                >
                  {t("identity.openRegistry")}
                </Link>
                <a
                  href={EXTERNAL_LINKS.iros}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="text-label focus-visible:ring-lime mt-2 flex min-h-11 items-center gap-1 rounded-sm focus-visible:ring-2"
                >
                  {t("identity.openIros")}
                  <ExternalLink className="size-4 shrink-0" aria-label={t("link.open")} />
                </a>
              </div>
            )}
            <p className="text-caption text-fg-muted mt-2">{t("registryNotice.checkOriginal")}</p>
          </TaskDetailStep>

          <TaskDetailStep number={2} title={t("identity.compareTitle")} mode={t("identity.manual")}>
            {comparison ?? (
              <fieldset disabled={!registry} className="disabled:opacity-50">
                <legend className="sr-only">{t("identity.compareTitle")}</legend>
                <p className="text-body text-fg-muted">
                  {registry ? t("identity.compareDesc") : t("identity.locked")}
                </p>
                <div className="mt-3 grid grid-cols-2 gap-3">
                  {(["same", "different"] as const).map((value) => (
                    <button
                      key={value}
                      type="button"
                      aria-pressed={answer === value}
                      onClick={() => {
                        setAnswer(value);
                        setCopyState("idle");
                      }}
                      className={cn(
                        "focus-visible:ring-lime min-h-12 rounded-lg border px-3 text-base font-semibold focus-visible:ring-2 disabled:cursor-not-allowed",
                        answer === value ? "border-lime" : "border-line",
                      )}
                    >
                      {t(`identity.${value}`)}
                    </button>
                  ))}
                </div>
              </fieldset>
            )}
            {mismatch && (
              <div className="bg-amber-tint border-amber mt-4 rounded-lg border p-4" role="status">
                <h3 className="text-label text-amber font-semibold">
                  {t("checkResult.NEEDS_CHECK")}
                </h3>
                <p className="text-body mt-2">{t("identity.mismatchDesc")}</p>
                <label
                  htmlFor="identity-question"
                  className="text-caption text-fg-muted mt-4 block"
                >
                  {t("identity.questionLabel")}
                </label>
                <textarea
                  id="identity-question"
                  ref={copyText}
                  readOnly
                  value={t("identity.question")}
                  rows={4}
                  className="text-label focus-visible:ring-lime mt-2 w-full resize-none rounded-sm bg-transparent p-2 focus-visible:ring-2"
                />
                <button
                  type="button"
                  onClick={copyQuestion}
                  className="bg-surface focus-visible:ring-lime text-label mt-3 flex min-h-11 w-full items-center justify-center gap-2 rounded-full px-3 font-semibold focus-visible:ring-2"
                >
                  <Copy className="size-4" aria-hidden />
                  {t("identity.copy")}
                </button>
                <p className="text-caption mt-2" aria-live="polite">
                  {copyState === "copied"
                    ? t("identity.copied")
                    : copyState === "manual"
                      ? t("identity.copyManual")
                      : null}
                </p>
              </div>
            )}
          </TaskDetailStep>

          <TaskDetailStep number={3} title={t("identity.verifyTitle")} mode={t("identity.link")}>
            <div className="grid grid-cols-3 gap-2">
              {(
                [
                  ["gov24", EXTERNAL_LINKS.identityGov24, "residentId"],
                  ["phone", "tel:1382", "residentId"],
                  ["efine", EXTERNAL_LINKS.efine, "driverId"],
                ] as const
              ).map(([key, href, description]) => (
                <a
                  key={key}
                  href={href}
                  target={key === "phone" ? undefined : "_blank"}
                  rel={key === "phone" ? undefined : "noopener noreferrer"}
                  className="bg-surface-2 focus-visible:ring-lime flex min-h-16 min-w-0 flex-col justify-center rounded-md px-2 py-3 focus-visible:ring-2"
                >
                  <span className="text-label inline-flex flex-wrap items-center gap-1 font-semibold">
                    {t(`identity.${key}`)}
                    {key !== "phone" && (
                      <ExternalLink className="size-3 shrink-0" aria-label={t("link.open")} />
                    )}
                  </span>
                  <span className="text-caption text-fg-muted mt-1">
                    {t(`identity.${description}`)}
                  </span>
                </a>
              ))}
            </div>
          </TaskDetailStep>

          <TaskDetailStep
            number={4}
            title={t("identity.multipleTitle")}
            mode={t("identity.manual")}
          >
            <p className="text-body text-fg-muted">{t("identity.multipleDesc")}</p>
          </TaskDetailStep>
        </ol>
      </div>
      <BottomCTA
        primary={{
          loading: saving,
          label: saving
            ? t("taskSave.saving")
            : mismatch
              ? t("identity.proxy")
              : t("taskStatus.DONE"),
          onClick: mismatch ? onProxy : onDone,
          disabled: saving || (!mismatch && (!matched || !onDone)),
        }}
        secondary={
          onSkip
            ? { label: t("taskStatus.SKIPPED"), onClick: onSkip }
            : !mismatch && onNext
              ? { label: t("taskDetail.nextProxy"), onClick: onNext }
              : undefined
        }
        note={t("identity.note")}
      />
    </>
  );
}
