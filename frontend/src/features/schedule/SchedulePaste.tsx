import { useEffect, useId, useRef, useState } from "react";
import { ClipboardPaste, Lock } from "lucide-react";
import { useTranslation } from "react-i18next";
import { BottomCTA } from "@/components/app/BottomCTA";
import { ActionButton } from "@/components/app/ActionButton";
import { chatInputIssue, MAX_CHAT_LENGTH } from "./pasteModel";
import type { ScheduleAccess } from "./ManualSchedule";

type Props = {
  access: ScheduleAccess;
  onLogin: () => void;
  onRetry: () => void;
  /** 입력 검증 예시만 실행한다. 원문을 밖으로 전달하는 콜백은 아직 제공하지 않는다. */
  onPreviewCheck?: () => Promise<void>;
};

export function SchedulePaste({ access, onLogin, onRetry, onPreviewCheck }: Props) {
  const { t } = useTranslation();
  const id = useId();
  const input = useRef<HTMLTextAreaElement>(null);
  const mounted = useRef(false);
  const busy = useRef(false);
  const [text, setText] = useState("");
  const [pasting, setPasting] = useState(false);
  const [checking, setChecking] = useState(false);
  const [clipboardError, setClipboardError] = useState(false);
  const [checkError, setCheckError] = useState(false);
  const [checked, setChecked] = useState(false);
  const canEdit = access === "member" && !pasting && !checking;
  const issue = chatInputIssue(text);
  useEffect(() => {
    mounted.current = true;
    // 외부 페이지에서 뒤로 돌아와도 브라우저 캐시에 원문을 남기지 않는다.
    const clearOnLeave = () => {
      setText("");
      setChecked(false);
      if (input.current) input.current.value = "";
    };
    window.addEventListener("pagehide", clearOnLeave);
    return () => {
      mounted.current = false;
      window.removeEventListener("pagehide", clearOnLeave);
    };
  }, []);

  function change(value: string) {
    if (!canEdit) return;
    setText(value);
    setChecked(false);
    setCheckError(false);
    setClipboardError(false);
  }
  async function paste() {
    if (access === "guest") {
      onLogin();
      return;
    }
    if (!canEdit || busy.current) return;
    busy.current = true;
    setPasting(true);
    setClipboardError(false);
    try {
      if (!navigator.clipboard?.readText) throw new Error("Clipboard unavailable");
      const next = await navigator.clipboard.readText();
      if (mounted.current) {
        setText(next);
        setChecked(false);
        setCheckError(false);
      }
    } catch {
      // LAN HTTP·권한 거절·지원하지 않는 브라우저는 기본 붙여넣기로 계속 입력한다.
      if (mounted.current) setClipboardError(true);
    } finally {
      busy.current = false;
      if (mounted.current) {
        setPasting(false);
        requestAnimationFrame(() => input.current?.focus());
      }
    }
  }
  async function check() {
    if (!canEdit || issue || !onPreviewCheck || busy.current) return;
    busy.current = true;
    setChecking(true);
    setChecked(false);
    setCheckError(false);
    try {
      await onPreviewCheck();
      if (mounted.current) setChecked(true);
    } catch {
      if (mounted.current) setCheckError(true);
    } finally {
      busy.current = false;
      if (mounted.current) setChecking(false);
    }
  }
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
            disabled={access === "loading" || access === "error" || pasting || checking}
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
              disabled={access === "loading" || access === "error" || pasting || checking}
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
        <aside id={`${id}-privacy`} className="bg-surface-2 mt-4 space-y-2 rounded-lg p-4">
          <p className="text-label flex items-start gap-2 font-semibold">
            <Lock className="text-fg-muted mt-0.5 size-5 shrink-0" aria-hidden />
            {t("schedulePaste.privacyTitle")}
          </p>
          <p className="text-caption text-fg-muted">{t("schedulePaste.privacyBody")}</p>
        </aside>
        {checkError && (
          <p role="alert" className="text-label bg-surface mt-4 rounded-md p-4">
            {t("schedulePaste.checkError")}
          </p>
        )}
        {checked && (
          <p role="status" className="text-label bg-surface mt-4 rounded-md p-4">
            {t("schedulePaste.checked")}
          </p>
        )}
      </section>
      <BottomCTA
        primary={{
          label: checkError ? t("schedulePaste.retryCheck") : t("schedulePaste.find"),
          onClick: () => void check(),
          loading: checking,
          disabled: !canEdit || Boolean(issue) || !onPreviewCheck,
        }}
        note={
          access === "guest"
            ? t("schedulePaste.loginNote")
            : onPreviewCheck
              ? t("schedulePaste.previewNote")
              : t("schedulePaste.pendingNote")
        }
      />
    </>
  );
}
