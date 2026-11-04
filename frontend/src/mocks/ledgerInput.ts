import type { AddressItem, AddressSearchResponse } from "@/types/api";
import type { ContractLedgerDraft } from "@/features/tasks/ledgerModel";

/** 실제 검색 결과가 아닌 개발용 주소. 모든 식별 필드는 전달 보존 확인에 사용한다. */
export function previewLedgerAddress(index: number): AddressItem {
  return {
    roadAddress: `서울특별시 동대문구 예시로 ${index}`,
    jibunAddress: `서울특별시 동대문구 예시동 ${index}-1`,
    zipCode: "00000",
    buildingName: "개발 예시 건물",
    admCd: "1123011000",
    sigunguCd: "11230",
    bjdongCd: "11000",
    isMountain: false,
    mainNo: String(index),
    subNo: "1",
    pnu: index === 2 ? null : `11230110001${String(index).padStart(4, "0")}0001`,
    lawdCd: "11230",
    isMultiUnitHousing: true,
  };
}
export const ledgerInputPrefill: ContractLedgerDraft = {
  address: previewLedgerAddress(1),
  dong: "101",
  ho: "301",
  use: "주택",
  exclusiveAreaM2: "29.80",
};
export function ledgerAddressResults(page: number, paginated = false): AddressSearchResponse {
  const totalCount = paginated ? 12 : 2;
  const offset = (page - 1) * 10;
  return {
    totalCount,
    items: Array.from({ length: Math.max(0, Math.min(10, totalCount - offset)) }, (_, i) =>
      previewLedgerAddress(offset + i + 1),
    ),
  };
}
