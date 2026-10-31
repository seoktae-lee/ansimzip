import { createContext, useContext } from "react";

export type LoginSheetControl = { open: () => void; close: () => void };

export const LoginSheetContext = createContext<LoginSheetControl | null>(null);

/** 로그인이 필요한 버튼에서 직접 시트를 열 때. 401 응답이면 api.ts 가 알아서 연다 */
export function useLoginSheet(): LoginSheetControl {
  const ctx = useContext(LoginSheetContext);
  if (!ctx) throw new Error("LoginSheetProvider 안에서만 쓸 수 있다");
  return ctx;
}
