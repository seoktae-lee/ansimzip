import { useState } from "react";
import { CalendarDays, Check, FileText, ShieldCheck, SquareCheck } from "lucide-react";
import { useTranslation } from "react-i18next";
import { useNavigate } from "react-router";
import { BottomCTA } from "@/components/app/BottomCTA";
import { Logo } from "@/components/app/Logo";
import { readStorage, writeStorage } from "@/lib/storage";
import { cn } from "@/lib/utils";
import {
  FOREIGN_LANGUAGES,
  initialChoice,
  NATIVE,
  toProfile,
  type Choice,
} from "./onboardingModel";

/**
 * 첫 실행 온보딩 (시안 PDF 1쪽): 내국인 / 외국인 → 외국인이면 언어 고르기 → 시작하기.
 * 고른 값은 브라우저 ansimzip.profile 에만 남긴다(비로그인도 쓰는 화면). 로그인 뒤 서버 반영은 API.md 8-1 온보딩 연결.
 * 디자인시스템 5-1 "첫 실행"이라 탭바 없이 로고만 둔다.
 */
export default function OnboardingPage() {
  const { t, i18n } = useTranslation();
  const navigate = useNavigate();
  const [choice, setChoice] = useState<Choice>(() => initialChoice(readStorage("profile")));
  const profile = toProfile(choice);

  function start() {
    writeStorage("profile", profile);
    if (i18n.language !== profile.language) void i18n.changeLanguage(profile.language);
    navigate("/timeline", { replace: true });
  }

  return (
    <>
      <header className="flex h-16 items-center justify-between px-6">
        <Logo size={36} />
        {/* 지금 고른 언어 표시. 언어는 아래에서 고르므로 버튼이 아니다 */}
        <span className="bg-surface text-label text-fg rounded-full px-3 py-1.5 font-semibold uppercase">
          {profile.language}
        </span>
      </header>

      <div className="flex flex-col gap-5 px-6 pt-4 pb-6">
        <div>
          <h1 className="font-display text-hero text-fg whitespace-pre-line">
            {t(choice.isForeigner ? "onboarding.title" : "onboarding.nativeTitle")}
          </h1>
          {!choice.isForeigner && (
            <p className="text-body text-fg-muted mt-3">{t("onboarding.nativeIntro")}</p>
          )}
        </div>

        <div
          role="radiogroup"
          aria-label={t("onboarding.who")}
          className="bg-surface flex rounded-full p-1"
        >
          {([false, true] as const).map((isForeigner) => {
            const selected = choice.isForeigner === isForeigner;
            return (
              <button
                key={String(isForeigner)}
                type="button"
                role="radio"
                aria-checked={selected}
                onClick={() => setChoice({ ...choice, isForeigner })}
                className={cn(
                  "text-body h-12 flex-1 rounded-full font-semibold",
                  selected ? "bg-lime text-ink" : "text-fg-muted",
                )}
              >
                {isForeigner ? t("onboarding.foreigner") : t("onboarding.korean")}
              </button>
            );
          })}
        </div>

        {!choice.isForeigner && (
          <section aria-labelledby="onboarding-features">
            <h2 id="onboarding-features" className="text-heading text-fg mb-3 font-bold">
              {t("onboarding.features")}
            </h2>
            <ul className="grid grid-cols-2 gap-3">
              {(
                [
                  [SquareCheck, "onboarding.before"],
                  [FileText, "onboarding.clauses"],
                  [CalendarDays, "onboarding.dates"],
                  [ShieldCheck, "onboarding.balance"],
                ] as const
              ).map(([Icon, label]) => (
                <li
                  key={label}
                  className="bg-surface flex min-h-24 flex-col justify-between rounded-lg p-4"
                >
                  <Icon className="text-lime size-6" aria-hidden />
                  <span className="text-body text-fg font-semibold">{t(label)}</span>
                </li>
              ))}
            </ul>
          </section>
        )}

        {choice.isForeigner && (
          <section className="bg-surface flex flex-col gap-4 rounded-lg p-5">
            <h2 id="onboarding-language" className="text-heading text-fg font-bold">
              {t("onboarding.language")}
            </h2>
            <div
              role="radiogroup"
              aria-labelledby="onboarding-language"
              className="grid grid-cols-2 gap-3"
            >
              {FOREIGN_LANGUAGES.map((language) => {
                const selected = choice.language === language;
                return (
                  <button
                    key={language}
                    type="button"
                    role="radio"
                    aria-checked={selected}
                    lang={language}
                    onClick={() => setChoice({ ...choice, language })}
                    className={cn(
                      "bg-surface-2 text-body relative h-14 rounded-md border font-semibold",
                      selected ? "border-lime text-lime" : "text-fg border-transparent",
                    )}
                  >
                    {NATIVE[language].name}
                    {selected && <Check className="absolute top-2 right-2 size-4" aria-hidden />}
                  </button>
                );
              })}
            </div>
          </section>
        )}
      </div>

      {/* 번역 파일이 비어 있어도 읽히게 시작 버튼은 고른 언어 글자로 쓴다 */}
      <BottomCTA primary={{ label: NATIVE[profile.language].start, onClick: start }} />
    </>
  );
}
