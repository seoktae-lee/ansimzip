export const MAX_CHAT_LENGTH = 3000;
export type ChatInputIssue = "required" | "tooLong" | null;
/** Java 문자열 길이와 같은 UTF-16 단위. 원문을 자르거나 로그에 남기지 않는다. */
export function chatInputIssue(text: string): ChatInputIssue {
  if (!text.trim()) return "required";
  return text.length > MAX_CHAT_LENGTH ? "tooLong" : null;
}
