import { api } from "@/lib/api";

/** 알림_API.md. VAPID 공개키는 빌드에 넣지 않고 서버에서 받는다(키가 없는 서버면 null). */
export const getPushPublicKey = () => api<{ publicKey: string | null }>("/push/public-key");

// 앱 시작·로그아웃처럼 사용자가 누르지 않은 호출도 있어 세션이 없어도 로그인 시트를 띄우지 않는다.
export const savePushSubscription = (subscription: PushSubscriptionJSON) =>
  api<void>("/push/subscriptions", { method: "POST", json: subscription, silentAuth: true });

export const deletePushSubscription = (endpoint: string) =>
  api<void>("/push/subscriptions", { method: "DELETE", json: { endpoint }, silentAuth: true });

/** 알림 버튼으로 구독했는데 내 정보 토글이 꺼져 있으면 함께 켠다(PATCH /me, 8-1) */
export const turnOnNotifications = () =>
  api<unknown>("/me", { method: "PATCH", json: { notificationEnabled: true } });
