import { useEffect, useId, useRef, useState } from "react";
import { Copy, Lock } from "lucide-react";
import { useTranslation } from "react-i18next";
import { useLocation } from "react-router";
import { ActionButton } from "@/components/app/ActionButton";
import { BottomCTA } from "@/components/app/BottomCTA";
import { useMe } from "@/lib/api/auth";
import { useConvertEasyText, useEasyUsage } from "@/lib/api/easyTexts";
import { useLoginSheet } from "@/lib/loginSheet";
import { cn } from "@/lib/utils";
import type { EasyTextMode, EasyTextResponse } from "@/types/api";
import {
  COUNT_VISIBLE_FROM,
  EASY_MODES,
  MAX_EASY_TEXT,
  easyErrorKey,
  easyLanguage,
  readEasyLinkState,
  textLength,
} from "./easyModel";

/**
 * 탭 첫 화면 '쉬운 말' (API.md 8-10 · 디자인시스템 5장 · 시안 '부동산 용어 치환' · '부동산 용어 해석').
 * 로그인한 사람만, 하루 10회. 입력 · 결과는 화면에만 두고 어디에도 저장하지 않는다.
 */
export default function EasyPage() {
  const { t } = useTranslation();
  const me = useMe();
  // 다른 화면(예: 등기부 재확인 "중개사에게 물어볼 문구 만들기")에서 넘어오면 그 기능과 시작 문장으로 연다
  const link = readEasyLinkState(useLocation().state);
  // 시안 순서: 치환(하고 싶은 말 → 부동산 용어)이 먼저
  const [mode, setMode] = useState<EasyTextMode>(link?.mode ?? "REPHRASE");

  return (
    <div className="flex min-h-full flex-col">
      <div className="flex flex-col gap-2 px-6 pt-2 pb-5">
        <h1 className="font-display text-title text-fg">{t(`easy.title.${mode}`)}</h1>
        <p className="text-body text-fg-muted">{t(`easy.desc.${mode}`)}</p>
      </div>
      {me.isPending ? (
        <p role="status" className="text-body text-fg-muted px-6">
          {t("me.loading")}
        </p>
      ) : me.isError ? (
        <aside role="alert" className="bg-surface mx-6 space-y-3 rounded-lg p-4">
          <p className="text-label">{t("me.loadError")}</p>
          <ActionButton variant="secondary" size="sub" onClick={() => void me.refetch()}>
            {t("error.retry")}
          </ActionButton>
        </aside>
      ) : me.data ? (
        <SignedIn mode={mode} onModeChange={setMode} draft={link?.draft ?? ""} />
      ) : (
        <SignedOut mode={mode} onModeChange={setMode} />
      )}
    </div>
  );
}

type ModeProps = { mode: EasyTextMode; onModeChange: (mode: EasyTextMode) => void };

function ModeToggle({ mode, onModeChange }: ModeProps) {
  const { t } = useTranslation();
  return (
    <div
      role="tablist"
      aria-label={t("easy.modeLabel")}
      className="bg-surface grid grid-cols-2 gap-1 rounded-full p-1"
    >
      {EASY_MODES.map((m) => (
        <button
          key={m}
          type="button"
          role="tab"
          aria-selected={m === mode}
          onClick={() => onModeChange(m)}
          className={cn(
            "text-label focus-visible:ring-lime h-11 rounded-full font-semibold transition-colors focus-visible:ring-2",
            m === mode ? "bg-lime text-ink" : "text-fg-muted",
          )}
        >
          {t(`easy.mode.${m}`)}
        </button>
      ))}
    </div>
  );
}

/** 아직 쓸 수 없을 때: 시안의 예시를 흐리게 보여 주고 로그인을 권한다 (디자인시스템 5-3 '아직 없음') */
function SignedOut({ mode, onModeChange }: ModeProps) {
  const { t } = useTranslation();
  const login = useLoginSheet();
  return (
    <>
      <div className="flex flex-col gap-4 px-6 pb-6">
        <ModeToggle mode={mode} onModeChange={onModeChange} />
        <section className="bg-surface border-lime rounded-lg border p-4">
          <h2 className="text-label font-semibold">{t("easy.signedOut.title")}</h2>
          <p className="text-body text-fg-muted mt-2">{t("easy.signedOut.desc")}</p>
        </section>
        <section
          aria-label={t("easy.signedOut.exampleLabel")}
          className="flex flex-col gap-2 opacity-60"
        >
          <p className="text-label font-semibold">{t(`easy.inputLabel.${mode}`)}</p>
          <p className="bg-surface text-body rounded-lg p-4">{t(`easy.example.${mode}.in`)}</p>
          <p className="text-label mt-2 font-semibold">{t(`easy.resultTitle.${mode}`)}</p>
          <p className="border-line text-body rounded-lg border border-dashed p-4">
            {t(`easy.example.${mode}.out`)}
          </p>
        </section>
      </div>
      <BottomCTA primary={{ label: t("easy.signedOut.login"), onClick: login.open }} />
    </>
  );
}

function SignedIn({ mode, onModeChange, draft }: ModeProps & { draft: string }) {
  const { t, i18n } = useTranslation();
  const id = useId();
  const usage = useEasyUsage(true);
  const convert = useConvertEasyText();
  const [text, setText] = useState(draft);
  const [touched, setTouched] = useState(false);
  const [result, setResult] = useState<EasyTextResponse | null>(null);

  const length = textLength(text);
  const tooLong = length > MAX_EASY_TEXT;
  const empty = text.trim().length === 0;
  const remaining = usage.data?.remainingToday;
  const usedUp = remaining === 0;
  const fieldIssue = (touched && empty) || tooLong;

  function changeMode(next: EasyTextMode) {
    if (next === mode) return;
    onModeChange(next);
    // 받은 메시지와 하고 싶은 말은 서로 다른 글이라 바꾸면 비운다
    setText("");
    setTouched(false);
    setResult(null);
    convert.reset();
  }

  function submit() {
    setTouched(true);
    if (empty || tooLong || convert.isPending) return;
    convert.mutate(
      { mode, text: text.trim(), language: easyLanguage(i18n.language) },
      { onSuccess: setResult },
    );
  }

  // 오늘 횟수를 다 썼으면 누르기 전에 미리 알린다
  const errorKey = convert.isError
    ? easyErrorKey(convert.error)
    : usedUp
      ? "easy.error.RATE_LIMITED"
      : null;

  return (
    <>
      <div className="flex flex-col gap-6 px-6 pb-6">
        <ModeToggle mode={mode} onModeChange={changeMode} />

        <div>
          <label htmlFor={`${id}-text`} className="text-label font-semibold">
            {t(`easy.inputLabel.${mode}`)}
          </label>
          <div
            className={cn(
              "bg-surface mt-3 rounded-lg border p-4",
              fieldIssue ? "border-fg" : "border-transparent",
            )}
          >
            <textarea
              id={`${id}-text`}
              rows={4}
              value={text}
              placeholder={t(`easy.placeholder.${mode}`)}
              autoComplete="off"
              onChange={(event) => setText(event.target.value)}
              aria-invalid={fieldIssue}
              aria-describedby={fieldIssue ? `${id}-field` : undefined}
              className="text-body text-fg placeholder:text-fg-muted focus-visible:ring-lime min-h-24 w-full resize-y rounded-sm bg-transparent p-1 focus-visible:ring-2"
            />
            {length >= COUNT_VISIBLE_FROM && (
              <p
                className={cn(
                  "text-caption mt-2 text-right",
                  tooLong ? "text-fg" : "text-fg-muted",
                )}
                aria-live="polite"
              >
                {t("easy.count", { length: String(length), max: String(MAX_EASY_TEXT) })}
              </p>
            )}
          </div>
          {fieldIssue && (
            <p id={`${id}-field`} role="alert" className="text-label mt-2">
              {tooLong ? t("easy.tooLong") : t("easy.empty")}
            </p>
          )}
          {mode === "REPHRASE" && i18n.language !== "ko" && (
            <p className="text-caption text-fg-muted mt-2">{t("easy.rephraseKorean")}</p>
          )}
        </div>

        {errorKey && (
          <aside role="alert" className="bg-surface rounded-lg p-4">
            <p className="text-label">{t(errorKey)}</p>
          </aside>
        )}

        {result && <Result key={`${result.remainingToday}-${result.result}`} result={result} />}

        <p className="text-caption text-fg-dim flex gap-2">
          <Lock className="mt-0.5 size-4 shrink-0" aria-hidden />
          {t("easy.privacy")}
        </p>
      </div>

      <BottomCTA
        primary={{
          label: t(`easy.submit.${mode}`),
          onClick: submit,
          loading: convert.isPending,
          disabled: usedUp || tooLong,
        }}
        note={
          usage.isError
            ? t("easy.loadError")
            : remaining !== undefined
              ? t("easy.remaining", { count: remaining })
              : undefined
        }
      />
    </>
  );
}

/** 시안: 결과 제목 + 라임 테두리 칸. 치환 결과는 그대로 보낼 글이라 복사 버튼을 단다 */
function Result({ result }: { result: EasyTextResponse }) {
  const { t } = useTranslation();
  const output = useRef<HTMLParagraphElement>(null);
  const section = useRef<HTMLElement>(null);
  const [copyState, setCopyState] = useState<"idle" | "copied" | "manual">("idle");

  // 결과가 하단 버튼 뒤에 가려지지 않게 내려 준다 (새 결과마다 key 가 바뀌어 다시 붙는다)
  useEffect(() => {
    section.current?.scrollIntoView({ behavior: "smooth", block: "start" });
  }, []);

  async function copy() {
    try {
      await navigator.clipboard.writeText(result.result);
      setCopyState("copied");
    } catch {
      // LAN HTTP 처럼 클립보드를 쓸 수 없으면 글을 골라 두고 직접 복사하게 한다
      setCopyState("manual");
      const node = output.current;
      const selection = window.getSelection();
      if (node && selection) selection.selectAllChildren(node);
    }
  }

  return (
    <section ref={section} aria-live="polite" className="scroll-mt-4">
      <h2 className="text-label font-semibold">{t(`easy.resultTitle.${result.mode}`)}</h2>
      <p
        ref={output}
        className="bg-surface border-lime text-body mt-3 rounded-lg border p-4 whitespace-pre-line select-text"
      >
        {result.result}
      </p>
      <p className="text-caption text-fg-dim mt-2">{t("easy.disclaimer")}</p>
      {result.mode === "REPHRASE" && (
        <>
          <button
            type="button"
            onClick={() => void copy()}
            className="bg-surface text-label focus-visible:ring-lime mt-3 inline-flex min-h-11 items-center gap-2 rounded-full px-4 font-semibold focus-visible:ring-2"
          >
            <Copy className="size-4" aria-hidden />
            {t("easy.copy")}
          </button>
          <p className="text-caption text-fg-muted mt-2" aria-live="polite">
            {copyState === "copied"
              ? t("easy.copied")
              : copyState === "manual"
                ? t("easy.copyManually")
                : ""}
          </p>
        </>
      )}
    </section>
  );
}
