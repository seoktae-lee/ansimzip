import { useEffect, useId, useRef, useState } from "react";
import { useTranslation } from "react-i18next";
import { ActionButton } from "@/components/app/ActionButton";
import { validEmail, receiptDeadlines, remainingSeconds, type EmailLinkSender } from "./emailModel";
export function EmailLinkPanel({ sender }: { sender?: EmailLinkSender }) {
  const { t } = useTranslation();
  const id = useId();
  const [email, setEmail] = useState("");
  const [pending, setPending] = useState(false);
  const [error, setError] = useState<"format" | "send" | null>(null);
  const [receipt, setReceipt] = useState<{ expiresAt: number; retryAt: number } | null>(null);
  const [now, setNow] = useState(Date.now);
  const busy = useRef(false);
  const active = useRef(false);
  useEffect(() => {
    active.current = true;
    return () => {
      active.current = false;
    };
  }, []);
  useEffect(() => {
    if (!receipt) return;
    const timer = window.setInterval(() => setNow(Date.now()), 1000);
    return () => clearInterval(timer);
  }, [receipt]);
  const retrySeconds = receipt ? remainingSeconds(receipt.retryAt, now) : 0;
  const expiresSeconds = receipt ? remainingSeconds(receipt.expiresAt, now) : 0;
  async function send() {
    if (!sender || busy.current || retrySeconds > 0) return;
    if (!validEmail(email)) {
      setError("format");
      return;
    }
    busy.current = true;
    setPending(true);
    setError(null);
    try {
      const next = await sender(email.trim());
      const sentAt = Date.now();
      const deadlines = receiptDeadlines(next, sentAt);
      if (active.current) {
        setNow(sentAt);
        setReceipt(deadlines);
      }
    } catch {
      if (active.current) setError("send");
    } finally {
      busy.current = false;
      if (active.current) setPending(false);
    }
  }
  return (
    <form
      noValidate
      onSubmit={(event) => {
        event.preventDefault();
        void send();
      }}
      className="space-y-4"
    >
      <label htmlFor={id} className="text-label block font-semibold">
        {t("emailLogin.label")}
      </label>
      <input
        id={id}
        type="email"
        autoComplete="email"
        autoCapitalize="none"
        spellCheck={false}
        value={email}
        disabled={pending}
        onChange={(event) => {
          setEmail(event.target.value);
          setError(null);
          setReceipt(null);
        }}
        placeholder="me@example.com"
        aria-invalid={error === "format"}
        aria-describedby={`${id}-help${error ? ` ${id}-error` : ""}`}
        className="bg-surface-2 text-body focus-visible:ring-lime min-h-14 w-full min-w-0 rounded-md px-4 focus-visible:ring-2"
      />
      {error && (
        <p id={`${id}-error`} role="alert" className="text-label">
          {t(error === "format" ? "emailLogin.invalid" : "emailLogin.error")}
        </p>
      )}
      {receipt && (
        <div className="bg-surface-2 text-label space-y-2 rounded-lg p-4" role="status">
          <p className="break-all">{t("emailLogin.sent", { email: email.trim() })}</p>
          <p>
            {expiresSeconds > 0
              ? t("emailLogin.expires", { seconds: String(expiresSeconds) })
              : t("emailLogin.expired")}
          </p>
        </div>
      )}
      <ActionButton
        type="submit"
        disabled={!sender || !email.trim() || retrySeconds > 0}
        loading={pending}
      >
        {pending
          ? t("emailLogin.sending")
          : retrySeconds > 0
            ? t("emailLogin.wait", { seconds: String(retrySeconds) })
            : receipt
              ? t("emailLogin.resend")
              : t("emailLogin.send")}
      </ActionButton>
      <p id={`${id}-help`} className="text-caption text-fg-muted">
        {sender ? t("emailLogin.preview") : t("emailLogin.pending")}
      </p>
      <p className="text-caption text-fg-muted">{t("emailLogin.privacy")}</p>
    </form>
  );
}
