import { useEffect, useRef, useState, type FormEvent } from "react";
import { useQueryClient } from "@tanstack/react-query";
import { api, isApiError } from "@/lib/api";
import { meQueryKey, useMe } from "@/lib/api/auth";
import { postOwnerMatch } from "@/lib/api/registry";
import { useLoginSheet } from "@/lib/loginSheet";
import type { FieldErrorReason, MeResponse, OwnerMatchResponse } from "@/types/api";
import { createOwnerReturnSession, type ReturnSessionState } from "./ownerReturnSession";
import { checkOwnerName, ownerNameError, OwnerSessionChanged } from "./identityModel";

/** 같은 대조 API를 써도 화면 사이에 이름·결과를 공유하지 않는다. */
export function useOwnerNameCheck(saving: boolean) {
  const me = useMe();
  const client = useQueryClient();
  const login = useLoginSheet();
  const [name, setName] = useState("");
  const [result, setResult] = useState<OwnerMatchResponse | null>(null);
  const [pending, setPending] = useState(false);
  const [failed, setFailed] = useState(false);
  const [fieldError, setFieldError] = useState<FieldErrorReason>();
  const current = useRef<AbortController | null>(null);
  const mounted = useRef(false);
  const owner = me.data?.id ?? null;
  const [sessionState, setSessionState] = useState<ReturnSessionState>("ready");
  const returned = useRef<ReturnType<typeof createOwnerReturnSession> | null>(null);

  useEffect(() => {
    mounted.current = true;
    const guard = createOwnerReturnSession({
      owner,
      load: loadSession,
      cancelPending: () => {
        current.current?.abort();
        current.current = null;
        setPending(false);
        setFailed(false);
      },
      onState: setSessionState,
      onChanged: (session) => {
        setName("");
        setResult(null);
        setFieldError(undefined);
        client.setQueryData(meQueryKey, session);
        if (!session) login.open();
      },
    });
    returned.current = guard;
    setSessionState("ready");
    const onReturn = () => {
      void guard.refresh();
    };
    const onVisible = () => {
      if (document.visibilityState === "visible") onReturn();
    };
    const onPageShow = (event: PageTransitionEvent) => {
      if (event.persisted) onReturn();
    };
    window.addEventListener("focus", onReturn);
    document.addEventListener("visibilitychange", onVisible);
    window.addEventListener("pageshow", onPageShow);
    return () => {
      mounted.current = false;
      guard.dispose();
      returned.current = null;
      current.current?.abort();
      current.current = null;
      window.removeEventListener("focus", onReturn);
      document.removeEventListener("visibilitychange", onVisible);
      window.removeEventListener("pageshow", onPageShow);
    };
  }, [owner, client, login]);

  async function submit(event: FormEvent) {
    event.preventDefault();
    if (current.current || saving || !returned.current?.isReady()) return;
    const invalid = ownerNameError(name);
    setFieldError(invalid);
    if (invalid) return;
    if (!me.data) {
      login.open();
      return;
    }
    const owner = me.data.id;
    const controller = new AbortController();
    current.current = controller;
    setPending(true);
    setResult(null);
    setFailed(false);
    const timer = setTimeout(() => controller.abort(new Error("Owner check timed out")), 15000);
    try {
      const value = await checkOwnerName(
        name,
        owner,
        {
          session: loadSession,
          match: postOwnerMatch,
        },
        controller.signal,
      );
      if (
        mounted.current &&
        current.current === controller &&
        client.getQueryData<MeResponse | null>(meQueryKey)?.id === owner
      )
        setResult(value);
    } catch (error) {
      if (!mounted.current || current.current !== controller) return;
      if (error instanceof OwnerSessionChanged) {
        setName("");
        client.setQueryData(meQueryKey, error.current);
        if (!error.current) login.open();
      } else if (isApiError(error, "AUTH_REQUIRED")) {
        setName("");
        client.setQueryData(meQueryKey, null);
        login.open();
      } else if (isApiError(error, "VALIDATION_FAILED") && error.fieldError("name")) {
        setFieldError(error.fieldError("name"));
      } else setFailed(true);
    } finally {
      clearTimeout(timer);
      if (mounted.current && current.current === controller) {
        current.current = null;
        setPending(false);
      }
    }
  }

  function changeName(value: string) {
    current.current?.abort();
    current.current = null;
    setName(value);
    setResult(null);
    setPending(false);
    setFailed(false);
    setFieldError(undefined);
  }
  return {
    name,
    result,
    pending,
    failed,
    fieldError,
    loggedIn: !!me.data,
    sessionState,
    blocked: sessionState !== "ready",
    canComplete: () => returned.current?.isReady() === true,
    recheckSession: () => {
      void returned.current?.refresh();
    },
    submit,
    changeName,
    reset: () => changeName(""),
    openLogin: () => login.open(),
  };
}

async function loadSession(signal: AbortSignal): Promise<MeResponse | null> {
  try {
    return await api<MeResponse>("/me", { signal, silentAuth: true, cache: "no-store" });
  } catch (error) {
    if (isApiError(error, "AUTH_REQUIRED")) return null;
    throw error;
  }
}
