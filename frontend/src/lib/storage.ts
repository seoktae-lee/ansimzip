// 브라우저 저장. 키는 모두 "ansimzip." 접두 (API.md 10장).
// 사파리 사생활 보호 모드 등에서는 localStorage 접근 자체가 예외를 던지므로 항상 try/catch 로 감싼다.
import type { Language, TaskCode, TaskStatus } from "@/types/api";

export const STORAGE_KEYS = {
  /** 로그인 전 온보딩 선택. 로그인 직후 PATCH /me 로 한 번 옮긴다 (8-1) */
  profile: "ansimzip.profile",
  /** 비로그인 완료 상태. 로그인 직후 POST /tasks/sync 로 옮기고 지운다 (8-4) */
  tasks: "ansimzip.tasks",
} as const;

export type StoredProfile = { isForeigner: boolean; language: Language };
export type StoredTasks = Partial<Record<TaskCode, { status: TaskStatus; updatedAt: string }>>;

type Schema = { profile: StoredProfile; tasks: StoredTasks };

export function readStorage<K extends keyof Schema>(key: K): Schema[K] | null {
  try {
    const raw = localStorage.getItem(STORAGE_KEYS[key]);
    return raw ? (JSON.parse(raw) as Schema[K]) : null;
  } catch {
    return null;
  }
}

export function writeStorage<K extends keyof Schema>(key: K, value: Schema[K]): void {
  try {
    localStorage.setItem(STORAGE_KEYS[key], JSON.stringify(value));
  } catch {
    // 저장이 안 돼도 화면은 계속 동작해야 한다
  }
}

export function removeStorage(key: keyof Schema): void {
  try {
    localStorage.removeItem(STORAGE_KEYS[key]);
  } catch {
    // 무시
  }
}

/** 회원 탈퇴 후 "ansimzip." 로 시작하는 값을 전부 지운다 (8-1 DELETE /me) */
export function clearAllStorage(): void {
  try {
    Object.keys(localStorage)
      .filter((k) => k.startsWith("ansimzip."))
      .forEach((k) => localStorage.removeItem(k));
  } catch {
    // 무시
  }
}
