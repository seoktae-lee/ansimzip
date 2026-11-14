import { Link } from "react-router";
import { useTranslation } from "react-i18next";
import { ActionButton } from "@/components/app/ActionButton";
import { FieldError } from "@/components/app/FieldError";
import { OwnerSessionNotice } from "./OwnerSessionNotice";
import { formatOwnerIssuedAt } from "./identityModel";
import type { useOwnerNameCheck } from "./useOwnerNameCheck";

type Props = {
  check: ReturnType<typeof useOwnerNameCheck>;
  saving: boolean;
  sameHouse: boolean;
  onConfirm: (value: boolean) => void;
};
export function LedgerOwnerCheck({ check, saving, sameHouse, onConfirm }: Props) {
  const { t, i18n } = useTranslation();
  const result = check.result;
  const noRegistry = result?.ownerNameMatch === "NO_REGISTRY";
  return (
    <section aria-labelledby="ledger-owner-title" className="bg-surface rounded-lg p-4">
      <OwnerSessionNotice check={check} />
      <p className="text-label text-fg-muted">{t("ledgerCompare.sources")}</p>
      <form onSubmit={check.submit} noValidate aria-busy={check.pending} className="mt-4">
        <label id="ledger-owner-title" htmlFor="ledger-owner-name" className="text-label block">
          {t("ledgerCompare.ownerLabel")}
        </label>
        <input
          id="ledger-owner-name"
          type="text"
          value={check.name}
          autoComplete="off"
          autoCorrect="off"
          autoCapitalize="none"
          spellCheck={false}
          disabled={!check.loggedIn || saving || noRegistry || check.blocked}
          aria-invalid={!!check.fieldError}
          aria-describedby="ledger-owner-help ledger-owner-error"
          onChange={(event) => check.changeName(event.target.value)}
          className="bg-surface-2 text-body focus-visible:ring-lime mt-2 min-h-14 w-full min-w-0 rounded-md px-3 py-2 focus-visible:ring-2 disabled:opacity-40"
        />
        <p id="ledger-owner-help" className="text-caption text-fg-muted mt-2">
          {t("ledgerCompare.ownerPrivacy")}
        </p>
        <div id="ledger-owner-error">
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
          {t(
            `ledgerCompare.${!check.loggedIn ? "ownerLogin" : check.pending ? "ownerChecking" : check.failed ? "ownerRetry" : "ownerCheck"}`,
          )}
        </ActionButton>
        {check.pending && (
          <p role="status" className="text-label mt-3">
            {t("ledgerCompare.ownerChecking")}
          </p>
        )}
        {check.failed && (
          <p role="alert" className="text-label mt-3">
            {t("ledgerCompare.ownerFailed")}
          </p>
        )}
      </form>
      {noRegistry && (
        <div className="mt-4">
          <p role="status" className="text-label">
            {t("ledgerCompare.noRegistry")}
          </p>
          <Link
            to="/tasks/REGISTRY_BEFORE_CONTRACT"
            className="text-label text-lime focus-visible:ring-lime mt-2 inline-flex min-h-11 items-center rounded-sm underline focus-visible:ring-2"
          >
            {t("identity.openRegistry")}
          </Link>
        </div>
      )}
      {result && !noRegistry && (
        <div role="status" className="mt-4 space-y-2">
          <p className="text-label font-semibold">
            {t("ledgerCompare.ownerBasis", { id: String(result.registryCheckId) })}
          </p>
          <p className="text-caption text-fg-muted">
            {result.issuedAt
              ? t("ledgerCompare.ownerTime", {
                  time: formatOwnerIssuedAt(result.issuedAt, i18n.language),
                })
              : t("ledgerCompare.ownerTimeUnknown")}
          </p>
          <p className="text-label">{t(`ledgerCompare.owner.${result.ownerNameMatch}`)}</p>
          <p className="text-caption text-fg-muted">{t("ledgerCompare.ownerCaution")}</p>
          {result.ownerNameMatch === "MATCHED" && (
            <label className="text-label flex min-h-11 items-start gap-3 py-2">
              <input
                type="checkbox"
                checked={sameHouse}
                disabled={saving || check.blocked}
                onChange={(event) => onConfirm(event.target.checked)}
                className="accent-lime mt-1 size-5 shrink-0"
              />
              {t("ledgerCompare.ownerSameHouse")}
            </label>
          )}
        </div>
      )}
    </section>
  );
}
