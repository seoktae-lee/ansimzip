import { useEffect, useRef, useState } from "react";
import { Dialog } from "radix-ui";
import { useQueryClient } from "@tanstack/react-query";
import { useTranslation } from "react-i18next";
import { useLocation } from "react-router";
import { LoaderCircle } from "lucide-react";
import { devLogin, kakaoLoginUrl, googleLoginUrl } from "@/lib/api/auth";
import { ActionButton } from "@/components/app/ActionButton";
import { LogoIcon } from "@/components/app/Logo";
import { isEmbeddedBrowser, loginReturnPath } from "./loginModel";
import { KakaoSymbol } from "./KakaoSymbol";
import "./google-button.css";
export type LoginNotice = "failed" | "googleFailed" | "cancelled" | "googleCancelled" | "devFailed";
export type KakaoAction = () => Promise<"cancelled" | void>;
export function LoginSheetBody({
  onClose,
  googleAction,
  embedded,
  kakaoAction,
  notice: initialNotice,
}: {
  onClose: () => void;
  googleAction?: KakaoAction;
  embedded?: boolean;
  kakaoAction?: KakaoAction;
  notice?: LoginNotice;
}) {
  const { t } = useTranslation();
  const location = useLocation();
  const client = useQueryClient();
  const [copyState, setCopyState] = useState<"copied" | "manual" | null>(null);
  const copyInput = useRef<HTMLInputElement>(null);
  const inApp = embedded ?? isEmbeddedBrowser(navigator.userAgent);
  const returnPath = loginReturnPath(location);
  const appUrl = window.location.origin + returnPath;
  const [pending, setPending] = useState<"kakao" | "google" | "dev" | null>(null);
  const [notice, setNotice] = useState(initialNotice);
  const busy = useRef(false);
  const active = useRef(false);
  useEffect(() => {
    active.current = true;
    const reset = () => {
      busy.current = false;
      setPending(null);
    };
    window.addEventListener("pageshow", reset);
    return () => {
      active.current = false;
      window.removeEventListener("pageshow", reset);
    };
  }, []);
  useEffect(() => {
    if (copyState === "manual") {
      copyInput.current?.focus();
      copyInput.current?.select();
    }
  }, [copyState]);
  async function copyAddress() {
    try {
      await navigator.clipboard.writeText(appUrl);
      if (active.current) setCopyState("copied");
    } catch {
      if (active.current) setCopyState("manual");
    }
  }
  async function oauth(provider: "kakao" | "google") {
    if (busy.current || (provider === "google" && inApp)) return;
    const action = provider === "kakao" ? kakaoAction : googleAction;
    busy.current = true;
    setPending(provider);
    setNotice(undefined);
    let navigating = !action;
    try {
      if (action) {
        const result = await action();
        if (active.current && result === "cancelled")
          setNotice(provider === "kakao" ? "cancelled" : "googleCancelled");
      } else {
        window.location.assign(
          provider === "kakao" ? kakaoLoginUrl(returnPath) : googleLoginUrl(returnPath),
        );
      }
    } catch {
      navigating = false;
      if (active.current) setNotice(provider === "kakao" ? "failed" : "googleFailed");
    } finally {
      if (!navigating) {
        busy.current = false;
        if (active.current) setPending(null);
      }
    }
  }
  async function dev() {
    if (busy.current) return;
    busy.current = true;
    setPending("dev");
    setNotice(undefined);
    try {
      await devLogin({ nickname: "개발자" });
      await client.invalidateQueries();
      if (active.current) onClose();
    } catch {
      if (active.current) setNotice("devFailed");
    } finally {
      busy.current = false;
      if (active.current) setPending(null);
    }
  }
  return (
    <>
      <div className="flex flex-col items-start gap-4">
        <LogoIcon size={52} />
        <Dialog.Title className="font-display text-title text-fg">
          {t("auth.sheetTitle")}
        </Dialog.Title>
        <Dialog.Description className="text-body text-fg-muted">
          {t("auth.sheetDesc")}
        </Dialog.Description>
      </div>
      {notice && (
        <p role="alert" className="bg-surface-2 text-label rounded-md p-4">
          {t(`loginNotice.${notice}`)}
        </p>
      )}
      <div className="flex flex-col gap-3">
        <ActionButton
          variant="kakao"
          loading={pending === "kakao"}
          disabled={pending !== null}
          onClick={() => void oauth("kakao")}
        >
          {pending !== "kakao" && <KakaoSymbol />}
          {t("auth.kakao")}
        </ActionButton>
        {inApp ? (
          <div className="bg-surface-2 space-y-3 rounded-lg p-4">
            <p className="text-body">{t("auth.externalBrowser")}</p>
            <ActionButton
              variant="secondary"
              size="sub"
              disabled={pending !== null}
              onClick={() => void copyAddress()}
            >
              {t("auth.copyAddress")}
            </ActionButton>
            {copyState && (
              <p role="status" className="text-label text-fg-muted">
                {t(copyState === "copied" ? "auth.addressCopied" : "auth.copyManually")}
              </p>
            )}
            {copyState === "manual" && (
              <input
                ref={copyInput}
                aria-label={t("auth.appAddress")}
                readOnly
                value={appUrl}
                onFocus={(event) => event.currentTarget.select()}
                className="text-label bg-surface min-h-11 w-full rounded-sm px-3"
              />
            )}
          </div>
        ) : (
          <button
            type="button"
            className="google-login-button focus-visible:ring-lime inline-flex h-14 w-full items-center justify-center gap-3 rounded-full px-3 outline-none focus-visible:ring-2 disabled:opacity-40"
            disabled={pending !== null}
            aria-busy={pending === "google" || undefined}
            onClick={() => void oauth("google")}
          >
            {pending === "google" ? (
              <LoaderCircle className="size-5 animate-spin" aria-hidden />
            ) : (
              <img src="/brand/google-g.png" width="20" height="20" alt="" />
            )}
            {t("auth.google")}
          </button>
        )}
        <p className="text-label text-fg-muted">{t("auth.googlePrivacy")}</p>
        {import.meta.env.DEV && (
          <ActionButton
            variant="outline"
            size="sub"
            loading={pending === "dev"}
            disabled={pending !== null}
            onClick={() => void dev()}
          >
            {t("auth.devLogin")}
          </ActionButton>
        )}
      </div>
      <Dialog.Close asChild>
        <ActionButton variant="secondary" size="sub">
          {t("auth.later")}
        </ActionButton>
      </Dialog.Close>
      <p className="text-caption text-fg-dim">{t("auth.note")}</p>
    </>
  );
}
