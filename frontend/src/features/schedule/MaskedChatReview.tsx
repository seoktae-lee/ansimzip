import { useEffect, useId, useRef, useState } from "react";
import { useTranslation } from "react-i18next";
import { Lock } from "lucide-react";
import { BottomCTA } from "@/components/app/BottomCTA";
import { chatInputIssue, MAX_CHAT_LENGTH } from "./pasteModel";
type Props = {
  live?: boolean;
  initial: { text: string; count: number };
  onBack: () => void;
  onFind?: (maskedText: string) => Promise<void>;
};
export function MaskedChatReview({ initial, onBack, onFind, live = false }: Props) {
  const { t } = useTranslation();
  const id = useId();
  const [text, setText] = useState(initial.text);
  const [approved, setApproved] = useState(false);
  const [pending, setPending] = useState(false);
  const [error, setError] = useState(false);
  const busy = useRef(false);
  const active = useRef(false);
  const field = useRef<HTMLTextAreaElement>(null);
  useEffect(() => {
    active.current = true;
    const clear = () => {
      setText("");
      setApproved(false);
      if (field.current) field.current.value = "";
    };
    window.addEventListener("pagehide", clear);
    return () => {
      active.current = false;
      window.removeEventListener("pagehide", clear);
    };
  }, []);
  const issue = chatInputIssue(text);
  async function find() {
    if (!approved || issue || !onFind || busy.current) return;
    busy.current = true;
    setPending(true);
    setError(false);
    try {
      await onFind(text);
    } catch {
      if (active.current) setError(true);
    } finally {
      busy.current = false;
      if (active.current) setPending(false);
    }
  }
  return (
    <>
      <section className="space-y-4 px-6 pt-2 pb-8">
        <h1 className="font-display text-title">{t("scheduleReview.title")}</h1>
        <p className="text-body text-fg-muted">{t("scheduleReview.intro")}</p>
        <p className="text-label">
          {t("scheduleReview.maskedCount", { total: String(initial.count) })}
        </p>
        <label htmlFor={id} className="text-label block font-semibold">
          {t("scheduleReview.field")}
        </label>
        <textarea
          ref={field}
          id={id}
          value={text}
          rows={10}
          disabled={pending}
          autoComplete="off"
          spellCheck={false}
          onChange={(event) => {
            setText(event.target.value);
            setApproved(false);
            setError(false);
          }}
          aria-invalid={Boolean(issue)}
          aria-describedby={`${id}-help ${id}-count`}
          className="bg-surface text-body focus-visible:ring-lime min-h-60 w-full resize-y rounded-lg p-4 focus-visible:ring-2"
        />
        <p id={`${id}-count`} className="text-caption text-fg-muted" aria-live="polite">
          {text.length} / {MAX_CHAT_LENGTH}
          {t("scheduleReview.characters")}
        </p>
        {issue && (
          <p role="alert" className="text-label">
            {t(issue === "tooLong" ? "schedulePaste.tooLong" : "scheduleReview.required")}
          </p>
        )}
        <aside id={`${id}-help`} className="bg-surface-2 space-y-2 rounded-lg p-4">
          <p className="text-label flex items-start gap-2 font-semibold">
            <Lock className="size-5 shrink-0" aria-hidden />
            {t("scheduleReview.notice")}
          </p>
          <p className="text-caption text-fg-muted">{t("scheduleReview.privacy")}</p>
        </aside>
        <label className="text-label focus-within:ring-lime flex min-h-11 items-start gap-3 rounded-md py-3 focus-within:ring-2">
          <input
            type="checkbox"
            checked={approved}
            disabled={pending || Boolean(issue)}
            onChange={(event) => setApproved(event.target.checked)}
            className="accent-lime mt-0.5 size-5 shrink-0"
          />
          {t("scheduleReview.approve")}
        </label>
        {pending && live && (
          <p role="status" className="text-label">
            {t("scheduleReview.livePending")}
          </p>
        )}
        {error && (
          <p role="alert" className="text-label">
            {t(live ? "scheduleReview.liveError" : "scheduleReview.error")}
          </p>
        )}
      </section>
      <BottomCTA
        primary={{
          label: t("schedulePaste.find"),
          onClick: () => void find(),
          disabled: !approved || Boolean(issue) || !onFind,
          loading: pending,
        }}
        secondary={{ label: t("scheduleReview.restart"), onClick: onBack, disabled: pending }}
        note={
          live
            ? t("scheduleReview.liveNote")
            : onFind
              ? t("scheduleReview.previewNote")
              : t("schedulePaste.pendingNote")
        }
      />
    </>
  );
}
