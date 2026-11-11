// 등기부 읽기 실패 코드 → 실패 화면 문구 키. 계약 전 · 계약 후 등기부 화면이 같이 쓴다.

/** 접수 실패(400·413)와 job 실패 코드 → 실패 화면 문구 키 */
const FAILURE_CODES = [
  "REGISTRY_NO_TEXT",
  "REGISTRY_NOT_REGISTRY",
  "REGISTRY_PARSE_FAILED",
  "REGISTRY_NOT_PDF",
  "FILE_TOO_LARGE",
] as const;
export type FailureCode = (typeof FAILURE_CODES)[number] | "unknown";

export const toFailure = (code: string | undefined): FailureCode =>
  (FAILURE_CODES as readonly string[]).includes(code ?? "") ? (code as FailureCode) : "unknown";
