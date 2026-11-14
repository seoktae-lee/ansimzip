import type { EasyTextResponse } from "@/types/api";

/** API.md 8-10 POST /easy-texts */
export const easyTextMock: EasyTextResponse = {
  mode: "INTERPRET",
  result: "계약이 끝났으니 더 연장하지 않고 나가달라는 뜻이에요…",
  remainingToday: 9,
};
