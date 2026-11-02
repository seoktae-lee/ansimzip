// 웹 푸시 전용 서비스워커(docs/알림_API.md). 화면·API를 캐시하지 않는다(fetch 처리 없음).
self.addEventListener("install", () => self.skipWaiting());
self.addEventListener("activate", (event) => event.waitUntil(self.clients.claim()));

// 받은 푸시는 항상 알림으로 보여 준다. 조용히 넘기면 브라우저(특히 iPhone)가 구독을 끊을 수 있다.
self.addEventListener("push", (event) => {
  let data = {};
  try {
    data = event.data ? event.data.json() : {};
  } catch {
    data = {};
  }
  event.waitUntil(
    self.registration.showNotification(data.title || "안심집", {
      body: data.body || "",
      icon: "/logo-512.png",
      badge: "/favicon.png",
      data: { url: data.url || "/timeline" },
    }),
  );
});

self.addEventListener("notificationclick", (event) => {
  event.notification.close();
  const target = new URL(event.notification.data?.url || "/timeline", self.location.origin);
  // 같은 사이트 경로만 연다.
  if (target.origin !== self.location.origin) return;
  event.waitUntil(
    self.clients.matchAll({ type: "window", includeUncontrolled: true }).then(async (windows) => {
      for (const client of windows) {
        if (!("focus" in client)) continue;
        await client.focus();
        if ("navigate" in client) await client.navigate(target.href).catch(() => undefined);
        return;
      }
      await self.clients.openWindow(target.href);
    }),
  );
});

// 브라우저가 구독을 새로 만들면 서버에도 다시 등록한다(로그인 쿠키가 같이 간다).
self.addEventListener("pushsubscriptionchange", (event) => {
  event.waitUntil(
    (async () => {
      const options = event.oldSubscription?.options;
      const next =
        event.newSubscription ??
        (options ? await self.registration.pushManager.subscribe(options) : null);
      if (!next) return;
      await fetch("/api/v1/push/subscriptions", {
        method: "POST",
        credentials: "include",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(next.toJSON()),
      });
    })(),
  );
});
