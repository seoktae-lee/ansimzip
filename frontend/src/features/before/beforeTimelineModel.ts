import type { TaskCode, TaskStatus } from "@/types/api";

/** isReady 는 상세 화면이 있는 할 일만 눌러서 들어가게 한다 */
const BEFORE_TASKS = [
  { taskCode: "REGISTRY_BEFORE_CONTRACT", isReady: true },
  { taskCode: "DEPOSIT_RATIO", isReady: false },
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
 * GET /timeline 의 BEFORE 가 연결되기 전까지 템플릿과 브라우저 완료 상태로 그린다 (API.md 8-4).
 * 알 수 없는 저장값은 완료로 보이지 않게 TODO 로 둔다.
 */
export function getBeforeTimeline(stored: StoredStatuses) {
  const statuses = BEFORE_TASKS.map(({ taskCode }) => readStatus(stored?.[taskCode]?.status));
  // 누를 수 있는 할 일을 앞세운다. 준비 중 카드에 "먼저 할 일"이 붙으면 다음 행동이 막힌다.
  const readyIndex = statuses.findIndex(
    (status, index) => status === "TODO" && BEFORE_TASKS[index]?.isReady,
  );
  const currentIndex = readyIndex >= 0 ? readyIndex : statuses.indexOf("TODO");
  const rows: BeforeRow[] = BEFORE_TASKS.map((task, index) => ({
    ...task,
    order: index + 1,
    status: statuses[index] ?? "TODO",
    isCurrent: index === currentIndex,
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

function readStatus(status: unknown): TaskStatus {
  return status === "DONE" || status === "SKIPPED" ? status : "TODO";
}
