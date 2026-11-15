// 번역 전. 빈 키는 한국어(ko)로 대신 보인다(i18n/index.ts 의 fallbackLng).
// 번역할 때는 ko.ts 와 같은 키 구조로 채운다.
import type { Resource } from "@/i18n";

const en: Resource = {
  schedulePaste: {
    choiceTitle: "How would you like to paste?",
    choiceDescription:
      "Your current text stays until you choose. Replace all will replace what you have entered.",
    append: "Add to the end",
    replace: "Replace all",
    cancelPaste: "Cancel",
    afterPasteCount: "After pasting: {{length}} / {{max}} characters",
    appendTooLong:
      "Adding this would exceed 3,000 characters. Shorten your current text or choose Replace all.",
    emptyClipboard:
      "No conversation was copied. Your current text is unchanged. Copy some text and try again.",
    clipboardTooLong:
      "The copied text exceeds 3,000 characters and was not pasted. Your current text is unchanged. Copy only the part with dates.",
  },
  auth: {
    sheetTitle: "Sign in to save your schedule",
    sheetDesc: "Continue on another device and get D-Day reminders.",
    kakao: "Continue with Kakao",
    google: "Continue with Google",
    googlePrivacy: "We do not request your Google account email or name.",
    externalBrowser:
      "Open this page in Chrome or Safari to sign in with Google. Copy the address and paste it into your browser.",
    copyAddress: "Copy address",
    addressCopied: "Address copied. Paste it into Chrome or Safari.",
    copyManually: "Could not copy automatically. Press and hold the address below to copy it.",
    appAddress: "Address to open in a browser",
    devLogin: "Developer sign-in",
    later: "Maybe later",
    note: "We only request an account ID. We do not request your email, name or phone number.",
  },
  loginNotice: {
    failed: "Kakao sign-in did not finish. Try again or continue with Google.",
    googleFailed: "Google sign-in did not finish. Try again or continue with Kakao.",
    cancelled: "Kakao sign-in was cancelled. Try again or choose another option.",
    googleCancelled: "Google sign-in was cancelled. Try again or choose another option.",
    devFailed: "Developer sign-in failed. Check the backend connection and try again.",
  },
};

export default en;
