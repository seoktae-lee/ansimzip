import { useEffect, useRef, useState, type FormEvent } from "react";
import { useQueryClient } from "@tanstack/react-query";
import { api, isApiError } from "@/lib/api";
import { meQueryKey, useMe } from "@/lib/api/auth";
import { postOwnerMatch } from "@/lib/api/registry";
import { useLoginSheet } from "@/lib/loginSheet";
import type { FieldErrorReason, MeResponse, OwnerMatchResponse } from "@/types/api";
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

  useEffect(() => {
    mounted.current = true;
    function onFocus() {
      current.current?.abort();
      current.current = null;
      setResult(null);
      setPending(false);
      setFailed(false);
    }
    window.addEventListener("focus", onFocus);
    return () => {
      mounted.current = false;
      current.current?.abort();
      current.current = null;
      window.removeEventListener("focus", onFocus);
    };
  }, []);

  async function submit(event: FormEvent) {
    event.preventDefault();
    if (current.current || saving) return;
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
          session: async (signal) => {
            try {
              return await api<MeResponse>("/me", { signal, silentAuth: true, cache: "no-store" });
            } catch (error) {
              if (isApiError(error, "AUTH_REQUIRED")) return null;
              throw error;
            }
          },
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
    submit,
    changeName,
    reset: () => changeName(""),
    openLogin: () => login.open(),
  };
}
