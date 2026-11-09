import { api } from "@/lib/api";
import type { TimelineResponse, TaskCode, TaskStatusResponse, TaskStatus } from "@/types/api";
import type { TaskSyncItem } from "@/features/timeline/taskSyncModel";
export const timelineKey = (userId?: number) => ["timeline", userId ?? "guest", "DURING"] as const;
export const getDuringTimeline = (signal?: AbortSignal) =>
  api<TimelineResponse>("/timeline?phase=DURING", { signal });
/** 계약 전 타임라인. 로그인한 사람만 서버에서 읽고, 비로그인은 브라우저 값으로 그린다 (API.md 8-4) */
export const beforeTimelineKey = (userId: number) => ["timeline", userId, "BEFORE"] as const;
export const getBeforeTimelineResponse = (signal?: AbortSignal) =>
  api<TimelineResponse>("/timeline?phase=BEFORE", { signal });
export const putTaskStatus = (code: TaskCode, status: TaskStatus) =>
  api<TaskStatusResponse>(`/tasks/${code}/status`, { method: "PUT", json: { status } });
/** 로그인 직후 한 번. 세션이 끊겼으면 로그인 시트를 띄우지 않고 다음 기회에 다시 보낸다 */
export const syncTasks = (body: { statuses: TaskSyncItem[] }) =>
  api<TimelineResponse>("/tasks/sync", { method: "POST", json: body, silentAuth: true });
