import { useState } from "react";
import { Dialog } from "radix-ui";
import { useQueryClient } from "@tanstack/react-query";
import { useTranslation } from "react-i18next";
import { useLocation } from "react-router";
import { devLogin, kakaoLoginUrl } from "@/lib/api/auth";
import { ActionButton } from "./ActionButton";
import { LogoIcon } from "./Logo";

/**
 * 로그인 바텀시트 (시안 3번). 401 AUTH_REQUIRED 가 오면 열린다 — api.ts → LoginSheetProvider.
 * 카카오 로그인은 페이지를 떠났다가 지금 경로로 돌아온다. 개발 모드에서는 dev-login 버튼이 같이 나온다.
 */
export function LoginSheet({
  open,
  onOpenChange,
}: {
  open: boolean;
  onOpenChange: (open: boolean) => void;
}) {
  const { t } = useTranslation();
  const location = useLocation();
  const queryClient = useQueryClient();
  const [pending, setPending] = useState(false);

  const handleDevLogin = async () => {
    setPending(true);
    try {
      await devLogin({ nickname: "개발자" });
      await queryClient.invalidateQueries();
      onOpenChange(false);
    } finally {
      setPending(false);
    }
  };

  return (
    <Dialog.Root open={open} onOpenChange={onOpenChange}>
      <Dialog.Portal>
        <Dialog.Overlay className="bg-ink/70 data-[state=open]:animate-in data-[state=open]:fade-in fixed inset-0 z-40" />
        <Dialog.Content className="bg-surface data-[state=open]:animate-in data-[state=open]:slide-in-from-bottom fixed inset-x-0 bottom-0 z-50 mx-auto flex max-w-[480px] flex-col gap-6 rounded-t-xl px-6 pt-3 pb-[max(1.5rem,env(safe-area-inset-bottom))]">
          <span className="bg-line mx-auto h-2 w-18 rounded-full" aria-hidden />
          <div className="flex flex-col items-start gap-4">
            <LogoIcon size={52} />
            <Dialog.Title className="font-display text-title text-fg">
              {t("auth.sheetTitle")}
            </Dialog.Title>
            <Dialog.Description className="text-body text-fg-muted">
              {t("auth.sheetDesc")}
            </Dialog.Description>
          </div>
          <div className="flex flex-col gap-3">
            <ActionButton
              variant="kakao"
              onClick={() =>
                window.location.assign(kakaoLoginUrl(location.pathname + location.search))
              }
            >
              {t("auth.kakao")}
            </ActionButton>
            {import.meta.env.DEV && (
              <ActionButton variant="outline" size="sub" loading={pending} onClick={handleDevLogin}>
                {t("auth.devLogin")}
              </ActionButton>
            )}
            <Dialog.Close asChild>
              <ActionButton variant="secondary" size="sub">
                {t("auth.later")}
              </ActionButton>
            </Dialog.Close>
            <p className="text-caption text-fg-dim text-center">{t("auth.note")}</p>
          </div>
        </Dialog.Content>
      </Dialog.Portal>
    </Dialog.Root>
  );
}
