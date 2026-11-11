import { api } from "@/lib/api";
import type {
  IsoDate,
  TimelineResponse,
  TaskCode,
  TaskStatusResponse,
  TaskStatus,
} from "@/types/api";
import type { TaskSyncItem } from "@/features/timeline/taskSyncModel";
export const timelineKey = (userId?: number) => ["timeline", userId ?? "guest", "DURING"] as const;
export const getDuringTimeline = (signal?: AbortSignal) =>
  api<TimelineResponse>("/timeline?phase=DURING", { signal });
/** 계약 전 타임라인. 로그인한 사람만 서버에서 읽고, 비로그인은 브라우저 값으로 그린다 (API.md 8-4) */
export const beforeTimelineKey = (userId: number) => ["timeline", userId, "BEFORE"] as const;
export const getBeforeTimelineResponse = (signal?: AbortSignal) =>
  api<TimelineResponse>("/timeline?phase=BEFORE", { signal });
/**
 * 계약 후 타임라인. 비로그인도 서버가 템플릿(적용 대상 · 날짜 null)을 준다.
 * foreigner 는 비로그인일 때만 서버가 읽어서 키에도 넣는다 (로그인이면 users.is_foreigner)
 */
export const afterTimelineKey = (userId: number | undefined, foreigner: boolean) =>
  ["timeline", userId ?? "guest", "AFTER", userId === undefined && foreigner] as const;
export const getAfterTimelineResponse = (foreigner: boolean, signal?: AbortSignal) =>
  api<TimelineResponse>(`/timeline?phase=AFTER&foreigner=${foreigner}`, {
    signal,
    silentAuth: true,
  });
/** doneDate 는 전입신고 · 체류지 변경신고를 DONE 으로 할 때만 (실제 신고한 날, API.md 8-4) */
export const putTaskStatus = (code: TaskCode, status: TaskStatus, doneDate?: IsoDate) =>
  api<TaskStatusResponse>(`/tasks/${code}/status`, {
    method: "PUT",
    json: doneDate ? { status, doneDate } : { status },
  });
/** 로그인 직후 한 번. 세션이 끊겼으면 로그인 시트를 띄우지 않고 다음 기회에 다시 보낸다 */
export const syncTasks = (body: { statuses: TaskSyncItem[] }) =>
  api<TimelineResponse>("/tasks/sync", { method: "POST", json: body, silentAuth: true });
