// 로그인 · 내 정보 (API.md 8-1). PATCH /me · DELETE /me 는 동규형 user 도메인이라 lib/api/me.ts 에 따로 둔다.
import { useQuery } from "@tanstack/react-query";
import { api, isApiError } from "@/lib/api";
import { forgetThisDevice } from "@/features/notifications/pushDevice";
import type { DevLoginRequest, MeResponse } from "@/types/api";

export const meQueryKey = ["me"] as const;

/** 로그인 안 했으면 null. 401 은 에러가 아니라 "비로그인"이라는 답이다 */
export async function getMe(): Promise<MeResponse | null> {
  try {
    return await api<MeResponse>("/me", { silentAuth: true });
  } catch (e) {
    if (isApiError(e, "AUTH_REQUIRED")) return null;
    throw e;
  }
}

export function useMe(options: { staleTime?: number; refetchOnWindowFocus?: boolean } = {}) {
  return useQuery({ queryKey: meQueryKey, queryFn: getMe, staleTime: 5 * 60_000, ...options });
}

/** 카카오 로그인 페이지로 이동. 끝나면 서버가 redirect 경로로 돌려보낸다 */
export function kakaoLoginUrl(redirect: string) {
  return `/api/v1/auth/kakao/login?redirect=${encodeURIComponent(redirect)}`;
}

export function googleLoginUrl(redirect: string) {
  return `/api/v1/auth/google/login?redirect=${encodeURIComponent(redirect)}`;
}

/** local 프로필 백엔드에서만 된다 */
export function devLogin(body: DevLoginRequest) {
  return api<void>("/auth/dev-login", { method: "POST", json: body });
}

/** 세션이 살아 있을 때 이 기기 푸시 구독부터 지운다(공용 기기에서 이전 사용자 할 일 이름이 뜨지 않게) */
export async function logout() {
  await forgetThisDevice();
  return api<void>("/auth/logout", { method: "POST" });
}
