import { api } from "@/lib/api";
import type { TimelineResponse, TaskCode, TaskStatusResponse, TaskStatus } from "@/types/api";
export const timelineKey = (userId?: number) => ["timeline", userId ?? "guest", "DURING"] as const;
export const getDuringTimeline = (signal?: AbortSignal) =>
  api<TimelineResponse>("/timeline?phase=DURING", { signal });
export const putTaskStatus = (code: TaskCode, status: TaskStatus) =>
  api<TaskStatusResponse>(`/tasks/${code}/status`, { method: "PUT", json: { status } });
