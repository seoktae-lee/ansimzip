import { createEmptyDuringTimeline, type DuringTimelineData } from "@/features/timeline/model";

/** 석태 담당 PDF 1·7·7-1을 확인하는 개발 전용 데이터. 실제 타임라인에서는 불러오지 않는다. */
export function createDuringPreview(
  state:
    | "empty"
    | "progress"
    | "complete"
    | "skipped"
    | "identityDone"
    | "identitySkipped"
    | "proxySkipped"
    | "proxyDone"
    | "agentReady"
    | "agentDone"
    | "agentSkipped",
  identityStatus: DuringTimelineData["tasks"][number]["status"] = "TODO",
  proxyStatus: DuringTimelineData["tasks"][number]["status"] = "TODO",
) {
  const data = createEmptyDuringTimeline();
  if (state === "empty") return data;

  const complete = state === "complete";
  function taskStatus(index: number): DuringTimelineData["tasks"][number]["status"] {
    if (state === "agentReady" || state === "agentDone" || state === "agentSkipped") {
      if (index === 0) return identityStatus;
      if (index === 1) return proxyStatus;
      return index === 2
        ? state === "agentDone"
          ? "DONE"
          : state === "agentSkipped"
            ? "SKIPPED"
            : "TODO"
        : "TODO";
    }
    if (state === "proxySkipped" || state === "proxyDone") {
      if (index === 0) return identityStatus;
      return index === 1 ? (state === "proxyDone" ? "DONE" : "SKIPPED") : "TODO";
    }
    if (state === "identityDone" || state === "identitySkipped") {
      return index === 0 ? (state === "identityDone" ? "DONE" : "SKIPPED") : "TODO";
    }
    if (complete || index < 2) return "DONE";
    return state === "skipped" ? "SKIPPED" : "TODO";
  }
  const preview: DuringTimelineData = {
    contract: { date: "2026-10-20", dDay: 0 },
    balance: { date: "2026-10-30", dDay: 10 },
    tasks: data.tasks.map((task, index) => ({
      ...task,
      dueDate: "2026-10-20",
      dDay: 0,
      status: taskStatus(index),
    })),
    events: [
      {
        id: "EVENT:1",
        eventType: "OTHER",
        source: "USER",
        title: "등기부 확인",
        date: "2026-10-20",
        time: null,
        dDay: 0,
        flag: null,
      },
      {
        id: "CONTRACT:DOWN_PAYMENT",
        eventType: "DOWN_PAYMENT",
        source: "CONTRACT",
        title: null,
        date: "2026-10-20",
        time: "14:00",
        dDay: 0,
        flag: null,
      },
      {
        id: "EVENT:2",
        eventType: "OTHER",
        source: "USER",
        title: "등기부 재확인",
        date: "2026-10-30",
        time: "09:00",
        dDay: 10,
        flag: null,
      },
      {
        id: "CONTRACT:BALANCE",
        eventType: "BALANCE",
        source: "CONTRACT",
        title: null,
        date: "2026-10-30",
        time: "14:00",
        dDay: 10,
        flag: null,
      },
      {
        id: "CONTRACT:BROKER_FEE",
        eventType: "BROKER_FEE",
        source: "CONTRACT",
        title: null,
        date: "2026-10-30",
        time: "14:00",
        dDay: 10,
        flag: null,
      },
    ],
  };
  return preview;
}
