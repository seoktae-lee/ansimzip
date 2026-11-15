import type { IsoDate, TaskCode, TimelineEvent, TimelineTask } from "@/types/api";

export const DURING_TASK_CODES = [
  "LANDLORD_IDENTITY",
  "PROXY_CHECK",
  "AGENT_LICENSE",
  "CONTRACT_LEDGER_MATCH",
  "STANDARD_CLAUSE",
] as const satisfies readonly TaskCode[];

export type TimelineBoundary = { date: IsoDate | null; dDay: number | null };

/** 조회 연결 때 계약 날짜와 GET /timeline 응답을 이 화면에 전달한다. D-Day는 서버 값이다. */
export type DuringTimelineData = {
  contract: TimelineBoundary;
  balance: TimelineBoundary;
  tasks: TimelineTask[];
  events: TimelineEvent[];
};

/** 첫 화면에는 날짜를 꾸며 넣지 않고, 계약 중 할 일 템플릿만 표시한다. */
export function createEmptyDuringTimeline(): DuringTimelineData {
  return {
    contract: { date: null, dDay: null },
    balance: { date: null, dDay: null },
    tasks: DURING_TASK_CODES.map((taskCode, index) => ({
      taskCode,
      order: index + 1,
      status: "TODO",
      isApplicable: true,
      dueDate: null,
      dDay: null,
      deadline: null,
      effectiveAt: null,
      registryCheckId: null,
    })),
    events: [],
  };
}

export function getDuringProgress(tasks: TimelineTask[]) {
  const applicable = tasks
    .filter((task) => task.isApplicable)
    .toSorted((a, b) => a.order - b.order);
  const doneCount = applicable.filter((task) => task.status === "DONE").length;
  return {
    tasks: applicable,
    doneCount,
    totalCount: applicable.length,
    nextTask: applicable.find((task) => task.status === "TODO") ?? null,
    // 나중에 하기로 한 항목을 모두 확인한 것으로 표시하지 않는다.
    isComplete: applicable.length > 0 && doneCount === applicable.length,
  };
}

/** 같은 날짜의 일정은 시각순. 날짜뿐인 일정은 그날 맨 앞에 표시한다. */
export function groupTimelineEvents(events: TimelineEvent[]) {
  const groups = new Map<IsoDate, TimelineEvent[]>();
  const sorted = [...events].sort(
    (a, b) => a.date.localeCompare(b.date) || (a.time ?? "").localeCompare(b.time ?? ""),
  );
  for (const event of sorted) {
    const group = groups.get(event.date) ?? [];
    group.push(event);
    groups.set(event.date, group);
  }
  return groups;
}

/** ISO 날짜의 요일만 표시한다. 사용자 기기 시간대로 날짜가 바뀌지 않게 고정한다. */
export function formatTimelineDate(date: IsoDate, language: string) {
  const instant = new Date(`${date}T00:00:00+09:00`);
  if (!language.startsWith("ko")) {
    return new Intl.DateTimeFormat(language, {
      month: "numeric",
      day: "numeric",
      weekday: "short",
      timeZone: "Asia/Seoul",
    }).format(instant);
  }
  const [, month, day] = date.split("-");
  const weekday = new Intl.DateTimeFormat(language, {
    weekday: "short",
    timeZone: "Asia/Seoul",
  }).format(instant);
  return `${Number(month)}.${Number(day)}(${weekday})`;
}
