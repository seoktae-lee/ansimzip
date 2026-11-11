import type { MeResponse } from "../../types/api.ts";

export type ReturnSessionState = "ready" | "checking" | "failed" | "changed";
type Options = {
  owner: number | null;
  load: (signal: AbortSignal) => Promise<MeResponse | null>;
  cancelPending: () => void;
  onState: (state: ReturnSessionState) => void;
  onChanged: (current: MeResponse | null) => void;
  timeoutMs?: number;
};

/** 외부 원본을 보고 돌아와도 같은 계정의 확인 결과는 건드리지 않는다. */
export function createOwnerReturnSession(options: Options) {
  let active = true;
  let current: AbortController | null = null;
  let state: ReturnSessionState = "ready";
  function update(value: ReturnSessionState) {
    state = value;
    options.onState(value);
  }
  async function refresh() {
    if (!active) return;
    current?.abort();
    const controller = new AbortController();
    current = controller;
    options.cancelPending();
    update("checking");
    const timer = setTimeout(() => controller.abort(), options.timeoutMs ?? 15000);
    let onAbort: () => void = () => {};
    try {
      // 취소를 따르지 않는 느린 응답도 제한시간 뒤 화면을 잠근 채 기다리지 않는다.
      const aborted = new Promise<never>((_, reject) => {
        onAbort = () => reject(new Error("Session check cancelled"));
        controller.signal.addEventListener("abort", onAbort, { once: true });
      });
      const session = await Promise.race([options.load(controller.signal), aborted]);
      if (!active || current !== controller) return;
      if ((session?.id ?? null) !== options.owner) {
        update("changed");
        options.onChanged(session);
      } else update("ready");
    } catch {
      if (active && current === controller) update("failed");
    } finally {
      clearTimeout(timer);
      controller.signal.removeEventListener("abort", onAbort);
      if (current === controller) current = null;
    }
  }
  return {
    refresh,
    isReady: () => active && state === "ready",
    dispose: () => {
      active = false;
      current?.abort();
      current = null;
    },
  };
}
