// 잔금 전 · 전입 다음 날 등기부 다시 보기 규칙. 화면 없이 테스트한다 (tests/after.test.mjs).
// 판정(NEEDS_CHECK · VIOLATION · isNew)은 서버가 한다(API.md 8-7). 여기서는 시안의 카드 하나로 옮기기만 한다.
import type {
  CheckResult,
  RegistryCheckPurpose,
  RegistryCheckResponse,
  RegistryMortgageItem,
} from "@/types/api";
import type { RecheckCode } from "./afterModel";

export const RECHECK_PURPOSE: Record<RecheckCode, RegistryCheckPurpose> = {
  REGISTRY_BEFORE_BALANCE: "BEFORE_BALANCE",
  REGISTRY_AFTER_MOVE_IN: "AFTER_MOVE_IN",
};

export type LoanCard = {
  /**
   * 시안(계약 후 잔금 송금 전 결과)은 계약일 뒤 새 근저당도 노랑 "확인 필요"로 보여 준다.
   * 서버의 VIOLATION 을 코랄로 칠하지 않고 NEEDS_CHECK 로 묶는다.
   */
  result: Exclude<CheckResult, "VIOLATION">;
  /** 계약 전 등기부에 없던 근저당. 카드에 날짜 · 금액만 적는다 */
  newItems: RegistryMortgageItem[];
};

/** 시안의 "계약일 이후 접수된 대출 여부" 카드 하나. 압류 · 소유자 · 주소 카드는 이 화면에 두지 않는다(2026-11-11 결정) */
export function getLoanCard(result: RegistryCheckResponse): LoanCard {
  return {
    result: result.mortgage.result === "NO_ISSUE" ? "NO_ISSUE" : "NEEDS_CHECK",
    newItems: result.mortgage.items.filter((item) => item.isNew),
  };
}

/**
 * 오늘 뗀 등기부가 아니면 결과보다 "다시 떼서 올리기"를 먼저 권한다.
 * 잔금 · 전입 사이에 생긴 기록을 보려는 확인이라 예전 등기부로는 의미가 없다. 서버가 isStale 로 알려 준다.
 */
export function needsFreshCopy(result: RegistryCheckResponse): boolean {
  return result.purpose !== "BEFORE_CONTRACT" && result.isStale;
}

/**
 * 결과를 보면 할 일을 자동으로 끝낸다(시안에 "다 했어요"가 없음, 2026-11-11 결정).
 * 방금 올린 결과일 때만, 오늘 뗀 등기부일 때만, 그리고 새 대출이 없을 때만.
 * 확인 필요인데 끝난 일로 보이면 그냥 넘어가기 쉬워서, 그때는 사용자가 직접 끝낸다(shouldOfferManualFinish).
 */
export function shouldAutoFinish(fromUpload: boolean, result: RegistryCheckResponse): boolean {
  return fromUpload && !needsFreshCopy(result) && getLoanCard(result).result === "NO_ISSUE";
}

/** 확인 필요 결과에서 중개사 · 집주인에게 물어본 뒤 직접 끝내는 버튼. 예전 등기부면 먼저 다시 떼게 한다 */
export function shouldOfferManualFinish(result: RegistryCheckResponse): boolean {
  return !needsFreshCopy(result) && getLoanCard(result).result === "NEEDS_CHECK";
}

/**
 * 자동 완료 저장이 실패하면(서버 오류 · 통신 끊김) 화면에 완료 버튼이 없어서 다시 시도할 길이 없다.
 * 그때만 "완료 다시 저장하기"를 보조 버튼으로 보여 준다(#190 리뷰 2번).
 */
export function shouldOfferFinishRetry(
  fromUpload: boolean,
  result: RegistryCheckResponse,
  saveFailed: boolean,
): boolean {
  return saveFailed && shouldAutoFinish(fromUpload, result);
}
