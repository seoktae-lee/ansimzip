/** 하이픈·공백만 허용한다. 문자를 버려 다른 번호로 조회하지 않는다. */
export function normalizeBusinessNumber(input: string): string | null {
  const number = input.replace(/[\s-]/gu, "");
  return /^[0-9]{10}$/.test(number) ? number : null;
}

/** 조회 시각은 서버 값을 한국 시간대로 표시한다. */
export function formatBusinessCheckedAt(checkedAt: string, language: string): string {
  const date = new Date(checkedAt);
  if (Number.isNaN(date.getTime())) return "—";
  return new Intl.DateTimeFormat(language, {
    month: "numeric",
    day: "numeric",
    hour: "2-digit",
    minute: "2-digit",
    hourCycle: "h23",
    timeZone: "Asia/Seoul",
  }).format(date);
}
