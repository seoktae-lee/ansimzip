export const MAX_CHAT_LENGTH = 3000;
export type ChatInputIssue = "required" | "tooLong" | null;
/** Java 문자열 길이와 같은 UTF-16 단위. 원문을 자르거나 로그에 남기지 않는다. */
export function chatInputIssue(text: string): ChatInputIssue {
  if (!text.trim()) return "required";
  return text.length > MAX_CHAT_LENGTH ? "tooLong" : null;
}

export type ChatPasteMode = "append" | "replace";
export type ChatPasteIssue = "empty" | "tooLong" | null;

/** 선택 전 입력은 유지하고, 너무 긴 후보는 자르지 않고 거절한다. */
export function planChatPaste(
  current: string,
  incoming: string,
  mode: ChatPasteMode,
): { text: string; length: number; issue: ChatPasteIssue } {
  if (incoming.length <= MAX_CHAT_LENGTH && !incoming.trim()) {
    return { text: current, length: current.length, issue: "empty" };
  }
  const separator =
    mode === "append" && current.length > 0 && !/[\r\n]$/.test(current) && !/^[\r\n]/.test(incoming)
      ? "\n"
      : "";
  const length =
    mode === "replace" ? incoming.length : current.length + separator.length + incoming.length;
  if (length > MAX_CHAT_LENGTH) {
    return { text: current, length, issue: "tooLong" };
  }
  return {
    text: mode === "replace" ? incoming : current + separator + incoming,
    length,
    issue: null,
  };
}
