import { useEffect, useRef } from "react";
import { useMe } from "@/lib/api/auth";
import { getPushPublicKey } from "@/lib/api/push";
import { resyncThisDevice } from "@/features/notifications/pushDevice";

/** 로그인한 채로 앱을 열면 이 기기 푸시 구독을 한 번 서버와 맞춘다. 화면에는 아무것도 그리지 않는다 */
export function PushResync() {
  const me = useMe();
  const doneFor = useRef<number | null>(null);
  const user = me.data;

  useEffect(() => {
    if (!user || doneFor.current === user.id) return;
    doneFor.current = user.id;
    void resyncThisDevice(user.notificationEnabled, async () => {
      return (await getPushPublicKey()).publicKey;
    }).catch(() => {
      // 다음에 앱을 열 때 다시 맞춘다.
    });
  }, [user]);

  return null;
}
