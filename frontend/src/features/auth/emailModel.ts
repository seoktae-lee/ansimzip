/** 발송 API를 정하기 전의 화면용 계약이다. 서버 DTO가 아니다. */
export type EmailLinkReceipt = { expiresInSeconds: number; retryAfterSeconds: number };
export type EmailLinkSender = (email: string) => Promise<EmailLinkReceipt>;
export function validEmail(value: string) {
  const email = value.trim();
  return email.length <= 254 && /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email);
}
export function receiptDeadlines(receipt: EmailLinkReceipt, now: number) {
  if (
    !Number.isFinite(receipt.expiresInSeconds) ||
    receipt.expiresInSeconds <= 0 ||
    !Number.isFinite(receipt.retryAfterSeconds) ||
    receipt.retryAfterSeconds < 0
  )
    throw new Error("Invalid receipt");
  return {
    expiresAt: now + receipt.expiresInSeconds * 1000,
    retryAt: now + receipt.retryAfterSeconds * 1000,
  };
}
export const remainingSeconds = (deadline: number, now: number) =>
  Math.max(0, Math.ceil((deadline - now) / 1000));
