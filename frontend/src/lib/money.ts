// 금액은 서버와 원 단위 정수로 주고받는다. 화면의 "만 원" 입력 ↔ 원 변환은 이 파일에서만 (API.md 2-1).

/** 화면에 입력한 만 원 → 서버로 보낼 원. 8000 → 80_000_000 */
export function toWon(manwon: number): number {
  return Math.round(manwon * 10_000);
}

/** 서버의 원 → 입력칸에 채울 만 원. 80_000_000 → 8000 */
export function toManwon(won: number): number {
  return won / 10_000;
}

/**
 * 카드에 보여줄 금액. 디자인 시안 표기 그대로 — 150_000_000 → "1억 5,000만", 36_000_000 → "3,600만", 3_500 → "3,500원".
 * 한국어 표기라 다른 언어 화면에서는 i18n 쪽 포맷을 쓴다.
 */
export function formatKrw(won: number): string {
  const eok = Math.floor(won / 100_000_000);
  const man = Math.floor((won % 100_000_000) / 10_000);
  if (eok === 0 && man === 0) return `${won.toLocaleString("ko-KR")}원`;
  const parts = [];
  if (eok > 0) parts.push(`${eok.toLocaleString("ko-KR")}억`);
  if (man > 0) parts.push(`${man.toLocaleString("ko-KR")}만`);
  return parts.join(" ");
}
