import type { DefaulterResponse } from "@/types/api";

/** API.md 8-8 GET /defaulters?name= — [미확정] HUG 실제 응답 확인 후 바뀔 수 있다 */
export const defaulterMock: DefaulterResponse = {
  match: "MATCHED",
  baseDate: "2026-02-28",
  checkedAt: "2026-10-29T14:03:00+09:00",
  items: [{ name: "홍길동", isCorporation: false, age: 54, region: "서울특별시 은평구 불광동" }],
};
