// 주소 검색 (API.md 8-2). 모든 주소 입력 화면이 같이 쓴다.
import { keepPreviousData, useQuery } from "@tanstack/react-query";
import { api } from "@/lib/api";
import type { AddressSearchResponse } from "@/types/api";

export function searchAddresses(keyword: string, page = 1, size = 10) {
  const q = new URLSearchParams({ keyword, page: String(page), size: String(size) });
  return api<AddressSearchResponse>(`/addresses?${q}`);
}

/** 2자 미만이면 부르지 않는다. 입력이 바뀌는 동안 이전 결과를 유지해 목록이 깜빡이지 않게 */
export function useAddressSearch(keyword: string, page = 1) {
  const trimmed = keyword.trim();
  return useQuery({
    queryKey: ["addresses", trimmed, page],
    queryFn: () => searchAddresses(trimmed, page),
    enabled: trimmed.length >= 2,
    placeholderData: keepPreviousData,
    staleTime: 10 * 60_000,
  });
}
