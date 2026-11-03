import { api } from "@/lib/api";
import type { TimelineResponse, TaskCode, TaskStatusResponse, TaskStatus } from "@/types/api";
import type { TaskSyncItem } from "@/features/timeline/taskSyncModel";
export const timelineKey = (userId?: number) => ["timeline", userId ?? "guest", "DURING"] as const;
export const getDuringTimeline = (signal?: AbortSignal) =>
  api<TimelineResponse>("/timeline?phase=DURING", { signal });
export const putTaskStatus = (code: TaskCode, status: TaskStatus) =>
  api<TaskStatusResponse>(`/tasks/${code}/status`, { method: "PUT", json: { status } });
/** 로그인 직후 한 번. 세션이 끊겼으면 로그인 시트를 띄우지 않고 다음 기회에 다시 보낸다 */
export const syncTasks = (body: { statuses: TaskSyncItem[] }) =>
  api<TimelineResponse>("/tasks/sync", { method: "POST", json: body, silentAuth: true });
