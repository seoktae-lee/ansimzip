import { useEffect, useRef, useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { useTranslation } from "react-i18next";
import { useNavigate } from "react-router";
import { Bell, Lock, Share, SquarePlus } from "lucide-react";
import { StepHeader } from "@/components/app/StepHeader";
import { BottomCTA } from "@/components/app/BottomCTA";
import { useMe } from "@/lib/api/auth";
import { deletePushSubscription, getPushPublicKey, savePushSubscription } from "@/lib/api/push";
import { useLoginSheet } from "@/lib/loginSheet";
import { base64UrlToBytes, pushEnvironment, type PushEnvironment } from "./pushModel";

function currentEnvironment(): PushEnvironment {
  return pushEnvironment({
    userAgent: navigator.userAgent,
    standalone:
      (navigator as Navigator & { standalone?: boolean }).standalone === true ||
      matchMedia("(display-mode: standalone)").matches,
    hasServiceWorker: "serviceWorker" in navigator,
    hasPushManager: "PushManager" in window,
    permission: "Notification" in window ? Notification.permission : null,
    maxTouchPoints: navigator.maxTouchPoints,
  });
}

async function registration() {
  await navigator.serviceWorker.register("/sw.js");
  return navigator.serviceWorker.ready;
}

/** 4-1 · 4-2 · 4-4 알림 켜기. 권한은 버튼을 누른 처리 안에서만 묻는다(iPhone은 그 밖이면 무시). */
export default function NotificationsPage() {
  const me = useMe();
  return <NotificationSettings key={me.data?.id ?? "guest"} me={me} />;
}

function NotificationSettings({ me }: { me: ReturnType<typeof useMe> }) {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const login = useLoginSheet();
  const [environment, setEnvironment] = useState(currentEnvironment);
  const [subscribed, setSubscribed] = useState<boolean | null>(null);
  const [busy, setBusy] = useState(false);
  const [failed, setFailed] = useState(false);
  const running = useRef(false);
  const key = useQuery({
    queryKey: ["push-public-key"],
    queryFn: getPushPublicKey,
    enabled: Boolean(me.data) && environment === "ready",
    retry: false,
  });
  const publicKey = key.data?.publicKey ?? null;

  useEffect(() => {
    if (!me.data || environment !== "ready") return;
    let alive = true;
    void registration()
      .then((reg) => reg.pushManager.getSubscription())
      .then((sub) => {
        if (!alive) return;
        setSubscribed(Boolean(sub));
        // 같은 기기에서 계정을 바꿨을 수 있으므로 지금 계정으로 다시 등록해 둔다(서버는 같은 주소면 옮긴다).
        if (sub) void savePushSubscription(sub.toJSON()).catch(() => undefined);
      })
      .catch(() => alive && setSubscribed(false));
    return () => {
      alive = false;
    };
  }, [me.data, environment]);

  async function enable() {
    if (running.current || !publicKey) return;
    running.current = true;
    setBusy(true);
    setFailed(false);
    try {
      // 다른 await보다 먼저 불러야 사용자 동작으로 인정된다.
      const permission = await Notification.requestPermission();
      if (permission !== "granted") {
        setEnvironment(currentEnvironment());
        return;
      }
      const reg = await registration();
      const options = {
        userVisibleOnly: true,
        applicationServerKey: base64UrlToBytes(publicKey),
      };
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
      setSubscribed(true);
    } catch {
      setFailed(true);
    } finally {
      running.current = false;
      setBusy(false);
    }
  }

  async function disable() {
    if (running.current) return;
    running.current = true;
    setBusy(true);
    setFailed(false);
    try {
      const sub = await (await registration()).pushManager.getSubscription();
      if (sub) {
        // 서버에서 먼저 지워야 브라우저 구독만 사라지고 서버가 계속 보내는 일이 없다.
        await deletePushSubscription(sub.endpoint);
        await sub.unsubscribe();
      }
      setSubscribed(false);
    } catch {
      setFailed(true);
    } finally {
      running.current = false;
      setBusy(false);
    }
  }

  const state = me.isPending
    ? "loading"
    : !me.data
      ? "guest"
      : environment !== "ready"
        ? environment
        : key.isPending || subscribed === null
          ? "loading"
          : key.isError
            ? "error"
            : !publicKey
              ? "noKey"
              : subscribed
                ? "on"
                : "off";

  const primary =
    state === "guest"
      ? { label: t("notifications.login"), onClick: login.open }
      : state === "off"
        ? { label: t("notifications.enable"), onClick: () => void enable(), loading: busy }
        : state === "error"
          ? { label: t("notifications.retry"), onClick: () => void key.refetch() }
          : { label: t("notifications.toTimeline"), onClick: () => navigate("/timeline") };

  return (
    <>
      <StepHeader context={t("notifications.header")} />
      <div className="px-6 pt-4 pb-8">
        <h1 className="font-display text-title">
          {t(state === "on" ? "notifications.onTitle" : "notifications.title")}
        </h1>
        <p className="text-body text-fg-muted mt-3">{t("notifications.desc")}</p>

        {state === "loading" && (
          <p role="status" className="text-body mt-8">
            {t("notifications.loading")}
          </p>
        )}

        {(state === "off" || state === "on" || state === "guest") && (
          <ul className="bg-surface mt-8 space-y-4 rounded-lg p-5">
            <li className="flex gap-3">
              <Bell className="text-lime mt-0.5 size-5 shrink-0" aria-hidden />
              <span className="text-body">{t("notifications.when")}</span>
            </li>
            <li className="flex gap-3">
              <Lock className="text-fg-muted mt-0.5 size-5 shrink-0" aria-hidden />
              <span className="text-body">{t("notifications.privacy")}</span>
            </li>
          </ul>
        )}

        {state === "on" && me.data && !me.data.notificationEnabled && (
          <p className="bg-surface text-label mt-4 rounded-md p-4">
            {t("notifications.disabledInMe")}
          </p>
        )}

        {state === "iosNeedsHomeScreen" && (
          <section className="mt-8 space-y-3" aria-label={t("notifications.homeTitle")}>
            <h2 className="text-heading font-bold">{t("notifications.homeTitle")}</h2>
            <ol className="space-y-3">
              {(
                [
                  [Share, "notifications.homeStep1"],
                  [SquarePlus, "notifications.homeStep2"],
                  [Bell, "notifications.homeStep3"],
                ] as const
              ).map(([Icon, text], index) => (
                <li key={text} className="bg-surface flex items-center gap-3 rounded-lg p-4">
                  <span className="font-display text-figure text-lime w-6 shrink-0">
                    {index + 1}
                  </span>
                  <Icon className="text-fg-muted size-5 shrink-0" aria-hidden />
                  <span className="text-body">{t(text)}</span>
                </li>
              ))}
            </ol>
          </section>
        )}

        {(state === "iosTooOld" ||
          state === "unsupported" ||
          state === "denied" ||
          state === "noKey" ||
          state === "error") && (
          <p role="status" className="bg-surface text-body mt-8 rounded-lg p-5">
            {t(`notifications.${state}`)}
          </p>
        )}

        {failed && (
          <p role="alert" className="bg-surface text-label mt-4 rounded-md p-4">
            {t("notifications.failed")}
          </p>
        )}
      </div>
      <BottomCTA
        primary={primary}
        secondary={
          state === "on"
            ? { label: t("notifications.disable"), onClick: () => void disable(), loading: busy }
            : undefined
        }
        note={state === "off" ? t("notifications.note") : undefined}
      />
    </>
  );
}
