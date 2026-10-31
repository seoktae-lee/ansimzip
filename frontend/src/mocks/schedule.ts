import type { JobResponse, ScheduleExtractionResult } from "@/types/api";

/** API.md 8-5 GET /jobs/{jobId} — 카톡 일정 추출 DONE */
export const scheduleExtractionJobMock: JobResponse<ScheduleExtractionResult> = {
  jobId: "6f1c2a9e-0000-4000-8000-000000000001",
  type: "SCHEDULE_EXTRACTION",
  status: "DONE",
  steps: [],
  resultId: null,
  result: {
    isEmpty: false,
    candidates: [
      {
        tempId: "c1",
        eventType: "BALANCE",
        title: null,
        date: "2026-11-28",
        time: "10:00",
        flag: null,
      },
      {
        tempId: "c2",
        eventType: "MOVE_IN_REPORT",
        title: null,
        date: "2026-12-15",
        time: null,
        flag: { code: "LEGAL_DEADLINE_EXCEEDED" },
      },
    ],
  },
  error: null,
};
