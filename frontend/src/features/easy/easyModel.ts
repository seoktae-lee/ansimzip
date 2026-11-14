// 쉬운 말 화면 규칙 (API.md 8-10). 화면과 떼어 tests/easy.test.mjs 에서 확인한다.
import type { EasyTextMode, ErrorCode, Language } from "@/types/api";

/** 시안 순서: 부동산 용어 치환 → 해석 */
export const EASY_MODES: EasyTextMode[] = ["REPHRASE", "INTERPRET"];

/** 서버 상한과 같다. 넘으면 400 TEXT_TOO_LONG */
export const MAX_EASY_TEXT = 200;

/** 시안에는 글자 수가 없어서, 상한에 가까워질 때만 보인다 */
export const COUNT_VISIBLE_FROM = 150;

/** 서버가 받는 결과 언어. 일본어 화면은 아직 번역이 없어 한국어로 받는다 */
const RESULT_LANGUAGES: Language[] = ["ko", "en", "zh", "vi"];

export function easyLanguage(language: string): Language {
  return RESULT_LANGUAGES.find((l) => l === language) ?? "ko";
}

/** 서버처럼 앞뒤 공백을 빼고 코드 포인트로 센다(이모지 · 일부 한자도 한 글자) */
export function textLength(text: string): number {
  return [...text.trim()].length;
}

export type EasyErrorKey =
  "easy.error.RATE_LIMITED" | "easy.error.AI_QUOTA_EXCEEDED" | "easy.tooLong" | "easy.error.failed";

/** 실패 응답(ApiError) → 화면 문구 키. 로그인이 풀린 경우는 api.ts 가 로그인 시트를 띄우므로 따로 적지 않는다 */
export function easyErrorKey(error: unknown): EasyErrorKey | null {
  const code = (error as { code?: ErrorCode } | null)?.code;
  if (code === "AUTH_REQUIRED") return null;
  if (code === "RATE_LIMITED") return "easy.error.RATE_LIMITED";
  if (code === "AI_QUOTA_EXCEEDED") return "easy.error.AI_QUOTA_EXCEEDED";
  if (code === "TEXT_TOO_LONG") return "easy.tooLong";
  return "easy.error.failed";
}
