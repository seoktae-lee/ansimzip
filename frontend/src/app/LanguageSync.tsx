import { useEffect } from "react";
import i18n from "@/i18n";
import { useMe } from "@/lib/api/auth";
import { readStorage, writeStorage } from "@/lib/storage";
import { serverProfile } from "./languageSyncModel";

/**
 * 로그인하면 화면 언어를 서버에 저장된 회원 언어(GET /me)로 맞춘다. 다른 기기에서 고른 언어도 따라온다.
 * 브라우저 설정(ansimzip.profile)도 같이 맞춰서 새로고침 첫 화면부터 같은 언어로 그린다.
 * 로그아웃해도 되돌리지 않는다: 같은 사람이 계속 쓰는 기기라 마지막 언어가 더 맞다.
 * 서버 값이 바뀔 때만 적용하고, 화면에서 언어를 바꾼 것을 다시 덮지 않는다. 화면에는 아무것도 그리지 않는다.
 */
export function LanguageSync() {
  const me = useMe();
  const profile = serverProfile(me.data);
  const userId = me.data?.id;
  const language = profile?.language;
  const isForeigner = profile?.isForeigner;

  useEffect(() => {
    if (language === undefined || isForeigner === undefined) return;
    const stored = readStorage("profile");
    if (stored?.language !== language || stored?.isForeigner !== isForeigner) {
      writeStorage("profile", { isForeigner, language });
    }
    if (i18n.language !== language) void i18n.changeLanguage(language);
  }, [userId, language, isForeigner]);

  return null;
}
