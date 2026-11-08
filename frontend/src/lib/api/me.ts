// 내 정보 수정 · 탈퇴 (API.md 8-1 PATCH /me · DELETE /me). GET /me 는 석태 auth.ts 에 있다.
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { api } from "@/lib/api";
import { meQueryKey } from "@/lib/api/auth";
import type { MeResponse, UpdateMeRequest } from "@/types/api";

export function updateMe(body: UpdateMeRequest) {
  return api<MeResponse>("/me", { method: "PATCH", json: body });
}

export function deleteMe() {
  return api<void>("/me", { method: "DELETE" });
}

/** 성공하면 서버가 돌려준 값으로 /me 캐시를 바로 바꾼다(다시 부르지 않는다) */
export function useUpdateMe() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: updateMe,
    onSuccess: (me) => client.setQueryData(meQueryKey, me),
  });
}
