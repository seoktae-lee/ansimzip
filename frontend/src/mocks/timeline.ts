import type { TimelineResponse } from "@/types/api";

/** API.md 8-4 GET /timeline?phase=AFTER */
export const timelineAfterMock: TimelineResponse = {
  contract: { date: "2026-11-03", dDay: -24 },
  balance: { date: "2026-11-28", dDay: 1 },
  today: "2026-11-27",
  currentPhase: "DURING",
  phase: "AFTER",
  doneCount: 1,
  totalCount: 5,
  nextTask: { taskCode: "MOVE_IN_REPORT", phase: "AFTER", dDay: 1 },
  tasks: [
    {
      taskCode: "MOVE_IN_REPORT",
      order: 1,
      status: "TODO",
      isApplicable: true,
      dueDate: "2026-11-28",
      dDay: 1,
      deadline: "2026-12-12",
      effectiveAt: "2026-11-29T00:00:00+09:00",
      registryCheckId: null,
    },
    {
      taskCode: "REGISTRY_AFTER_MOVE_IN",
      order: 3,
      status: "TODO",
      isApplicable: true,
      dueDate: "2026-11-29",
      dDay: 2,
      deadline: null,
      effectiveAt: null,
      registryCheckId: null,
    },
  ],
  events: [
    {
      id: "CONTRACT:BALANCE",
      eventType: "BALANCE",
      source: "CONTRACT",
      title: null,
      date: "2026-11-28",
      time: null,
      dDay: 1,
      flag: null,
    },
    {
      id: "EVENT:31",
      eventType: "OTHER",
      source: "EXTRACTED",
      title: "이사 업체 견적",
      date: "2026-11-20",
      time: "14:00",
      dDay: -7,
      flag: { code: "PAST_DATE" },
    },
  ],
};
