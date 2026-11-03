// 이 기기의 푸시 구독을 서버와 맞추는 일 (알림_API.md "알림 켜기 화면 규칙"). 화면·앱 시작·로그아웃이 같이 쓴다.
import { deletePushSubscription, savePushSubscription } from "@/lib/api/push";
import { base64UrlToBytes } from "./pushModel";

export async function registration() {
  await navigator.serviceWorker.register("/sw.js");
  return navigator.serviceWorker.ready;
}

/** 권한은 이미 허락받은 상태여야 한다. 구독이 없으면 만들고 서버에 등록한다 */
export async function subscribeThisDevice(publicKey: string) {
  const reg = await registration();
  const options = { userVisibleOnly: true, applicationServerKey: base64UrlToBytes(publicKey) };
  let sub = await reg.pushManager.getSubscription();
  if (!sub) {
    try {
      sub = await reg.pushManager.subscribe(options);
    } catch (error) {
      // 서버 키가 바뀌어 옛 구독과 충돌하면 지우고 다시 만든다.
      if (!(error instanceof DOMException && error.name === "InvalidStateError")) throw error;
      await (await reg.pushManager.getSubscription())?.unsubscribe();
      sub = await reg.pushManager.subscribe(options);
    }
  }
  await savePushSubscription(sub.toJSON());
  return sub;
}

/** 서버에서 먼저 지운다. 브라우저 구독만 사라지면 서버가 계속 보내려 한다 */
export async function unsubscribeThisDevice() {
  const sub = await (await registration()).pushManager.getSubscription();
  if (!sub) return;
  await deletePushSubscription(sub.endpoint);
  await sub.unsubscribe();
}

/**
 * 앱을 열 때 한 번. 이 기기 구독을 지금 계정으로 다시 등록하고(같은 기기에서 계정을 바꿨거나 브라우저가 구독을 바꾼 경우),
 * 알림을 켠 계정인데 구독이 사라졌으면 다시 만든다. 권한을 묻지 않으므로 사용자 동작 없이도 된다.
 */
export async function resyncThisDevice(
  notificationEnabled: boolean,
  publicKey: () => Promise<string | null>,
) {
  if (!("serviceWorker" in navigator) || !("PushManager" in window)) return;
  if (!("Notification" in window) || Notification.permission !== "granted") return;
  const reg = await navigator.serviceWorker.getRegistration("/sw.js");
  const sub = await reg?.pushManager.getSubscription();
  if (sub) {
    await savePushSubscription(sub.toJSON());
    return;
  }
  if (!notificationEnabled) return;
  const key = await publicKey();
  if (key) await subscribeThisDevice(key);
}

/** 로그아웃 전에. 공용 기기에서 이전 사용자의 할 일 이름이 뜨지 않게 한다. 실패해도 로그아웃은 막지 않는다 */
export async function forgetThisDevice() {
  try {
    if (!("serviceWorker" in navigator)) return;
    const reg = await navigator.serviceWorker.getRegistration("/sw.js");
    const sub = await reg?.pushManager.getSubscription();
    if (!sub) return;
    await deletePushSubscription(sub.endpoint).catch(() => undefined);
    await sub.unsubscribe();
  } catch {
    // 서버 기록은 다음 사용자가 같은 기기로 구독하면 옮겨지며 보내지 않은 것은 지워진다.
  }
}
