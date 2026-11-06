import { api } from "@/lib/api";
import type { ManualScheduleRequest, ManualScheduleResponse } from "@/types/api";
export const manualScheduleKey = (userId?: number) => ["manual-schedule", userId] as const;
export const getManualSchedule = () => api<ManualScheduleResponse>("/schedule/manual");
export const putManualSchedule = (body: ManualScheduleRequest) =>
  api<ManualScheduleResponse>("/schedule/manual", { method: "PUT", json: body });
