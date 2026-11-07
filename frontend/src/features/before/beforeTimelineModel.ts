import type { TaskCode, TaskStatus } from "@/types/api";

/** isReady 는 상세 화면이 있는 할 일만 눌러서 들어가게 한다 */
const BEFORE_TASKS = [
  { taskCode: "REGISTRY_BEFORE_CONTRACT", isReady: true },
  { taskCode: "DEPOSIT_RATIO", isReady: true },
  { taskCode: "RENT_CONVERSION", isReady: false },
  { taskCode: "DEFAULTER_LIST", isReady: true },
  { taskCode: "LANDLORD_TAX", isReady: false },
] as const satisfies readonly { taskCode: TaskCode; isReady: boolean }[];

type BeforeTaskCode = (typeof BEFORE_TASKS)[number]["taskCode"];
type StoredStatuses = Partial<Record<TaskCode, { status: TaskStatus }>> | null;

export type BeforeRow = {
  taskCode: BeforeTaskCode;
  order: number;
  status: TaskStatus;
  isReady: boolean;
  isCurrent: boolean;
};

/**
 * 순서·상세 화면 여부는 이 템플릿이 정하고, 상태만 바깥에서 받는다 (API.md 8-4).
 * 비로그인은 브라우저 완료 상태, 로그인은 GET /timeline?phase=BEFORE 의 tasks 를 statusesFromServer 로 바꿔 넣는다.
 * 알 수 없는 저장값은 완료로 보이지 않게 TODO 로 둔다.
 */
export function getBeforeTimeline(stored: StoredStatuses) {
  const statuses = BEFORE_TASKS.map(({ taskCode }) => readStatus(stored?.[taskCode]?.status));
  // 누를 수 있는 할 일만 앞세운다. 준비 중 카드에 "먼저 할 일"이 붙으면 다음 행동이 막히므로, 없으면 강조하지 않는다.
  const readyIndex = statuses.findIndex(
    (status, index) => status === "TODO" && BEFORE_TASKS[index]?.isReady,
  );
  const rows: BeforeRow[] = BEFORE_TASKS.map((task, index) => ({
    ...task,
    order: index + 1,
    status: statuses[index] ?? "TODO",
    isCurrent: index === readyIndex,
  }));
  const doneCount = statuses.filter((status) => status === "DONE").length;
  return { rows, doneCount, totalCount: rows.length };
}

/** 상세 화면 상단 "계약 전 · 4/5". 항목이 바뀌어도 번호가 어긋나지 않게 목록에서 계산한다 */
export function getBeforePosition(taskCode: BeforeTaskCode) {
  return {
    phase: "BEFORE" as const,
    order: BEFORE_TASKS.findIndex((task) => task.taskCode === taskCode) + 1,
    total: BEFORE_TASKS.length,
  };
}

/** 서버 tasks 를 브라우저 저장값과 같은 모양으로. 템플릿에 없는 코드는 getBeforeTimeline 이 무시한다 */
export function statusesFromServer(
  tasks: readonly { taskCode: TaskCode; status: TaskStatus }[],
): StoredStatuses {
  return Object.fromEntries(tasks.map(({ taskCode, status }) => [taskCode, { status }]));
}

/** 비로그인 완료 저장(localStorage["ansimzip.tasks"]). 로그인 직후 POST /tasks/sync 가 이 값을 옮긴다 */
export function withStoredStatus<T extends object>(
  stored: T | null,
  taskCode: BeforeTaskCode,
  status: TaskStatus,
  now: Date,
) {
  return { ...stored, [taskCode]: { status, updatedAt: now.toISOString() } };
}

function readStatus(status: unknown): TaskStatus {
  return status === "DONE" || status === "SKIPPED" ? status : "TODO";
}

/**
 * 완료를 누를 때 저장할 계정. null 이면 비로그인이 확정된 것이라 브라우저에 남긴다.
 * cached 가 undefined 면 /me 를 아직 모르는 것(조회 중·조회 실패)이라 비로그인으로 넘겨짚지 않고 load 로 확인한다.
 * load 가 실패하면 그대로 던져서 화면이 "다시 시도"를 보여 주게 한다.
 */
export async function resolveTaskOwner(
  cached: { id: number } | null | undefined,
  load: () => Promise<{ id: number } | null>,
): Promise<number | null> {
  const me = cached === undefined ? await load() : cached;
  return me === null ? null : me.id;
}
