import { api } from "@/lib/api";
import { liveExtractionCards } from "@/features/schedule/liveExtractionModel";

export async function extractSchedule(text: string, outerSignal: AbortSignal) {
  const controller = new AbortController();
  const abort = () => controller.abort();
  outerSignal.addEventListener("abort", abort, { once: true });
  if (outerSignal.aborted) abort();
  const timer = setTimeout(abort, 35_000);
  try {
    return await run(text, controller.signal);
  } finally {
    clearTimeout(timer);
    outerSignal.removeEventListener("abort", abort);
  }
}

async function run(text: string, signal: AbortSignal) {
  const accepted = await api<{ jobId: string; status: string }>("/schedule-extractions", {
    method: "POST",
    json: { text },
    signal,
    cache: "no-store",
  });
  if (!/^[0-9a-f-]{36}$/i.test(accepted.jobId) || !["PENDING", "RUNNING"].includes(accepted.status))
    throw new Error("Invalid job");
  const deadline = Date.now() + 35_000;
  while (!signal.aborted && Date.now() < deadline) {
    const job = await api<{ status: string; type: string; result: unknown }>(
      `/jobs/${accepted.jobId}`,
      { signal, cache: "no-store" },
    );
    if (job.type !== "SCHEDULE_EXTRACTION") throw new Error("Invalid job");
    if (job.status === "DONE") return liveExtractionCards(job.result);
    if (!["PENDING", "RUNNING"].includes(job.status)) throw new Error("Extraction failed");
    await new Promise<void>((resolve, reject) => {
      const abort = () => {
        clearTimeout(timer);
        reject(new DOMException("Aborted", "AbortError"));
      };
      const timer = setTimeout(() => {
        signal.removeEventListener("abort", abort);
        resolve();
      }, 700);
      signal.addEventListener("abort", abort, { once: true });
      if (signal.aborted) abort();
    });
  }
  throw new Error("Extraction timed out");
}
