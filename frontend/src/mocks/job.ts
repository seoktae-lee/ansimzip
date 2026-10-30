import type { JobResponse } from "@/types/api";

/** API.md 2-4 GET /jobs/{jobId} — 등기부 분석 진행 중 */
export const registryJobRunningMock: JobResponse = {
  jobId: "6f1c2a9e-0000-4000-8000-000000000002",
  type: "REGISTRY_CHECK",
  status: "RUNNING",
  steps: [
    { code: "ADDRESS", status: "DONE" },
    { code: "OWNERSHIP", status: "DONE" },
    { code: "MORTGAGE", status: "RUNNING" },
    { code: "RESTRICTION", status: "PENDING" },
  ],
  resultId: null,
  result: null,
  error: null,
};
