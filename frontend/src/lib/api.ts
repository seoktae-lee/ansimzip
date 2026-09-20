// 백엔드 호출 공통 함수. 개발 중에는 vite 프록시, 배포에서는 nginx 가 /api 를 Spring 으로 넘긴다.
// 실패 응답은 RFC 9457 problem+json (backend common/ 의 전역 예외 핸들러) 이라 그대로 던진다.
const BASE = import.meta.env.VITE_API_BASE ?? "/api/v1";

export type Problem = { title?: string; detail?: string; [k: string]: unknown };

export class ApiError extends Error {
  status: number;
  problem: Problem;
  constructor(status: number, problem: Problem) {
    super(problem.detail ?? problem.title ?? `HTTP ${status}`);
    this.status = status;
    this.problem = problem;
  }
}

export async function api<T>(path: string, init?: RequestInit): Promise<T> {
  const res = await fetch(`${BASE}${path}`, {
    headers: { "Content-Type": "application/json", ...init?.headers },
    ...init,
  });
  if (!res.ok) {
    const problem = await res.json().catch(() => ({ title: res.statusText }));
    throw new ApiError(res.status, problem);
  }
  return res.status === 204 ? (undefined as T) : ((await res.json()) as T);
}

export type Health = {
  status: "UP" | "DOWN";
  time: string;
  database: "connected" | "unreachable";
  migration: "applied" | "unknown";
};
