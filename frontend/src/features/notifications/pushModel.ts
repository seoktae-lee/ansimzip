/** 알림_API.md 기기 조건. 브라우저 객체 대신 값만 받아 테스트할 수 있게 한다. */
export type PushEnvironment =
  | "ready"
  /** iPhone Safari 탭: 홈 화면에 추가한 앱에서만 푸시를 받는다 */
  | "iosNeedsHomeScreen"
  /** iOS 16.4 미만은 웹 푸시가 없다 */
  | "iosTooOld"
  | "denied"
  | "unsupported";

export type EnvironmentInput = {
  userAgent: string;
  /** navigator.standalone 또는 display-mode: standalone */
  standalone: boolean;
  hasServiceWorker: boolean;
  hasPushManager: boolean;
  /** Notification.permission. Notification이 없으면 null */
  permission: NotificationPermission | null;
  /** iPad는 데스크톱 Safari처럼 보이므로 터치 지점 수로 구분한다 */
  maxTouchPoints: number;
};

export function iosVersion(userAgent: string, maxTouchPoints: number): number[] | null {
  const ios = /\b(iPhone|iPad|iPod)\b/.test(userAgent);
  const ipadDesktop = /\bMacintosh\b/.test(userAgent) && maxTouchPoints > 1;
  if (!ios && !ipadDesktop) return null;
  const match = /OS (\d+)_(\d+)/.exec(userAgent) ?? /Version\/(\d+)\.(\d+)/.exec(userAgent);
  return match ? [Number(match[1]), Number(match[2])] : [0, 0];
}

export function pushEnvironment(input: EnvironmentInput): PushEnvironment {
  const ios = iosVersion(input.userAgent, input.maxTouchPoints);
  if (ios) {
    const [major, minor] = ios;
    if (major < 16 || (major === 16 && minor < 4)) return "iosTooOld";
    // 탭에서는 PushManager가 아예 없다. 권한을 묻지 말고 홈 화면 추가부터 안내한다.
    if (!input.standalone) return "iosNeedsHomeScreen";
  }
  if (!input.hasServiceWorker || !input.hasPushManager || input.permission === null)
    return "unsupported";
  if (input.permission === "denied") return "denied";
  return "ready";
}

/** VAPID 공개키(base64url) → PushManager.subscribe 의 applicationServerKey */
export function base64UrlToBytes(value: string): Uint8Array<ArrayBuffer> {
  const base64 = value.replace(/-/g, "+").replace(/_/g, "/");
  const raw = atob(base64 + "=".repeat((4 - (base64.length % 4)) % 4));
  const bytes = new Uint8Array(new ArrayBuffer(raw.length));
  for (let i = 0; i < raw.length; i++) bytes[i] = raw.charCodeAt(i);
  return bytes;
}
