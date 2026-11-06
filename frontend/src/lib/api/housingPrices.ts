// 공시가격 · 보증금 비율 · 같은 건물 실거래 (API.md 8-9). 로그인 없이 된다.
import { useQuery } from "@tanstack/react-query";
import { api } from "@/lib/api";
import type { HousingPriceQuery, HousingPriceResponse } from "@/types/api";

export function getHousingPrices(query: HousingPriceQuery) {
  const params = new URLSearchParams();
  for (const [key, value] of Object.entries(query)) {
    if (value !== undefined && value !== "") params.set(key, String(value));
  }
  return api<HousingPriceResponse>(`/housing-prices?${params}`);
}

/**
 * query 가 null 이면 부르지 않는다. 서버가 실거래를 12달 치 불러오는 무거운 호출이라 자동 재시도하지 않고,
 * 같은 집을 다시 열면 잠깐은 받은 값을 그대로 쓴다. 단, 기관 장애(UNAVAILABLE)는 200 이어도 바로 다시 부를 수 있게
 * 캐시하지 않는다.
 */
export function useHousingPrices(query: HousingPriceQuery | null) {
  return useQuery({
    queryKey: ["housing-prices", query],
    queryFn: () => getHousingPrices(query!),
    enabled: query !== null,
    staleTime: ({ state }) => (state.data?.officialPriceStatus === "UNAVAILABLE" ? 0 : 5 * 60_000),
    retry: false,
  });
}
