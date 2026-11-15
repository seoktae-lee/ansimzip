import { api, isApiError } from "@/lib/api";
import { parseClauseCheck, type ClauseCandidate } from "@/features/tasks/clauseAiModel";
import type { StandardClause } from "@/types/api";

export type ClauseCheckFailure = "auth" | "rate" | "tooLong" | "timeout" | "failed";
export class ClauseCheckError extends Error {
  kind: ClauseCheckFailure;
  constructor(kind: ClauseCheckFailure) {
    super(kind);
    this.kind = kind;
  }
}

const POLL_LIMIT_MS = 30_000;
const POLL_INTERVAL_MS = 700;

function wait(ms: number, signal: AbortSignal) {
  return new Promise<void>((resolve, reject) => {
    const abort = () => {
      clearTimeout(timer);
      reject(new DOMException("Aborted", "AbortError"));
    };
    const timer = setTimeout(() => {
      signal.removeEventListener("abort", abort);
      resolve();
    }, ms);
    signal.addEventListener("abort", abort, { once: true });
    if (signal.aborted) abort();
  });
}

/**
 * 가린 특약란을 공식 원문과 대조한다. 자동 재전송 없음 — 호출은 사용자가 누를 때마다 정확히 한 번이다.
 * 화면 이동·계정 변경은 signal 로 끊고, 끊긴 요청의 결과는 호출한 쪽이 무시한다(AbortError 를 그대로 던진다).
 */
export async function checkClauses(
  text: string,
  clauses: StandardClause[],
  outerSignal: AbortSignal,
): Promise<ClauseCandidate> {
  const controller = new AbortController();
  const abort = () => controller.abort();
  let timedOut = false;
  outerSignal.addEventListener("abort", abort, { once: true });
  if (outerSignal.aborted) abort();
  // 시각 비교만으로는 POST·GET·본문 읽기 자체가 멈췄을 때 끝낼 수 없다.
  const timer = setTimeout(() => {
    timedOut = true;
    controller.abort();
  }, POLL_LIMIT_MS);
  try {
    return await run(text, clauses, controller.signal);
  } catch (cause) {
    if (timedOut && !outerSignal.aborted) throw new ClauseCheckError("timeout");
    throw cause;
  } finally {
    clearTimeout(timer);
    outerSignal.removeEventListener("abort", abort);
  }
}

async function run(
  text: string,
  clauses: StandardClause[],
  signal: AbortSignal,
): Promise<ClauseCandidate> {
  signal.throwIfAborted();
  let jobId: string;
  try {
    const accepted = await api<{ jobId: string; status: string }>("/clause-checks", {
      method: "POST",
      json: { contractClauseText: text },
      signal,
      cache: "no-store",
    });
    if (
      !/^[0-9a-f-]{36}$/i.test(accepted.jobId) ||
      !["PENDING", "RUNNING"].includes(accepted.status)
    )
      throw new ClauseCheckError("failed");
    jobId = accepted.jobId;
  } catch (cause) {
    if (cause instanceof ClauseCheckError || signal.aborted) throw cause;
    if (isApiError(cause, "AUTH_REQUIRED")) throw new ClauseCheckError("auth");
    // 사람당 시간 한도와 서비스 전체 하루 상한 모두 '지금은 많아요, 나중에 다시' 안내로 같다
    if (isApiError(cause, "RATE_LIMITED") || isApiError(cause, "AI_QUOTA_EXCEEDED"))
      throw new ClauseCheckError("rate");
    if (isApiError(cause, "TEXT_TOO_LONG")) throw new ClauseCheckError("tooLong");
    if (cause instanceof DOMException) throw cause;
    throw new ClauseCheckError("failed");
  }
  while (!signal.aborted) {
    let job: { status: string; type: string; result: unknown };
    try {
      job = await api(`/jobs/${jobId}`, { signal, cache: "no-store" });
    } catch (cause) {
      if (signal.aborted || cause instanceof DOMException) throw cause;
      throw new ClauseCheckError("failed");
    }
    if (job.type !== "CLAUSE_CHECK") throw new ClauseCheckError("failed");
    if (job.status === "DONE") {
      try {
        return parseClauseCheck(job.result, clauses);
      } catch {
        throw new ClauseCheckError("failed");
      }
    }
    if (!["PENDING", "RUNNING"].includes(job.status)) throw new ClauseCheckError("failed");
    await wait(POLL_INTERVAL_MS, signal);
  }
  // 취소는 서버 작업의 중단을 보장하지 않는다. 화면은 결과를 더 기다리지 않는다.
  throw new DOMException("Aborted", "AbortError");
}
