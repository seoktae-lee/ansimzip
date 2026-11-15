import { useEffect, useId, useRef, useState } from "react";
import { ClipboardPaste, Lock } from "lucide-react";
import { useTranslation } from "react-i18next";
import { BottomCTA } from "@/components/app/BottomCTA";
import { ActionButton } from "@/components/app/ActionButton";
import { maskChatForReview } from "./chatMask";
import { MaskedChatReview } from "./MaskedChatReview";
import {
  chatInputIssue,
  MAX_CHAT_LENGTH,
  planChatPaste,
  type ChatPasteMode,
  type ChatPasteIssue,
} from "./pasteModel";
import { ChatPasteChoiceSheet } from "./ChatPasteChoiceSheet";
import type { ScheduleAccess } from "./ManualSchedule";

type Props = {
  live?: boolean;
  access: ScheduleAccess;
  onLogin: () => void;
  onRetry: () => void;
  /** 사용자 확인을 거친 가린 대화만 전달한다. 현재는 개발 예시 전용이다. */
  onPreviewCheck?: (maskedText: string) => Promise<void>;
};

export function SchedulePaste({ access, onLogin, onRetry, onPreviewCheck, live = false }: Props) {
  const { t } = useTranslation();
  const id = useId();
  const input = useRef<HTMLTextAreaElement>(null);
  const mounted = useRef(false);
  const busy = useRef(false);
  const [text, setText] = useState("");
  const latestText = useRef("");
  const currentAccess = useRef(access);
  currentAccess.current = access;
  const [pendingPaste, setPendingPaste] = useState<string | null>(null);
  const [pasteNotice, setPasteNotice] = useState<ChatPasteIssue>(null);
  const [pasting, setPasting] = useState(false);
  const [review, setReview] = useState<ReturnType<typeof maskChatForReview> | null>(null);
  const epoch = useRef(0);
  const [clipboardError, setClipboardError] = useState(false);

  // 권한 상태가 바뀐 렌더에서 후보를 폐기해, 다음 프레임에 이전 후보가 나타나지 않게 한다.
  if (access !== "member" && (pendingPaste !== null || pasting || pasteNotice !== null)) {
    epoch.current++;
    busy.current = false;
    setPasting(false);
    setPendingPaste(null);
    setPasteNotice(null);
  }

  const canEdit = access === "member" && !pasting && pendingPaste === null;
  const issue = chatInputIssue(text);
  useEffect(() => {
    mounted.current = true;
    // 외부 페이지에서 뒤로 돌아와도 브라우저 캐시에 원문을 남기지 않는다.
    const clearOnLeave = () => {
      epoch.current++;
      updateText("");
      setReview(null);
      setPendingPaste(null);
      setPasteNotice(null);
      setPasting(false);
      busy.current = false;

      if (input.current) input.current.value = "";
    };
    window.addEventListener("pagehide", clearOnLeave);
    const invalidateRequest = () => {
      epoch.current++;
    };
    return () => {
      mounted.current = false;
      invalidateRequest();
      window.removeEventListener("pagehide", clearOnLeave);
    };
  }, []);

  function updateText(value: string) {
    latestText.current = value;
    setText(value);
  }
  function focusInput() {
    if (mounted.current && currentAccess.current === "member") input.current?.focus();
  }

  function change(value: string) {
    if (!canEdit) return;
    updateText(value);
    setPasteNotice(null);

    setClipboardError(false);
  }
  async function paste() {
    if (access === "guest") {
      onLogin();
      return;
    }
    if (!canEdit || busy.current) return;
    busy.current = true;
    const requestEpoch = epoch.current;
    setPasting(true);
    setClipboardError(false);
    setPasteNotice(null);
    let choosing = false;
    try {
      if (!navigator.clipboard?.readText) throw new Error("Clipboard unavailable");
      const next = await navigator.clipboard.readText();
      if (mounted.current && requestEpoch === epoch.current && currentAccess.current === "member") {
        const candidate = planChatPaste(latestText.current, next, "replace");
        if (candidate.issue) setPasteNotice(candidate.issue);
        else if (latestText.current.length > 0) {
          choosing = true;
          setPendingPaste(next);
        } else updateText(candidate.text);
      }
    } catch {
      // LAN HTTP·권한 거절·지원하지 않는 브라우저는 기본 붙여넣기로 계속 입력한다.
      if (mounted.current && requestEpoch === epoch.current && currentAccess.current === "member")
        setClipboardError(true);
    } finally {
      if (mounted.current && requestEpoch === epoch.current) {
        busy.current = false;
        setPasting(false);
        if (!choosing) requestAnimationFrame(focusInput);
      }
    }
  }
  function choosePaste(mode: ChatPasteMode) {
    if (pendingPaste === null || currentAccess.current !== "member") return;
    const candidate = planChatPaste(latestText.current, pendingPaste, mode);
    if (candidate.issue) return;
    updateText(candidate.text);
    setPendingPaste(null);
    setPasteNotice(null);
  }
  function check() {
    if (!canEdit || issue) return;
    setReview(maskChatForReview(text));
    updateText("");
  }
  if (review)
    return (
      <MaskedChatReview
        live={live}
        initial={review}
        onBack={() => setReview(null)}
        onFind={onPreviewCheck}
      />
    );
  return (
    <>
      <section className="px-6 pt-2 pb-8" aria-labelledby={`${id}-title`}>
        <h1 id={`${id}-title`} className="font-display text-title">
          {t("schedulePaste.title")}
        </h1>
        <p className="text-body text-fg-muted mt-4">{t("schedulePaste.intro")}</p>
        {access === "loading" && (
          <p role="status" className="text-label mt-4">
            {t("schedulePaste.loading")}
          </p>
        )}
        {access === "error" && (
          <div role="alert" className="bg-surface mt-4 space-y-3 rounded-lg p-4">
            <p className="text-label">{t("schedulePaste.loadError")}</p>
            <ActionButton variant="secondary" size="sub" onClick={onRetry}>
              {t("schedulePaste.retryLoad")}
            </ActionButton>
          </div>
        )}
        <label htmlFor={`${id}-text`} className="sr-only">
          {t("schedulePaste.inputLabel")}
        </label>
        <div className="bg-surface border-line mt-6 rounded-lg border p-4">
          <textarea
            ref={input}
            id={`${id}-text`}
            rows={10}
            value={access === "member" ? text : ""}
            placeholder={t("schedulePaste.placeholder")}
            autoComplete="off"
            spellCheck={false}
            readOnly={access === "guest"}
            disabled={
              access === "loading" || access === "error" || pasting || pendingPaste !== null
            }
            onChange={(event) => change(event.target.value)}
            onFocus={access === "guest" ? onLogin : undefined}
            onPointerDown={
              access === "guest"
                ? (event) => {
                    event.preventDefault();
                    onLogin();
                  }
                : undefined
            }
            onPaste={
              access === "guest"
                ? (event) => {
                    event.preventDefault();
                    onLogin();
                  }
                : undefined
            }
            aria-invalid={issue === "tooLong"}
            aria-describedby={`${id}-count ${id}-privacy${issue === "tooLong" ? ` ${id}-error` : ""}`}
            className="text-body text-fg placeholder:text-fg-muted focus-visible:ring-lime min-h-60 w-full resize-y rounded-sm bg-transparent p-1 focus-visible:ring-2"
          />
          <div className="mt-3 flex flex-wrap items-center justify-between gap-2">
            <span id={`${id}-count`} className="text-caption text-fg-muted" aria-live="polite">
              {t("schedulePaste.count", {
                length: String(access === "member" ? text.length : 0),
                max: String(MAX_CHAT_LENGTH),
              })}
            </span>
            <button
              type="button"
              onClick={() => void paste()}
              disabled={
                access === "loading" || access === "error" || pasting || pendingPaste !== null
              }
              className="bg-surface-2 text-label focus-visible:ring-lime inline-flex min-h-11 items-center gap-2 rounded-full px-4 font-semibold focus-visible:ring-2 disabled:opacity-40"
            >
              <ClipboardPaste className="size-4" aria-hidden />
              {pasting ? t("schedulePaste.pasting") : t("schedulePaste.paste")}
            </button>
          </div>
        </div>
        {issue === "tooLong" && (
          <p id={`${id}-error`} role="alert" className="text-label mt-3">
            {t("schedulePaste.tooLong")}
          </p>
        )}
        {clipboardError && (
          <p role="status" className="text-label mt-3">
            {t("schedulePaste.clipboardHelp")}
          </p>
        )}
        {pasteNotice && (
          <p role="status" className="text-label mt-3">
            {t(
              pasteNotice === "empty"
                ? "schedulePaste.emptyClipboard"
                : "schedulePaste.clipboardTooLong",
            )}
          </p>
        )}
        <aside id={`${id}-privacy`} className="bg-surface-2 mt-4 space-y-2 rounded-lg p-4">
          <p className="text-label flex items-start gap-2 font-semibold">
            <Lock className="text-fg-muted mt-0.5 size-5 shrink-0" aria-hidden />
            {t("schedulePaste.privacyTitle")}
          </p>
          <p className="text-caption text-fg-muted">
            {t(live ? "schedulePaste.livePrivacyBody" : "schedulePaste.privacyBody")}
          </p>
        </aside>
      </section>
      <BottomCTA
        primary={{
          label: t("scheduleReview.prepare"),
          onClick: () => void check(),
          disabled: !canEdit || Boolean(issue),
        }}
        note={
          access === "guest"
            ? t("schedulePaste.loginNote")
            : live
              ? t("scheduleReview.liveNote")
              : onPreviewCheck
                ? t("schedulePaste.previewNote")
                : t("schedulePaste.pendingNote")
        }
      />
      {pendingPaste !== null && access === "member" && (
        <ChatPasteChoiceSheet
          current={text}
          incoming={pendingPaste}
          onChoose={choosePaste}
          onCancel={() => setPendingPaste(null)}
          onCloseFocus={focusInput}
        />
      )}
    </>
  );
}
