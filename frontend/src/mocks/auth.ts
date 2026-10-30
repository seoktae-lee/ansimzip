import type { MeResponse } from "@/types/api";

/** API.md 8-1 GET /me */
export const meMock: MeResponse = {
  id: 12,
  nickname: "석태",
  isForeigner: false,
  language: "ko",
  notificationEnabled: true,
  onboardedAt: "2026-11-02T10:00:00+09:00",
  createdAt: "2026-11-02T10:00:00+09:00",
};
