/**
 * 계약 전 3번: 전월세 전환율 (API.md 8-4 · 12장). 서버를 부르지 않고 브라우저에서만 계산하고, 입력값은 저장하지 않는다.
 *
 * 법정 전환율 = min(연 10%, 한국은행 기준금리 + 연 2%p) — 주택임대차보호법 제7조의2, 시행령 제9조.
 * 이 상한은 "계약 기간 중 · 갱신 때 보증금을 월세로 바꿀 때"만 법적 효력이 있다.
 * 처음 맺는 계약에는 적용되지 않으므로 화면은 결과를 "적정 월세"라고 부르지 않는다.
 */

/** 기준금리가 바뀌면 이 두 줄만 고친다. 다음 금통위 2026-11-26 */
export const BASE_RATE = { percent: 3.0, decidedOn: "2026-10-22" } as const;

const ADDED_PERCENT = 2;
const CAP_PERCENT = 10;

/** 연 % — 기준금리 3.00% 이면 5 */
export function legalConversionRate(baseRatePercent: number = BASE_RATE.percent): number {
  return Math.min(CAP_PERCENT, round2(baseRatePercent + ADDED_PERCENT));
}

export type RentConversionError = "REQUIRED" | "DEPOSIT_NOT_LESS";

export type RentConversionResult =
  | { ok: true; ratePercent: number; convertedWon: number; monthlyWon: number }
  | { ok: false; jeonse?: RentConversionError; deposit?: RentConversionError };

/**
 * 입력은 화면 그대로의 만 원 숫자 문자열. 빈 보증금은 0(전부 월세)으로 본다.
 * 월세 = 전환율 × (전세 − 보증금) ÷ 12, 백 원 아래는 반올림.
 */
export function calculateRentConversion(
  jeonseManwon: string,
  depositManwon: string,
  ratePercent: number = legalConversionRate(),
): RentConversionResult {
  const jeonse = Number(jeonseManwon);
  const deposit = depositManwon === "" ? 0 : Number(depositManwon);
  if (!jeonseManwon || !Number.isFinite(jeonse) || jeonse <= 0) {
    return { ok: false, jeonse: "REQUIRED" };
  }
  if (!Number.isFinite(deposit) || deposit >= jeonse) {
    return { ok: false, deposit: "DEPOSIT_NOT_LESS" };
  }
  const convertedWon = (jeonse - deposit) * 10_000;
  const monthlyWon = Math.round((convertedWon * ratePercent) / 100 / 12 / 100) * 100;
  return { ok: true, ratePercent, convertedWon, monthlyWon };
}

/** 한국어 화면 큰 숫자. 1_125_000 → "112만 5,000", 620_000 → "62만", 3_500 → "3,500" ("원"은 문구 쪽) */
export function formatManwonKo(won: number): string {
  const man = Math.floor(won / 10_000);
  const rest = won % 10_000;
  if (man === 0) return rest.toLocaleString("ko-KR");
  return rest === 0
    ? `${man.toLocaleString("ko-KR")}만`
    : `${man.toLocaleString("ko-KR")}만 ${rest.toLocaleString("ko-KR")}`;
}

function round2(value: number) {
  return Math.round(value * 100) / 100;
}
