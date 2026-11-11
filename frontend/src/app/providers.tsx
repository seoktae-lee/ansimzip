import { useSearchParams } from "react-router";
import { useEffect, useMemo, useState, type ReactNode } from "react";
import { QueryClientProvider } from "@tanstack/react-query";
import { LoginSheet } from "@/components/app/LoginSheet";
import { setAuthRequiredHandler } from "@/lib/api";
import { LoginSheetContext } from "@/lib/loginSheet";
import { queryClient } from "@/lib/queryClient";
import { loginFailureNotice } from "@/features/auth/loginModel";

export function QueryProvider({ children }: { children: ReactNode }) {
  return <QueryClientProvider client={queryClient}>{children}</QueryClientProvider>;
}

/** 로그인 시트를 앱에 하나만 두고, 401 이 오면 어느 화면에서든 열리게 api.ts 에 연결한다. 라우터 안에 둔다(현재 경로가 필요) */
export function LoginSheetProvider({ children }: { children: ReactNode }) {
  const [open, setOpen] = useState(false);
  const [params, setParams] = useSearchParams();
  const failureNotice = loginFailureNotice(params.get("loginError"));
  const control = useMemo(
    () => ({
      open: () => {
        setOpen(true);
      },
      close: () => {
        setOpen(false);
      },
    }),
    [],
  );

  useEffect(() => {
    setAuthRequiredHandler(control.open);
    return () => setAuthRequiredHandler(null);
  }, [control]);

  return (
    <LoginSheetContext.Provider value={control}>
      {children}
      <LoginSheet
        open={open || Boolean(failureNotice)}
        notice={failureNotice}
        onOpenChange={(value) => {
          setOpen(value);
          if (!value && failureNotice) {
            const next = new URLSearchParams(params);
            next.delete("loginError");
            setParams(next, { replace: true });
          }
        }}
      />
    </LoginSheetContext.Provider>
  );
}
