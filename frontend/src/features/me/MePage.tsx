import { useRef, useState, type ReactNode } from "react";
import { useQueryClient } from "@tanstack/react-query";
import { ChevronRight, Lock, Pencil } from "lucide-react";
import { useTranslation } from "react-i18next";
import { Link } from "react-router";
import { ActionButton } from "@/components/app/ActionButton";
import { FieldError } from "@/components/app/FieldError";
import { fieldReason } from "@/lib/api";
import { logout, meQueryKey, useMe } from "@/lib/api/auth";
import { useUpdateMe } from "@/lib/api/me";
import { useLoginSheet } from "@/lib/loginSheet";
import { readStorage, writeStorage } from "@/lib/storage";
import { cn } from "@/lib/utils";
import i18n from "@/i18n";
import type { FieldErrorReason, Language, MeResponse, UpdateMeRequest } from "@/types/api";
import { LANGUAGE_LABELS, NICKNAME_INPUT_MAX, SHOWN_LANGUAGES, checkNickname } from "./meModel";

/** 탭 첫 화면 '내 정보' (디자인시스템 5장 · 시안 I_settings). 비로그인이면 언어만 고르고 로그인을 권한다 */
export default function MePage() {
  const { t } = useTranslation();
  const me = useMe({ staleTime: 0, refetchOnWindowFocus: true });

  return (
    <div className="flex flex-col gap-3 px-6 pt-2 pb-8">
      <h1 className="font-display text-title text-fg">{t("me.title")}</h1>
      {me.isPending ? (
        <p role="status" className="text-body text-fg-muted">
          {t("me.loading")}
        </p>
      ) : me.isError ? (
        <aside role="alert" className="bg-surface space-y-3 rounded-lg p-4">
          <p className="text-label">{t("me.loadError")}</p>
          <ActionButton variant="secondary" size="sub" onClick={() => void me.refetch()}>
            {t("error.retry")}
          </ActionButton>
        </aside>
      ) : me.data ? (
        <SignedIn me={me.data} />
      ) : (
        <SignedOut />
      )}
    </div>
  );
}

/** 화면 언어를 바꾸고, 새로고침해도 유지되게 브라우저에도 적는다 (i18n 은 시작할 때 이 값을 읽는다) */
function applyLanguage(language: Language, isForeigner: boolean) {
  writeStorage("profile", { isForeigner, language });
  void i18n.changeLanguage(language);
}

function SignedOut() {
  const { t } = useTranslation();
  const login = useLoginSheet();
  const [language, setLanguage] = useState<Language>(
    () => readStorage("profile")?.language ?? (i18n.language as Language),
  );
  return (
    <>
      <p className="text-body text-fg-muted">{t("me.signedOutDesc")}</p>
      <LanguageChips
        value={language}
        onChange={(next) => {
          setLanguage(next);
          applyLanguage(next, readStorage("profile")?.isForeigner ?? false);
        }}
      />
      <NotStoredCard />
      <ActionButton className="mt-4" onClick={login.open}>
        {t("me.login")}
      </ActionButton>
    </>
  );
}

function SignedIn({ me }: { me: MeResponse }) {
  const { t } = useTranslation();
  const client = useQueryClient();
  const update = useUpdateMe();
  // 어떤 칸을 저장 중인지. 한 번에 하나만 보내서 두 요청 순서가 뒤바뀌지 않게 한다
  const [saving, setSaving] = useState<keyof UpdateMeRequest | null>(null);
  const [failed, setFailed] = useState(false);
  const [loggingOut, setLoggingOut] = useState(false);

  async function save(body: UpdateMeRequest): Promise<boolean> {
    if (saving) return false;
    setSaving(Object.keys(body)[0] as keyof UpdateMeRequest);
    setFailed(false);
    try {
      const next = await update.mutateAsync(body);
      if (body.language !== undefined || body.isForeigner !== undefined) {
        applyLanguage(next.language, next.isForeigner);
      }
      return true;
    } catch (e) {
      // 칸 검증 실패는 그 칸 아래에 보여 준다. 나머지만 화면 위쪽 안내로
      if (!fieldReason(e, "nickname")) setFailed(true);
      throw e;
    } finally {
      setSaving(null);
    }
  }

  async function signOut() {
    if (loggingOut) return;
    setLoggingOut(true);
    try {
      await logout();
    } catch {
      // 세션이 이미 끝났어도 화면은 로그아웃 상태로 돌아가면 된다
    }
    // 다른 사람 데이터가 남지 않게 서버에서 받은 캐시를 모두 비운다
    client.clear();
    client.setQueryData(meQueryKey, null);
    setLoggingOut(false);
  }

  return (
    <>
      <NicknameRow me={me} saving={saving === "nickname"} onSave={save} />

      {failed && (
        <p role="alert" className="text-label text-fg bg-surface rounded-md p-3">
          {t("me.saveError")}
        </p>
      )}

      <LanguageChips
        value={me.language}
        busy={saving === "language"}
        disabled={saving !== null}
        onChange={(language) => void save({ language }).catch(() => {})}
      />

      <SwitchRow
        label={t("me.foreigner")}
        desc={t("me.foreignerDesc")}
        checked={me.isForeigner}
        disabled={saving !== null}
        onChange={(isForeigner) => void save({ isForeigner }).catch(() => {})}
      />
      <SwitchRow
        label={t("me.notification")}
        desc={t("me.notificationDesc")}
        checked={me.notificationEnabled}
        disabled={saving !== null}
        onChange={(notificationEnabled) => void save({ notificationEnabled }).catch(() => {})}
      />

      <NotStoredCard />

      <ActionButton
        variant="secondary"
        size="sub"
        className="mt-2"
        loading={loggingOut}
        onClick={() => void signOut()}
      >
        {t("me.logout")}
      </ActionButton>
      <Link
        to="/me/withdraw"
        className="bg-surface text-body text-fg focus-visible:ring-lime flex min-h-14 items-center justify-between rounded-lg px-4 focus-visible:ring-2"
      >
        {t("me.withdraw")}
        <ChevronRight className="text-fg-muted size-5" aria-hidden />
      </Link>
    </>
  );
}

const NICKNAME_ID = "me-nickname";
const NICKNAME_ERROR_ID = "me-nickname-error";

function NicknameRow({
  me,
  saving,
  onSave,
}: {
  me: MeResponse;
  saving: boolean;
  onSave: (body: UpdateMeRequest) => Promise<boolean>;
}) {
  const { t } = useTranslation();
  const [editing, setEditing] = useState(false);
  const [draft, setDraft] = useState(me.nickname);
  const [reason, setReason] = useState<FieldErrorReason>();
  const inputRef = useRef<HTMLInputElement>(null);
  const editRef = useRef<HTMLButtonElement>(null);

  function start() {
    setDraft(me.nickname);
    setReason(undefined);
    setEditing(true);
    requestAnimationFrame(() => inputRef.current?.select());
  }

  function stop() {
    setEditing(false);
    requestAnimationFrame(() => editRef.current?.focus());
  }

  async function submit() {
    const checked = checkNickname(draft);
    if (checked.reason) {
      setReason(checked.reason);
      inputRef.current?.focus();
      return;
    }
    if (checked.value === me.nickname) return stop();
    try {
      if (await onSave({ nickname: checked.value })) stop();
    } catch (e) {
      const server = fieldReason(e, "nickname");
      if (server) {
        setReason(server);
        inputRef.current?.focus();
      }
    }
  }

  if (!editing) {
    return (
      <div className="flex items-center justify-between gap-3">
        <p className="text-body text-fg-muted min-w-0 break-words">
          {t("me.greeting", { nickname: me.nickname })}
        </p>
        <button
          ref={editRef}
          type="button"
          onClick={start}
          className="text-label text-fg-muted focus-visible:ring-lime inline-flex min-h-11 shrink-0 items-center gap-1.5 rounded-full px-3 focus-visible:ring-2"
        >
          <Pencil className="size-4" aria-hidden />
          {t("me.editNickname")}
        </button>
      </div>
    );
  }

  return (
    <form
      noValidate
      className="bg-surface flex flex-col gap-3 rounded-lg p-4"
      onSubmit={(event) => {
        event.preventDefault();
        void submit();
      }}
    >
      <label htmlFor={NICKNAME_ID} className="text-label text-fg-muted font-medium">
        {t("me.nicknameLabel")}
      </label>
      <div>
        <input
          ref={inputRef}
          id={NICKNAME_ID}
          value={draft}
          onChange={(event) => {
            setDraft(event.target.value);
            setReason(undefined);
          }}
          onKeyDown={(event) => {
            if (event.key === "Escape") stop();
          }}
          maxLength={NICKNAME_INPUT_MAX}
          autoComplete="nickname"
          enterKeyHint="done"
          aria-invalid={reason ? true : undefined}
          aria-describedby={reason ? NICKNAME_ERROR_ID : "me-nickname-hint"}
          className={cn(
            "bg-surface-2 text-fg h-12 w-full rounded-md border px-4 text-base outline-none",
            reason ? "border-fg" : "focus:border-lime border-transparent",
          )}
        />
        <FieldError id={NICKNAME_ERROR_ID} reason={reason} />
        {!reason && (
          <p id="me-nickname-hint" className="text-caption text-fg-dim mt-1.5">
            {t("me.nicknameHint")}
          </p>
        )}
      </div>
      <div className="flex gap-2">
        <ActionButton type="button" variant="outline" size="sub" onClick={stop} disabled={saving}>
          {t("me.cancel")}
        </ActionButton>
        <ActionButton type="submit" size="sub" loading={saving}>
          {t("me.save")}
        </ActionButton>
      </div>
    </form>
  );
}

function LanguageChips({
  value,
  onChange,
  busy = false,
  disabled = false,
}: {
  value: Language;
  onChange: (language: Language) => void;
  busy?: boolean;
  disabled?: boolean;
}) {
  const { t } = useTranslation();
  return (
    <section aria-labelledby="me-language" className="mt-3 flex flex-col gap-2">
      <h2 id="me-language" className="text-label text-fg-muted font-medium">
        {t("me.language")}
      </h2>
      <div className="flex flex-wrap gap-2" aria-busy={busy || undefined}>
        {SHOWN_LANGUAGES.map((language) => (
          <button
            key={language}
            type="button"
            lang={language}
            aria-pressed={value === language}
            disabled={disabled}
            onClick={() => {
              if (value !== language) onChange(language);
            }}
            className={cn(
              "text-label focus-visible:ring-lime min-h-11 rounded-full px-4 font-semibold focus-visible:ring-2 disabled:opacity-60",
              value === language ? "bg-lime text-ink" : "bg-surface text-fg-muted",
            )}
          >
            {LANGUAGE_LABELS[language]}
          </button>
        ))}
      </div>
    </section>
  );
}

function SwitchRow({
  label,
  desc,
  checked,
  disabled,
  onChange,
}: {
  label: string;
  desc: ReactNode;
  checked: boolean;
  disabled: boolean;
  onChange: (next: boolean) => void;
}) {
  return (
    <button
      type="button"
      role="switch"
      aria-checked={checked}
      disabled={disabled}
      onClick={() => onChange(!checked)}
      className="bg-surface focus-visible:ring-lime flex min-h-11 w-full items-center justify-between gap-4 rounded-lg p-4 text-left focus-visible:ring-2 disabled:opacity-60"
    >
      <span className="flex min-w-0 flex-col gap-1">
        <span className="text-body text-fg font-semibold">{label}</span>
        <span className="text-label text-fg-muted">{desc}</span>
      </span>
      <span
        aria-hidden
        className={cn(
          "relative h-7 w-12 shrink-0 rounded-full transition-colors",
          checked ? "bg-lime" : "bg-surface-2",
        )}
      >
        <span
          className={cn(
            "bg-fg absolute top-1 size-5 rounded-full transition-[left]",
            checked ? "left-6" : "left-1",
          )}
        />
      </span>
    </button>
  );
}

/** 시안의 '저장하지 않는 것'. 실제로 지키는 규칙만 적는다 (AGENTS.md DB · 카톡 추출 규칙) */
function NotStoredCard() {
  const { t } = useTranslation();
  return (
    <aside className="border-line mt-3 flex gap-3 rounded-lg border p-4">
      <Lock className="text-fg-muted mt-0.5 size-5 shrink-0" aria-hidden />
      <div className="flex flex-col gap-1">
        <p className="text-body text-fg font-semibold">{t("me.notStoredTitle")}</p>
        <p className="text-label text-fg-muted">{t("me.notStoredDesc")}</p>
      </div>
    </aside>
  );
}
