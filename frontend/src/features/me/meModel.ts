// 내 정보 화면의 순수 규칙. 화면 없이 테스트한다 (tests/me.test.mjs).
import type { FieldErrorReason, Language } from "@/types/api";

/** 서버와 같은 한도 (UserService.NICKNAME_MAX) */
export const NICKNAME_MAX = 20;

/** 화면에 보이는 언어. ja 는 서버만 받고 번역이 없어 고르게 하지 않는다 (AGENTS.md 기반층 EN·中·VN) */
export const SHOWN_LANGUAGES: readonly Language[] = ["ko", "en", "zh", "vi"];

/** 언어 이름은 그 언어로 적는다. 화면 언어를 잘못 골랐어도 자기 언어를 찾을 수 있게 */
export const LANGUAGE_LABELS: Record<Language, string> = {
  ko: "한국어",
  en: "English",
  zh: "中文",
  vi: "Tiếng Việt",
  ja: "日本語",
};

/** 앞뒤 공백을 빼고 서버 규칙(1~20글자, 줄바꿈 같은 제어 문자 없음)을 먼저 본다. 통과하면 reason 없음 */
export function checkNickname(raw: string): { value: string; reason?: FieldErrorReason } {
  const value = raw.trim();
  if (!value) return { value, reason: "REQUIRED" };
  // eslint-disable-next-line no-control-regex
  if (/[\u0000-\u001f\u007f-\u009f]/.test(value)) return { value, reason: "INVALID_FORMAT" };
  // 이모지는 JS length 2 지만 서버(DB)는 한 글자로 센다
  if ([...value].length > NICKNAME_MAX) return { value, reason: "TOO_LONG" };
  return { value };
}

/** 입력 칸 maxLength 용. 이모지까지 넣을 수 있게 넉넉히 두고 실제 검사는 checkNickname 이 한다 */
export const NICKNAME_INPUT_MAX = NICKNAME_MAX * 2;
