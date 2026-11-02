// 백엔드 호출 공통 함수. 개발 중에는 vite 프록시, 배포에서는 nginx 가 /api 를 Spring 으로 넘긴다.
// 도메인별 호출은 src/lib/api/<domain>.ts 에 두고, 화면은 그 함수를 TanStack Query 로 부른다 (API.md 10장).
import type { ErrorCode, FieldErrorDto, ProblemResponse } from "@/types/api";

const BASE = import.meta.env.VITE_API_BASE ?? "/api/v1";

/** 실패 응답(problem+json). 화면은 `code` 로만 분기한다 — title·detail 은 개발용 */
export class ApiError extends Error {
  status: number;
  problem: ProblemResponse;

  constructor(status: number, problem: ProblemResponse) {
    super(problem.detail || problem.title || `HTTP ${status}`);
    this.status = status;
    this.problem = problem;
  }

  get code(): ErrorCode {
    return this.problem.code;
  }

  /** 이 칸의 검증 실패 이유. 없으면 undefined */
  fieldError(field: string): FieldErrorDto["reason"] | undefined {
    return this.problem.errors?.find((e) => e.field === field)?.reason;
  }
}

export function isApiError(e: unknown, code?: ErrorCode): e is ApiError {
  return e instanceof ApiError && (code === undefined || e.code === code);
}

/** 서버 검증 실패에서 이 칸의 reason. <FieldError reason={fieldReason(error, "deposit")} /> */
export function fieldReason(error: unknown, field: string): FieldErrorDto["reason"] | undefined {
  return error instanceof ApiError ? error.fieldError(field) : undefined;
}

// 401 AUTH_REQUIRED 가 오면 로그인 바텀시트를 연다. 시트는 React 쪽(LoginSheetProvider)이 등록한다.
let onAuthRequired: (() => void) | null = null;
export function setAuthRequiredHandler(handler: (() => void) | null) {
  onAuthRequired = handler;
}

type ApiOptions = Omit<RequestInit, "body"> & {
  /** JSON 본문. FormData 를 보낼 때는 body 를 쓴다 */
  json?: unknown;
  body?: FormData;
  /**
   * 401 이어도 로그인 시트를 띄우지 않는다. `GET /me` 처럼 401 이 "로그인 안 함"이라는 정상 답인 호출에 쓴다
   * (API.md 8-1: 화면에 에러 띄우지 않음)
   */
  silentAuth?: boolean;
};

export async function api<T>(path: string, options: ApiOptions = {}): Promise<T> {
  const { json, silentAuth, headers, ...init } = options;
  const res = await fetch(`${BASE}${path}`, {
    ...init,
    headers: {
      ...(json !== undefined ? { "Content-Type": "application/json" } : {}),
      Accept: "application/json, application/problem+json",
      ...headers,
    },
    body: json !== undefined ? JSON.stringify(json) : init.body,
  });

  if (!res.ok) {
    const problem = await readProblem(res);
    if (problem.code === "AUTH_REQUIRED" && !silentAuth) {
      onAuthRequired?.();
    }
    throw new ApiError(res.status, problem);
  }
  if (res.status === 204) return undefined as T;
  // 201 처럼 본문 없이 성공하는 응답도 있다(POST /push/subscriptions).
  const text = await res.text();
  return (text ? JSON.parse(text) : undefined) as T;
}

/** 서버가 problem+json 이 아닌 걸 돌려줘도(프록시 502 등) 화면이 code 로 분기할 수 있게 채운다 */
async function readProblem(res: Response): Promise<ProblemResponse> {
  const body = (await res.json().catch(() => null)) as Partial<ProblemResponse> | null;
  return {
    type: body?.type ?? "about:blank",
    title: body?.title ?? res.statusText,
    status: body?.status ?? res.status,
    detail: body?.detail ?? "",
    instance: body?.instance ?? "",
    code: body?.code ?? (res.status >= 500 ? "INTERNAL_ERROR" : "VALIDATION_FAILED"),
    errors: body?.errors ?? [],
  };
}
