import type { AccountNameResult } from "@/features/tasks/ProxyCheck";

/** 개발 예시에만 쓴다. 실제 서비스의 소유자 HMAC 대조를 대신하지 않는다. */
export function comparePreviewAccountName(input: string): AccountNameResult {
  const normalized = input.normalize("NFC").replace(/\s/gu, "");
  return normalized === "김안심" ? "MATCHED" : "NOT_MATCHED";
}
