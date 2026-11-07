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
};

export default en;
