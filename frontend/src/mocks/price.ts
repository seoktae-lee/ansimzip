import type { HousingPriceResponse } from "@/types/api";

/** API.md 8-9 GET /housing-prices — [미확정] 브이월드·실거래 실제 응답 확인 후 바뀔 수 있다 */
export const housingPriceMock: HousingPriceResponse = {
  houseType: "VILLA",
  deposit: 200000000,
  officialPrice: 230000000,
  officialPriceStatus: "FOUND",
  baseYear: 2026,
  depositRatio: 87.0,
  hugLimitRate: 126.0,
  hugLimit: 289800000,
  trades: {
    from: "2025-11",
    to: "2026-10",
    items: [{ dealDate: "2026-09-14", floor: 4, dealAmount: 295000000, exclusiveArea: 49.93 }],
  },
};
