import { Dialog } from "radix-ui";
import { LoginSheetBody, type KakaoAction, type LoginNotice } from "@/features/auth/LoginSheetBody";
/** 로그인 수단은 같은 시트에서 고르고 OAuth 후에는 하던 화면으로 돌아온다. */
export function LoginSheet({
  open,
  onOpenChange,
  googleAction,
  embedded,
  kakaoAction,
  notice,
}: {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  googleAction?: KakaoAction;
  embedded?: boolean;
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
            googleAction={googleAction}
            embedded={embedded}
            kakaoAction={kakaoAction}
            notice={notice}
          />
        </Dialog.Content>
      </Dialog.Portal>
    </Dialog.Root>
  );
}
