import type { AddressSearchResponse } from "@/types/api";

/** API.md 8-2 GET /addresses?keyword=이문로 107 */
export const addressSearchMock: AddressSearchResponse = {
  totalCount: 1,
  items: [
    {
      roadAddress: "서울특별시 동대문구 이문로 107",
      jibunAddress: "서울특별시 동대문구 이문동 270",
      zipCode: "02450",
      buildingName: "한국외국어대학교",
      admCd: "1123011000",
      sigunguCd: "11230",
      bjdongCd: "11000",
      isMountain: false,
      mainNo: "270",
      subNo: "0",
      pnu: "1123011000102700000",
      lawdCd: "11230",
      isMultiUnitHousing: false,
    },
  ],
};
