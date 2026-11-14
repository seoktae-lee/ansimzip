// 화면 글자 다국어 (API.md 10장). 언어는 ko · en · zh · vi · ja.
// 쓰는 법: const { t } = useTranslation(); t("tab.timeline")  — 키가 틀리면 타입 오류가 난다.
import i18n from "i18next";
import { initReactI18next } from "react-i18next";
import { readStorage } from "@/lib/storage";
import type { Language } from "@/types/api";
import ko from "./locales/ko";
import en from "./locales/en";
import zh from "./locales/zh";
import vi from "./locales/vi";
import enContractFlow from "./locales/contractFlow/en";
import zhContractFlow from "./locales/contractFlow/zh";
import viContractFlow from "./locales/contractFlow/vi";
import ja from "./locales/ja";

type DeepPartial<T> = { [K in keyof T]?: T[K] extends object ? DeepPartial<T[K]> : string };
/** 번역 파일 모양. ko 의 키를 따르고, 아직 번역 안 한 키는 비워 둘 수 있다 */
export type Resource = DeepPartial<typeof ko>;

export const LANGUAGES: Language[] = ["ko", "en", "zh", "vi", "ja"];

// 네이티브 날짜 입력·스크린리더도 화면 언어를 따르게 한다.
i18n.on("languageChanged", (language) => {
  if (typeof document !== "undefined") document.documentElement.lang = language;
});

void i18n.use(initReactI18next).init({
  resources: {
    ko: { translation: ko },
    // 계약 전 · 후 · 내 정보 · 온보딩 문구는 파일을 나눠 두고 여기서 합친다(최상위 키가 겹치지 않는다)
    en: { translation: { ...en, ...enContractFlow } },
    zh: { translation: { ...zh, ...zhContractFlow } },
    vi: { translation: { ...vi, ...viContractFlow } },
    ja: { translation: ja },
  },
  // 로그인 전에는 온보딩 선택, 로그인 후에는 GET /me 의 language 로 바꾼다(changeLanguage)
  lng: readStorage("profile")?.language ?? "ko",
  fallbackLng: "ko",
  interpolation: { escapeValue: false }, // React 가 이미 이스케이프한다
  returnNull: false,
});

export default i18n;

declare module "i18next" {
  interface CustomTypeOptions {
    defaultNS: "translation";
    resources: { translation: typeof ko };
  }
}
