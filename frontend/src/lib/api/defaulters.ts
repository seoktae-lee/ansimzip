// 상습 채무불이행자 명단 조회 (API.md 8-8).
import { useQuery } from "@tanstack/react-query";
import { api } from "@/lib/api";
import type { DefaulterResponse } from "@/types/api";

export function getDefaulters(name: string) {
  return api<DefaulterResponse>(`/defaulters?${new URLSearchParams({ name })}`);
}

/**
 * name 이 null 이면 부르지 않는다. 이름을 저장하지 않는 화면이라 쿼리 캐시에도 남기지 않고,
 * HUG 호출이 최대 10초라 자동 재시도하지 않는다.
 */
export function useDefaulters(name: string | null) {
  return useQuery({
    queryKey: ["defaulters", name],
    queryFn: () => getDefaulters(name ?? ""),
    enabled: name !== null,
    staleTime: 0,
    gcTime: 0,
    retry: false,
  });
}
