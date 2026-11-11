import type { StoredProfile } from "@/lib/storage";
import type { Language, MeResponse } from "@/types/api";

const LANGUAGES: readonly Language[] = ["ko", "en", "zh", "vi", "ja"];

/**
 * 로그인한 회원의 서버 설정 중 화면에 적용할 값. 적용하지 않을 때는 null.
 * 온보딩을 안 거친 회원(onboardedAt null)의 language 는 서버 기본값일 뿐이라 따르지 않는다.
 * 따르면 비로그인 때 영어를 고른 사람이 로그인하자마자 한국어로 바뀐다 (API.md 8-1 온보딩 연결).
 */
export function serverProfile(me: MeResponse | null | undefined): StoredProfile | null {
  if (!me || me.onboardedAt === null) return null;
  if (!LANGUAGES.includes(me.language)) return null;
  return { isForeigner: me.isForeigner === true, language: me.language };
}
