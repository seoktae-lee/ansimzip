import { api } from "@/lib/api";

/** 알림_API.md. VAPID 공개키는 빌드에 넣지 않고 서버에서 받는다(키가 없는 서버면 null). */
export const getPushPublicKey = () => api<{ publicKey: string | null }>("/push/public-key");

export const savePushSubscription = (subscription: PushSubscriptionJSON) =>
  api<void>("/push/subscriptions", { method: "POST", json: subscription });

export const deletePushSubscription = (endpoint: string) =>
  api<void>("/push/subscriptions", { method: "DELETE", json: { endpoint } });
