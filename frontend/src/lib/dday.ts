// D-Day 는 서버가 계산한다(시연 때 서버 시계를 옮기므로). 프론트는 숫자를 글자로만 바꾼다 (API.md 2-1, 8-4).

/** 3 → "D-3", 0 → "D-Day", -2 → "D+2", null → null */
export function formatDDay(dDay: number | null): string | null {
  if (dDay === null) return null;
  if (dDay === 0) return "D-Day";
  return dDay > 0 ? `D-${dDay}` : `D+${-dDay}`;
}

/** "2026-11-28" → "11.28" (카드의 큰 값, 디자인시스템 3장) */
export function formatShortDate(isoDate: string): string {
  const [, m, d] = isoDate.split("-");
  return `${Number(m)}.${Number(d)}`;
}
