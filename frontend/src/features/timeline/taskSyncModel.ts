/** POST /tasks/sync 본문 한 줄 (API.md 8-4). 서버가 모르는 코드·상태는 서버가 건너뛴다 */
export type TaskSyncItem = { taskCode: string; status: string; updatedAt: string };

const MAX_ITEMS = 100;

/**
 * 비로그인 완료 상태(localStorage["ansimzip.tasks"])를 동기화 본문으로 바꾼다. 보낼 것이 없으면 null.
 * 손으로 고쳐졌거나 예전 형식인 값도 있을 수 있어, 모양이 맞는 항목만 고르고 판단은 서버에 맡긴다.
 */
export function taskSyncBody(stored: unknown): { statuses: TaskSyncItem[] } | null {
  if (!stored || typeof stored !== "object" || Array.isArray(stored)) return null;
  const statuses: TaskSyncItem[] = [];
  for (const [taskCode, value] of Object.entries(stored)) {
    if (!value || typeof value !== "object") continue;
    const { status, updatedAt } = value as Record<string, unknown>;
    if (typeof status !== "string" || typeof updatedAt !== "string") continue;
    statuses.push({ taskCode, status, updatedAt });
  }
  return statuses.length === 0 ? null : { statuses: statuses.slice(0, MAX_ITEMS) };
}
