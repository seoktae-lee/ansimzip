import { api } from "@/lib/api";
import type { TimelineResponse, TaskCode, TaskStatusResponse, TaskStatus } from "@/types/api";
export const timelineKey = (userId?: number) => ["timeline", userId ?? "guest", "DURING"] as const;
export const getDuringTimeline = (signal?: AbortSignal) =>
  api<TimelineResponse>("/timeline?phase=DURING", { signal });
/** 계약 전 타임라인. 로그인한 사람만 서버에서 읽고, 비로그인은 브라우저 값으로 그린다 (API.md 8-4) */
export const beforeTimelineKey = (userId: number) => ["timeline", userId, "BEFORE"] as const;
export const getBeforeTimelineResponse = (signal?: AbortSignal) =>
  api<TimelineResponse>("/timeline?phase=BEFORE", { signal });
export const putTaskStatus = (code: TaskCode, status: TaskStatus) =>
  api<TaskStatusResponse>(`/tasks/${code}/status`, { method: "PUT", json: { status } });
