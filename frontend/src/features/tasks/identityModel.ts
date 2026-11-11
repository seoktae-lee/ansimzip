import type { MeResponse, OwnerMatchResponse } from "../../types/api.ts";

export function ownerNameError(name: string): "REQUIRED" | "TOO_LONG" | undefined {
  if (!name.trim()) return "REQUIRED";
  if (name.trim().length > 100) return "TOO_LONG";
}

export function readOwnerMatch(value: unknown): OwnerMatchResponse {
  if (!value || typeof value !== "object") throw new Error("Invalid owner match response");
  const result = value as OwnerMatchResponse;
  if (result.ownerNameMatch === "NO_REGISTRY") {
    if (result.registryCheckId === null && result.issuedAt === null) return result;
  } else if (result.ownerNameMatch === "MATCHED" || result.ownerNameMatch === "NOT_MATCHED") {
    if (
      Number.isSafeInteger(result.registryCheckId) &&
      result.registryCheckId! > 0 &&
      (result.issuedAt === null ||
        (typeof result.issuedAt === "string" &&
          /(?:Z|[+-]\d{2}:\d{2})$/.test(result.issuedAt) &&
          Number.isFinite(Date.parse(result.issuedAt))))
    )
      return result;
  }
  throw new Error("Invalid owner match response");
}

export function formatOwnerIssuedAt(value: string, language: string) {
  return new Intl.DateTimeFormat(language, {
    timeZone: "Asia/Seoul",
    year: "numeric",
    month: "numeric",
    day: "numeric",
    hour: "2-digit",
    minute: "2-digit",
    hourCycle: "h23",
  }).format(new Date(value));
}

export class OwnerSessionChanged extends Error {
  current: MeResponse | null;
  constructor(current: MeResponse | null) {
    super("Owner session changed");
    this.current = current;
  }
}

type Requests = {
  session: (signal: AbortSignal) => Promise<MeResponse | null>;
  match: (name: string, signal: AbortSignal) => Promise<unknown>;
};

/** 이름은 요청 중에만 전달하며 결과를 다른 계정에 넘기지 않는다. 자동 재시도하지 않는다. */
export async function checkOwnerName(
  name: string,
  owner: number,
  requests: Requests,
  signal: AbortSignal,
) {
  const invalid = ownerNameError(name);
  if (invalid) throw new Error(invalid);
  const before = await requests.session(signal);
  signal.throwIfAborted();
  if (before?.id !== owner) throw new OwnerSessionChanged(before);
  const result = readOwnerMatch(await requests.match(name.trim(), signal));
  signal.throwIfAborted();
  const after = await requests.session(signal);
  signal.throwIfAborted();
  if (after?.id !== owner) throw new OwnerSessionChanged(after);
  return result;
}
