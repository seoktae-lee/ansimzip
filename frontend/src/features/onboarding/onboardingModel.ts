// 온보딩 규칙 (시안 PDF 1쪽). 화면 없이 테스트한다 (tests/onboarding.test.mjs).
// 선택은 브라우저 ansimzip.profile 에만 남긴다. 로그인 뒤 서버(PATCH /me)로 올리는 것은 API.md 8-1 온보딩 연결이 맡는다.
import type { StoredProfile } from "@/lib/storage";
import type { Language, MeResponse } from "@/types/api";

/** 외국인이 고르는 언어. 시안 순서 그대로(English · 中文 / Tiếng Việt · 日本語) */
export const FOREIGN_LANGUAGES = ["en", "zh", "vi", "ja"] as const satisfies readonly Language[];
export type ForeignLanguage = (typeof FOREIGN_LANGUAGES)[number];

/**
 * 언어 이름과 시작 버튼은 고른 언어의 글자로 보여 준다.
 * 번역 파일이 아직 비어 있어도(#180 머지 전) 외국인이 읽을 수 있어야 해서 i18n 이 아니라 여기 둔다.
 */
export const NATIVE: Record<Language, { name: string; start: string }> = {
  ko: { name: "한국어", start: "시작하기" },
  en: { name: "English", start: "Start" },
  zh: { name: "中文", start: "开始" },
  vi: { name: "Tiếng Việt", start: "Bắt đầu" },
  ja: { name: "日本語", start: "はじめる" },
};

export type Choice = { isForeigner: boolean; language: ForeignLanguage };

/** 처음 그릴 선택. 저장된 값이 있으면 그대로(탈퇴 뒤에는 비어 있음), 없으면 내국인 · 외국인 기본 English */
export function initialChoice(stored: StoredProfile | null): Choice {
  if (!stored) return { isForeigner: false, language: "en" };
  const language = isForeignLanguage(stored.language) ? stored.language : "en";
  return { isForeigner: stored.isForeigner, language };
}

/** 내국인은 한국어로 고정한다. 외국인은 고른 언어 */
export function toProfile(choice: Choice): StoredProfile {
  return choice.isForeigner
    ? { isForeigner: true, language: choice.language }
    : { isForeigner: false, language: "ko" };
}

/**
 * 첫 화면("/")에서 어디로 보낼지. 아직 모르면(로그인 확인 중) null.
 * - 이 브라우저에서 고른 적이 있으면 타임라인
 * - 다른 기기에서 온보딩을 마친 회원이면 타임라인(언어는 LanguageSync 가 서버 값으로 맞춘다)
 * - 그 밖(처음 온 사람 · 로그인 확인 실패)은 온보딩
 */
export function firstRunTarget(
  stored: StoredProfile | null,
  me: { isPending: boolean; data: MeResponse | null | undefined },
): "/timeline" | "/onboarding" | null {
  if (stored) return "/timeline";
  if (me.isPending) return null;
  return me.data?.onboardedAt ? "/timeline" : "/onboarding";
}

function isForeignLanguage(language: string): language is ForeignLanguage {
  return (FOREIGN_LANGUAGES as readonly string[]).includes(language);
}
