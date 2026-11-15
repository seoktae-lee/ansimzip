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
  notifications: {
    open: "Notification settings",
    header: "Notifications",
    title: "We will notify you on task dates",
    onTitle: "Notifications are on",
    desc: "Receive contract task notifications on this device.",
    when: "We remind you at 8 PM the day before and 8 AM on the task day. For move-in report, we also remind you that legal force takes effect at 00:00 the next day.",
    privacy:
      "Notifications only show task names and counts. No names, addresses, or amounts are sent.",
    loading: "Checking notification status",
    login: "Sign in and turn on notifications",
    enable: "Turn on notifications",
    disable: "Turn off notifications on this device",
    retry: "Reload",
    toTimeline: "Go to timeline",
    note: "Tapping will ask for notification permission on this device",
    disabledInMe:
      "Notifications are turned off in My Page, so none are sent right now. You can turn them back on in My Page.",
    homeTitle: "On iPhone, add to Home Screen to receive notifications",
    homeStep1: "Tap the Share button in Safari (square with an arrow pointing up)",
    homeStep2: "Tap ‘Add to Home Screen’",
    homeStep3:
      "Open AnsimZip from your Home Screen, sign in once more, and tap ‘Turn on notifications’",
    homeLoginNote:
      "The Home Screen app has a separate login from Safari, so you need to sign in again inside the app.",
    iosTooOld:
      "Notifications require iOS 16.4 or later. You can still check D-Days on the timeline.",
    unsupported:
      "This browser does not support notifications. You can still check D-Days on the timeline.",
    denied:
      "Notifications are blocked. Please allow notifications for this app (or browser) in device settings and reopen.",
    noKey: "This server cannot send notifications yet. You can still check D-Days on the timeline.",
    error: "Could not load notification settings. Please reload.",
    failed: "Could not update notification settings. Please try again.",
  },
};

export default en;
