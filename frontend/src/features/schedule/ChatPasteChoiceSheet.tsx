import { useRef } from "react";
import { Dialog } from "radix-ui";
import { useTranslation } from "react-i18next";
import { ActionButton } from "@/components/app/ActionButton";
import { MAX_CHAT_LENGTH, planChatPaste, type ChatPasteMode } from "./pasteModel";

type Props = {
  current: string;
  incoming: string;
  onChoose: (mode: ChatPasteMode) => void;
  onCancel: () => void;
  onCloseFocus: () => void;
};

/** 선택을 취소하거나 닫으면 클립보드 후보를 버리고 원래 입력으로 돌아간다. */
export function ChatPasteChoiceSheet({
  current,
  incoming,
  onChoose,
  onCancel,
  onCloseFocus,
}: Props) {
  const { t } = useTranslation();
  const cancel = useRef<HTMLButtonElement>(null);
  const append = planChatPaste(current, incoming, "append");
  const replace = planChatPaste(current, incoming, "replace");
  return (
    <Dialog.Root
      open
      onOpenChange={(open) => {
        if (!open) onCancel();
      }}
    >
      <Dialog.Portal>
        <Dialog.Overlay className="bg-ink/70 fixed inset-0 z-40" />
        <Dialog.Content
          className="bg-surface fixed inset-x-0 bottom-0 z-50 mx-auto flex max-h-dvh max-w-[480px] flex-col gap-5 overflow-y-auto rounded-t-xl px-6 pt-3 pb-[max(1.5rem,env(safe-area-inset-bottom))]"
          onOpenAutoFocus={(event) => {
            event.preventDefault();
            cancel.current?.focus();
          }}
          onCloseAutoFocus={(event) => {
            event.preventDefault();
            onCloseFocus();
          }}
        >
          <span className="bg-line mx-auto h-2 w-18 shrink-0 rounded-full" aria-hidden />
          <Dialog.Title className="font-display text-title">
            {t("schedulePaste.choiceTitle")}
          </Dialog.Title>
          <Dialog.Description className="text-body text-fg-muted">
            {t("schedulePaste.choiceDescription")}
          </Dialog.Description>
          <div className="flex flex-col gap-3">
            <ActionButton
              disabled={Boolean(append.issue)}
              onClick={() => onChoose("append")}
              className="h-auto min-h-14 flex-col gap-1 py-3"
            >
              <span>{t("schedulePaste.append")}</span>
              <span className="text-caption font-normal">
                {t("schedulePaste.afterPasteCount", {
                  length: String(append.length),
                  max: String(MAX_CHAT_LENGTH),
                })}
              </span>
            </ActionButton>
            {append.issue === "tooLong" && (
              <p role="status" className="text-label text-fg-muted">
                {t("schedulePaste.appendTooLong")}
              </p>
            )}
            <ActionButton
              variant="outline"
              disabled={Boolean(replace.issue)}
              onClick={() => onChoose("replace")}
              className="h-auto min-h-14 flex-col gap-1 py-3"
            >
              <span>{t("schedulePaste.replace")}</span>
              <span className="text-caption font-normal">
                {t("schedulePaste.afterPasteCount", {
                  length: String(replace.length),
                  max: String(MAX_CHAT_LENGTH),
                })}
              </span>
            </ActionButton>
          </div>
          <Dialog.Close asChild>
            <ActionButton ref={cancel} variant="secondary" size="sub">
              {t("schedulePaste.cancelPaste")}
            </ActionButton>
          </Dialog.Close>
        </Dialog.Content>
      </Dialog.Portal>
    </Dialog.Root>
  );
}
