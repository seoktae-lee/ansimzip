import type { ReactNode } from "react";
import { useNavigate } from "react-router";
import { useTranslation } from "react-i18next";
import { ActionButton } from "@/components/app/ActionButton";
import { FieldError } from "@/components/app/FieldError";
import { LandlordIdentity } from "./LandlordIdentity";
import { useOwnerNameCheck } from "./useOwnerNameCheck";
import { OwnerSessionNotice } from "./OwnerSessionNotice";

type Props = { saving: boolean; saveFeedback: ReactNode; onDone: () => void; onSkip: () => void };

export function LandlordIdentityCheck(completion: Props) {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const check = useOwnerNameCheck(completion.saving);
  const { name, result, pending, failed, fieldError } = check;

  const comparison = (
    <>
      <OwnerSessionNotice check={check} />
      <form onSubmit={check.submit} noValidate aria-busy={pending}>
        <label htmlFor="identity-name" className="text-label block">
          {t("identity.nameLabel")}
        </label>
        <input
          id="identity-name"
          type="text"
          value={name}
          autoComplete="off"
          autoCorrect="off"
          autoCapitalize="none"
          spellCheck={false}
          disabled={
            !check.loggedIn ||
            completion.saving ||
            check.blocked ||
            result?.ownerNameMatch === "NO_REGISTRY"
          }
          aria-invalid={!!fieldError}
          aria-describedby="identity-name-help identity-name-error"
          onChange={(event) => check.changeName(event.target.value)}
          className="bg-surface-2 text-body focus-visible:ring-lime mt-2 min-h-14 w-full min-w-0 rounded-md px-3 py-2 focus-visible:ring-2 disabled:opacity-40"
        />
        <p id="identity-name-help" className="text-caption text-fg-muted mt-2">
          {t("identity.namePrivacy")}
        </p>
        <div id="identity-name-error">
          <FieldError reason={fieldError} />
        </div>
        <ActionButton
          type={check.loggedIn ? "submit" : "button"}
          variant="secondary"
          size="sub"
          className="mt-3"
          loading={pending}
          disabled={completion.saving || check.blocked || result?.ownerNameMatch === "NO_REGISTRY"}
          onClick={check.loggedIn ? undefined : check.openLogin}
        >
          {pending
            ? t("identity.checking")
            : !check.loggedIn
              ? t("identity.loginToCheck")
              : failed
                ? t("identity.retryCheck")
                : t("identity.checkName")}
        </ActionButton>
        {failed && (
          <p role="alert" className="text-label mt-3">
            {t("identity.checkFailed")}
          </p>
        )}
        {pending && (
          <p role="status" className="text-label text-fg-muted mt-3">
            {t("identity.checking")}
          </p>
        )}
        {result?.ownerNameMatch === "NO_REGISTRY" && (
          <p role="status" className="text-label mt-3">
            {t("identity.noRegistryResult")}
          </p>
        )}
        {result?.ownerNameMatch === "MATCHED" && (
          <div role="status" className="bg-surface mt-4 rounded-lg p-4">
            <p className="text-label font-semibold">{t("identity.nameMatched")}</p>
            <p className="text-caption text-fg-muted mt-2">{t("identity.matchLimit")}</p>
          </div>
        )}
      </form>
    </>
  );
  return (
    <LandlordIdentity
      {...completion}
      registry={null}
      comparison={comparison}
      comparisonResult={result}
      onBack={() => navigate("/timeline?phase=DURING")}
      onProxy={() => navigate("/tasks/PROXY_CHECK")}
      onDone={
        result?.ownerNameMatch === "MATCHED" && !pending && !check.blocked
          ? () => {
              if (check.canComplete()) completion.onDone();
            }
          : undefined
      }
    />
  );
}
