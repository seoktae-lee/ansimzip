import type { BusinessStatus, BusinessStatusResponse } from "@/types/api";

/** 개발용 결과. 실제 국세청 데이터나 조회 시각이 아니다. */
export function createBusinessPreview(
  status: BusinessStatus,
  businessNumber = "1234567890",
): BusinessStatusResponse {
  return {
    businessNumber,
    status,
    closedDate: status === "CLOSED" ? "2026-08-31" : null,
    checkedAt: "2026-10-20T14:20:00+09:00",
  };
}

export async function lookupBusinessPreview(
  businessNumber: string,
  status: BusinessStatus,
): Promise<BusinessStatusResponse> {
  await new Promise((resolve) => setTimeout(resolve, 600));
  if (businessNumber === "0000000000") throw new Error("Preview connection failure");
  return createBusinessPreview(status, businessNumber);
}
