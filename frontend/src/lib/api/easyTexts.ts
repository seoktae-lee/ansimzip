// 쉬운 말 (API.md 8-10). 로그인한 사람만, 하루 10회.
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { api } from "@/lib/api";
import type { EasyTextRequest, EasyTextResponse, EasyTextUsageResponse } from "@/types/api";

export const easyUsageQueryKey = ["easy-texts", "usage"] as const;

export function convertEasyText(body: EasyTextRequest) {
  return api<EasyTextResponse>("/easy-texts", { method: "POST", json: body });
}

export function useEasyUsage(enabled: boolean) {
  return useQuery({
    queryKey: easyUsageQueryKey,
    queryFn: () => api<EasyTextUsageResponse>("/easy-texts/usage"),
    enabled,
    staleTime: 0,
  });
}

/** 성공하면 남은 횟수를 응답 값으로 바로 바꾸고, 실패하면 서버 값을 다시 읽는다 */
export function useConvertEasyText() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: convertEasyText,
    onSuccess: (response) =>
      client.setQueryData<EasyTextUsageResponse>(easyUsageQueryKey, (old) =>
        old ? { ...old, remainingToday: response.remainingToday } : old,
      ),
    onError: () => void client.invalidateQueries({ queryKey: easyUsageQueryKey }),
  });
}
