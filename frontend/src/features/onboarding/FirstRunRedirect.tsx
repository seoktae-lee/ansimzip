import { Navigate } from "react-router";
import { useMe } from "@/lib/api/auth";
import { readStorage } from "@/lib/storage";
import { firstRunTarget } from "./onboardingModel";

/**
 * 첫 화면("/"): 처음 온 사람은 온보딩, 고른 적이 있거나 다른 기기에서 온보딩을 마친 회원은 타임라인.
 * 로그인 확인이 끝날 때까지는 아무것도 그리지 않는다(온보딩이 잠깐 보였다 사라지지 않게).
 */
export function FirstRunRedirect() {
  const stored = readStorage("profile");
  const me = useMe();
  const target = firstRunTarget(stored, { isPending: me.isPending, data: me.data });
  return target ? <Navigate to={target} replace /> : null;
}
