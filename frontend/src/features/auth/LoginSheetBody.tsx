import { useEffect, useRef, useState } from "react";
import { Dialog } from "radix-ui";
import { useQueryClient } from "@tanstack/react-query";
import { useTranslation } from "react-i18next";
import { useLocation } from "react-router";
import { ChevronLeft } from "lucide-react";
import { devLogin, kakaoLoginUrl } from "@/lib/api/auth";
import { ActionButton } from "@/components/app/ActionButton";
import { LogoIcon } from "@/components/app/Logo";
import { EmailLinkPanel } from "./EmailLinkPanel";
import type { EmailLinkSender } from "./emailModel";
export type LoginNotice = "failed" | "cancelled" | "devFailed";
export type KakaoAction = () => Promise<"cancelled" | void>;
export function LoginSheetBody({
  onClose,
  emailSender,
  kakaoAction,
  notice: initialNotice,
}: {
  onClose: () => void;
  emailSender?: EmailLinkSender;
  kakaoAction?: KakaoAction;
  notice?: LoginNotice;
}) {
  const { t } = useTranslation();
  const location = useLocation();
  const client = useQueryClient();
  const [mode, setMode] = useState<"choices" | "email">("choices");
  const [pending, setPending] = useState<"kakao" | "dev" | null>(null);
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
  async function kakao() {
    if (busy.current) return;
    busy.current = true;
    setPending("kakao");
    setNotice(undefined);
    let navigating = !kakaoAction;
    try {
      if (kakaoAction) {
        const result = await kakaoAction();
        if (active.current && result === "cancelled") setNotice("cancelled");
      } else {
        const query = new URLSearchParams(location.search);
        query.delete("loginError");
        const redirect = location.pathname + (query.size ? `?${query}` : "");
        window.location.assign(kakaoLoginUrl(redirect));
      }
    } catch {
      navigating = false;
      if (active.current) setNotice("failed");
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
        {mode === "email" ? (
          <button
            type="button"
            onClick={() => {
              setMode("choices");
              setNotice(undefined);
            }}
            className="text-label focus-visible:ring-lime flex min-h-11 items-center gap-2 rounded-sm px-2 focus-visible:ring-2"
          >
            <ChevronLeft className="size-5" aria-hidden />
            {t("emailLogin.other")}
          </button>
        ) : (
          <LogoIcon size={52} />
        )}
        <Dialog.Title className="font-display text-title text-fg">
          {t(mode === "email" ? "emailLogin.title" : "auth.sheetTitle")}
        </Dialog.Title>
        <Dialog.Description className="text-body text-fg-muted">
          {t(mode === "email" ? "emailLogin.intro" : "auth.sheetDesc")}
        </Dialog.Description>
      </div>
      {notice && (
        <p role="alert" className="bg-surface-2 text-label rounded-md p-4">
          {t(`loginNotice.${notice}`)}
        </p>
      )}
      {mode === "email" ? (
        <EmailLinkPanel sender={emailSender} />
      ) : (
        <div className="flex flex-col gap-3">
          <ActionButton
            variant="kakao"
            loading={pending === "kakao"}
            disabled={pending !== null}
            onClick={() => void kakao()}
          >
            {t("auth.kakao")}
          </ActionButton>
          <ActionButton
            variant="secondary"
            className="border-fg-muted border"
            disabled={pending !== null}
            onClick={() => setMode("email")}
          >
            {t("emailLogin.title")}
          </ActionButton>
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
      )}
      <Dialog.Close asChild>
        <ActionButton variant="secondary" size="sub">
          {t("auth.later")}
        </ActionButton>
      </Dialog.Close>
      <p className="text-caption text-fg-dim">
        {t(mode === "email" ? "emailLogin.spam" : "auth.note")}
      </p>
    </>
  );
}
