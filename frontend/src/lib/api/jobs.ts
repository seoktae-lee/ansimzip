// 오래 걸리는 작업 폴링 (API.md 2-4). 1초 간격, 60초 지나면 그만 묻고 "시간이 오래 걸려요" 안내.
import { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { api } from "@/lib/api";
import type { JobResponse, JobStatus } from "@/types/api";

const POLL_MS = 1_000;
const GIVE_UP_MS = 60_000;

export function getJob<R>(jobId: string) {
  return api<JobResponse<R>>(`/jobs/${jobId}`);
}

const isFinished = (status: JobStatus | undefined) => status === "DONE" || status === "FAILED";

/**
 * const { data: job, isTimedOut } = useJob<ScheduleExtractionResult>(jobId);
 * job?.status === "DONE" 이면 job.result (또는 job.resultId 로 다시 조회)
 */
export function useJob<R>(jobId: string | null) {
  const [startedAt] = useState(() => Date.now());
  const query = useQuery({
    queryKey: ["jobs", jobId],
    queryFn: () => getJob<R>(jobId!),
    enabled: jobId !== null,
    refetchInterval: (q) =>
      isFinished(q.state.data?.status) || q.state.dataUpdatedAt - startedAt > GIVE_UP_MS
        ? false
        : POLL_MS,
  });
  const isTimedOut =
    !isFinished(query.data?.status) && query.dataUpdatedAt - startedAt > GIVE_UP_MS;
  return { ...query, isTimedOut };
}
