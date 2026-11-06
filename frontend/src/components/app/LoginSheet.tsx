import { Dialog } from "radix-ui";
import { LoginSheetBody, type KakaoAction, type LoginNotice } from "@/features/auth/LoginSheetBody";
import type { EmailLinkSender } from "@/features/auth/emailModel";
/** 인증 방식 선택과 이메일 입력은 동일한 시트 안에서 전환한다. 닫으면 입력 상태를 폐기한다. */
export function LoginSheet({
  open,
  onOpenChange,
  emailSender,
  kakaoAction,
  notice,
}: {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  emailSender?: EmailLinkSender;
  kakaoAction?: KakaoAction;
  notice?: LoginNotice;
}) {
  return (
    <Dialog.Root open={open} onOpenChange={onOpenChange}>
      <Dialog.Portal>
        <Dialog.Overlay className="bg-ink/70 data-[state=open]:animate-in data-[state=open]:fade-in fixed inset-0 z-40" />
        <Dialog.Content className="bg-surface data-[state=open]:animate-in data-[state=open]:slide-in-from-bottom fixed inset-x-0 bottom-0 z-50 mx-auto flex max-h-dvh max-w-[480px] flex-col gap-6 overflow-y-auto rounded-t-xl px-6 pt-3 pb-[max(1.5rem,env(safe-area-inset-bottom))]">
          <span className="bg-line mx-auto h-2 w-18 shrink-0 rounded-full" aria-hidden />
          <LoginSheetBody
            key={notice ?? "default"}
            onClose={() => onOpenChange(false)}
            emailSender={emailSender}
            kakaoAction={kakaoAction}
            notice={notice}
          />
        </Dialog.Content>
      </Dialog.Portal>
    </Dialog.Root>
  );
}
