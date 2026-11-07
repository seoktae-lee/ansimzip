import { useTranslation } from "react-i18next";
import { Link } from "react-router";
import { ActionButton } from "@/components/app/ActionButton";
import { FieldError } from "@/components/app/FieldError";
import { OwnerSessionNotice } from "./OwnerSessionNotice";
import { formatOwnerIssuedAt } from "./identityModel";
import { useOwnerNameCheck } from "./useOwnerNameCheck";

type Props = {
  check: ReturnType<typeof useOwnerNameCheck>;
  saving: boolean;
  label: string;
  privacy: string;
  matchedText: string;
  matchLimit: string;
  mismatchText?: string;
  id?: string;
  showBasis?: boolean;
  offerRegistryUpload?: boolean;
};

export function OwnerNameCheckForm({
  check,
  saving,
  label,
  privacy,
  matchedText,
  matchLimit,
  mismatchText,
  id = "identity-name",
  showBasis = false,
  offerRegistryUpload = false,
}: Props) {
  const { t, i18n } = useTranslation();
  const { result } = check;
  const noRegistry = result?.ownerNameMatch === "NO_REGISTRY";
  return (
    <div>
      <OwnerSessionNotice check={check} />
      {showBasis && result && !noRegistry && (
        <aside className="bg-surface mb-4 rounded-lg p-4">
          <p className="text-label font-semibold">
            {t("identity.basisId", { id: String(result.registryCheckId) })}
          </p>
          <p className="text-caption text-fg-muted mt-1">
            {result.issuedAt
              ? t("identity.issuedAt", {
                  date: formatOwnerIssuedAt(result.issuedAt, i18n.language),
                })
              : t("identity.issuedAtUnknown")}
          </p>
          <p className="text-caption text-fg-muted mt-2">{t("identity.basisCaution")}</p>
        </aside>
      )}
      <form onSubmit={check.submit} noValidate aria-busy={check.pending}>
        <label htmlFor={id} className="text-label block">
          {label}
        </label>
        <input
          id={id}
          type="text"
          value={check.name}
          autoComplete="off"
          autoCorrect="off"
          autoCapitalize="none"
          spellCheck={false}
          disabled={!check.loggedIn || saving || noRegistry || check.blocked}
          aria-invalid={!!check.fieldError}
          aria-describedby={`${id}-help ${id}-error`}
          onChange={(event) => check.changeName(event.target.value)}
          className="bg-surface-2 text-body focus-visible:ring-lime mt-2 min-h-14 w-full min-w-0 rounded-md px-3 py-2 focus-visible:ring-2 disabled:opacity-40"
        />
        <p id={`${id}-help`} className="text-caption text-fg-muted mt-2">
          {privacy}
        </p>
        <div id={`${id}-error`}>
          <FieldError reason={check.fieldError} />
        </div>
        <ActionButton
          type={check.loggedIn ? "submit" : "button"}
          variant="secondary"
          size="sub"
          className="mt-3"
          loading={check.pending}
          disabled={saving || noRegistry || check.blocked}
          onClick={check.loggedIn ? undefined : check.openLogin}
        >
          {check.pending
            ? t("identity.checking")
            : !check.loggedIn
              ? t("identity.loginToCheck")
              : check.failed
                ? t("identity.retryCheck")
                : t("identity.checkName")}
        </ActionButton>
        {check.failed && (
          <p role="alert" className="text-label mt-3">
            {t("identity.checkFailed")}
          </p>
        )}
        {check.pending && (
          <p role="status" className="text-label text-fg-muted mt-3">
            {t("identity.checking")}
          </p>
        )}
        {noRegistry && (
          <p role="status" className="text-label mt-3">
            {t("identity.noRegistryResult")}
          </p>
        )}
        {result?.ownerNameMatch === "MATCHED" && (
          <div role="status" className="bg-surface mt-4 rounded-lg p-4">
            <p className="text-label font-semibold">{matchedText}</p>
            <p className="text-caption text-fg-muted mt-2">{matchLimit}</p>
          </div>
        )}
        {result?.ownerNameMatch === "NOT_MATCHED" && mismatchText && (
          <div role="status" className="bg-amber-tint border-amber mt-4 rounded-lg border p-4">
            <h3 className="text-label text-amber font-semibold">{t("checkResult.NEEDS_CHECK")}</h3>
            <p className="text-body mt-2">{mismatchText}</p>
          </div>
        )}
      </form>
      {offerRegistryUpload && noRegistry && (
        <div className="border-lime mt-4 rounded-lg border p-4">
          <p className="text-caption text-lime font-semibold">{t("identity.first")}</p>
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
    </div>
  );
}
