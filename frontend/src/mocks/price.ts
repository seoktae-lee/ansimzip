import type { HousingPriceResponse } from "@/types/api";

/** API.md 8-9 GET /housing-prices */
export const housingPriceMock: HousingPriceResponse = {
  houseType: "VILLA",
  deposit: 200000000,
  officialPrice: 230000000,
  officialPriceStatus: "FOUND",
  officialPriceType: "PUBLIC_HOUSING_PRICE",
  candidates: [],
  baseYear: 2026,
  depositRatio: 87.0,
  trades: {
    from: "2025-11",
    to: "2026-10",
    items: [{ dealDate: "2026-09-14", floor: 4, dealAmount: 295000000, exclusiveArea: 49.93 }],
  },
};
