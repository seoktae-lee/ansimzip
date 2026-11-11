// 계약 후 타임라인 규칙. 화면 없이 테스트한다 (tests/after.test.mjs).
// 날짜 · D-Day · 적용 대상은 서버가 계산한다(API.md 5-1). 여기서는 고르고 줄 세우기만 한다.
import type { IsoDate, IsoDateTime, TaskCode, TaskStatus, TimelineTask } from "@/types/api";

export const AFTER_TASK_CODES = [
  "REGISTRY_BEFORE_BALANCE",
  "MOVE_IN_REPORT",
  "LEASE_REPORT",
  "REGISTRY_AFTER_MOVE_IN",
  "DEPOSIT_GUARANTEE",
  "RESIDENCE_CHANGE_REPORT",
] as const satisfies readonly TaskCode[];

export type AfterTaskCode = (typeof AFTER_TASK_CODES)[number];

/** 등기부를 다시 올리는 할 일(잔금 전 · 전입 다음 날). 링크형 상세가 아니라 등기부 화면(RegistryRecheckPage)을 쓴다 */
export const RECHECK_CODES = ["REGISTRY_BEFORE_BALANCE", "REGISTRY_AFTER_MOVE_IN"] as const;
export type RecheckCode = (typeof RECHECK_CODES)[number];
export type LinkTaskCode = Exclude<AfterTaskCode, RecheckCode>;

export function isRecheckCode(code: string): code is RecheckCode {
  return (RECHECK_CODES as readonly string[]).includes(code);
}

/** 상세 화면이 있는 할 일 */
const READY: ReadonlySet<AfterTaskCode> = new Set(AFTER_TASK_CODES);

/** 신고한 날(doneDate)을 같이 보낼 수 있는 할 일. 외국인은 체류지 변경신고가 전입신고를 갈음한다 */
export const REPORT_CODES = ["MOVE_IN_REPORT", "RESIDENCE_CHANGE_REPORT"] as const;
export type ReportCode = (typeof REPORT_CODES)[number];

export function isAfterTaskCode(code: string): code is AfterTaskCode {
  return (AFTER_TASK_CODES as readonly string[]).includes(code);
}

export function isReportCode(code: string): code is ReportCode {
  return (REPORT_CODES as readonly string[]).includes(code);
}

type StoredStatuses = Partial<Record<TaskCode, { status?: unknown }>> | null;

export type AfterRow = TimelineTask & {
  /** 적용 대상 안에서의 순번. 상세 상단 "계약 후 · 2/4" */
  position: number;
  isReady: boolean;
  isCurrent: boolean;
};

/**
 * 서버 tasks 에서 적용 대상만 order 순으로 남긴다 (isApplicable false 는 화면에서 숨김, API.md 8-4).
 * 코드 목록으로 거르지 않는다: 석태 #170 이 계약 후 1번(잔금 전 등기부)을 더하면 그대로 보여야 한다.
 * 상세가 없는 코드는 "준비 중"으로 그린다.
 * guestStored 가 있으면 비로그인이라 서버 상태 대신 브라우저 완료 상태로 덮는다. 알 수 없는 값은 TODO.
 */
export function getAfterTimeline(tasks: readonly TimelineTask[], guestStored?: StoredStatuses) {
  const applicable = tasks
    .filter((task) => task.isApplicable)
    .toSorted((a, b) => a.order - b.order);
  const statuses = applicable.map((task) =>
    guestStored === undefined ? task.status : readStatus(guestStored?.[task.taskCode]?.status),
  );
  // 누를 수 있는 할 일만 "지금 할 일"로 강조한다. 준비 중 카드가 강조되면 다음 행동이 막힌다
  const currentIndex = applicable.findIndex(
    (task, index) => statuses[index] === "TODO" && isReady(task.taskCode),
  );
  const rows: AfterRow[] = applicable.map((task, index) => ({
    ...task,
    status: statuses[index] ?? "TODO",
    position: index + 1,
    isReady: isReady(task.taskCode),
    isCurrent: index === currentIndex,
  }));
  return {
    rows,
    doneCount: rows.filter((row) => row.status === "DONE").length,
    totalCount: rows.length,
    /** 전입신고(외국인은 체류지 변경신고)를 끝내고 신고한 날을 넣었을 때만 서버가 준다 */
    effectiveAt: rows.find((row) => isReportCode(row.taskCode))?.effectiveAt ?? null,
  };
}

function isReady(code: string): boolean {
  return (READY as ReadonlySet<string>).has(code);
}

function readStatus(status: unknown): TaskStatus {
  return status === "DONE" || status === "SKIPPED" ? status : "TODO";
}

/** "2026-11-29T00:00:00+09:00" → "2026-11-29". 효력 시작은 늘 0시라 날짜만 쓴다 */
export function effectiveDate(effectiveAt: IsoDateTime): IsoDate {
  return effectiveAt.slice(0, 10);
}

/** 서울 기준 오늘. 신고한 날 입력칸의 최댓값(서버도 미래 날짜는 400) */
export function seoulToday(now: Date = new Date()): IsoDate {
  return new Intl.DateTimeFormat("en-CA", { timeZone: "Asia/Seoul" }).format(now);
}

/** 신고한 날 입력값 확인. 빈 값은 "날짜 없이 완료"라 통과 */
export function checkDoneDate(
  value: string,
  today: IsoDate,
): "INVALID_FORMAT" | "OUT_OF_RANGE" | undefined {
  if (!value) return undefined;
  if (!/^\d{4}-\d{2}-\d{2}$/.test(value)) return "INVALID_FORMAT";
  const date = new Date(`${value}T00:00:00Z`);
  if (Number.isNaN(date.getTime()) || date.toISOString().slice(0, 10) !== value)
    return "INVALID_FORMAT";
  return value > today ? "OUT_OF_RANGE" : undefined;
}

/** 올해가 아닌 날짜는 연도를 붙인다. 반환보증 기한처럼 1년 뒤 날짜가 "11.8"로만 보이면 오늘로 착각한다 */
export function withYear(date: IsoDate, today: IsoDate, label: string): string {
  return date.slice(0, 4) === today.slice(0, 4) ? label : `${date.slice(0, 4)}.${label}`;
}
