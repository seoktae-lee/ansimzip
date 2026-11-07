import { useEffect, useRef, useState, type FormEvent, type ReactNode } from "react";
import { useQueryClient } from "@tanstack/react-query";
import { useNavigate } from "react-router";
import { useTranslation } from "react-i18next";
import { api, isApiError } from "@/lib/api";
import { meQueryKey, useMe } from "@/lib/api/auth";
import { postOwnerMatch } from "@/lib/api/registry";
import { useLoginSheet } from "@/lib/loginSheet";
import { ActionButton } from "@/components/app/ActionButton";
import { FieldError } from "@/components/app/FieldError";
import type { FieldErrorReason, MeResponse, OwnerMatchResponse } from "@/types/api";
import { LandlordIdentity } from "./LandlordIdentity";
import { checkOwnerName, ownerNameError, OwnerSessionChanged } from "./identityModel";

type Props = { saving: boolean; saveFeedback: ReactNode; onDone: () => void; onSkip: () => void };

export function LandlordIdentityCheck(completion: Props) {
  const { t } = useTranslation();
  const me = useMe();
  const client = useQueryClient();
  const login = useLoginSheet();
  const navigate = useNavigate();
  const [name, setName] = useState("");
  const [result, setResult] = useState<OwnerMatchResponse | null>(null);
  const [pending, setPending] = useState(false);
  const [failed, setFailed] = useState(false);
  const [fieldError, setFieldError] = useState<FieldErrorReason>();
  const current = useRef<AbortController | null>(null);
  const mounted = useRef(false);

  useEffect(() => {
    mounted.current = true;
    function onFocus() {
      current.current?.abort();
      current.current = null;
      setResult(null);
      setPending(false);
      setFailed(false);
    }
    window.addEventListener("focus", onFocus);
    return () => {
      mounted.current = false;
      current.current?.abort();
      current.current = null;
      window.removeEventListener("focus", onFocus);
    };
  }, []);

  async function submit(event: FormEvent) {
    event.preventDefault();
    if (current.current || completion.saving) return;
    const invalid = ownerNameError(name);
    setFieldError(invalid);
    if (invalid) return;
    if (!me.data) {
      login.open();
      return;
    }
    const owner = me.data.id;
    const controller = new AbortController();
    current.current = controller;
    setPending(true);
    setResult(null);
    setFailed(false);
    const timer = setTimeout(() => controller.abort(new Error("Owner check timed out")), 15000);
    try {
      const value = await checkOwnerName(
        name,
        owner,
        {
          session: async (signal) => {
            try {
              return await api<MeResponse>("/me", { signal, silentAuth: true, cache: "no-store" });
            } catch (error) {
              if (isApiError(error, "AUTH_REQUIRED")) return null;
              throw error;
            }
          },
          match: postOwnerMatch,
        },
        controller.signal,
      );
      if (
        mounted.current &&
        current.current === controller &&
        client.getQueryData<MeResponse | null>(meQueryKey)?.id === owner
      )
        setResult(value);
    } catch (error) {
      if (!mounted.current || current.current !== controller) return;
      if (error instanceof OwnerSessionChanged) {
        setName("");
        client.setQueryData(meQueryKey, error.current);
        if (!error.current) login.open();
      } else if (isApiError(error, "AUTH_REQUIRED")) {
        setName("");
        client.setQueryData(meQueryKey, null);
        login.open();
      } else if (isApiError(error, "VALIDATION_FAILED") && error.fieldError("name")) {
        setFieldError(error.fieldError("name"));
      } else setFailed(true);
    } finally {
      clearTimeout(timer);
      if (mounted.current && current.current === controller) {
        current.current = null;
        setPending(false);
      }
    }
  }

  const comparison = (
    <form onSubmit={submit} noValidate aria-busy={pending}>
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
        disabled={!me.data || completion.saving || result?.ownerNameMatch === "NO_REGISTRY"}
        aria-invalid={!!fieldError}
        aria-describedby="identity-name-help identity-name-error"
        onChange={(event) => {
          current.current?.abort();
          current.current = null;
          setName(event.target.value);
          setResult(null);
          setPending(false);
          setFailed(false);
          setFieldError(undefined);
        }}
        className="bg-surface-2 text-body focus-visible:ring-lime mt-2 min-h-14 w-full min-w-0 rounded-md px-3 py-2 focus-visible:ring-2 disabled:opacity-40"
      />
      <p id="identity-name-help" className="text-caption text-fg-muted mt-2">
        {t("identity.namePrivacy")}
      </p>
      <div id="identity-name-error">
        <FieldError reason={fieldError} />
      </div>
      <ActionButton
        type={me.data ? "submit" : "button"}
        variant="secondary"
        size="sub"
        className="mt-3"
        loading={pending}
        disabled={completion.saving || result?.ownerNameMatch === "NO_REGISTRY"}
        onClick={me.data ? undefined : () => login.open()}
      >
        {pending
          ? t("identity.checking")
          : !me.data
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
  );
  return (
    <LandlordIdentity
      {...completion}
      registry={null}
      comparison={comparison}
      comparisonResult={result}
      onBack={() => navigate("/timeline?phase=DURING")}
      onProxy={() => navigate("/tasks/PROXY_CHECK")}
      onDone={result?.ownerNameMatch === "MATCHED" && !pending ? completion.onDone : undefined}
    />
  );
}
