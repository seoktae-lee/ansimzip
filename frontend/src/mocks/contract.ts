import type { ContractResponse } from "@/types/api";

/** API.md 8-3 GET /contracts/current */
export const contractMock: ContractResponse = {
  houseType: "VILLA",
  leaseType: "JEONSE",
  deposit: 150000000,
  monthlyRent: null,
  address: {
    roadAddress: "서울특별시 동대문구 이문로 107",
    jibunAddress: "서울특별시 동대문구 이문동 270",
    dong: "101",
    ho: "1204",
    admCd: "1123011000",
    pnu: "1123011000102700000",
  },
  contractDate: "2026-11-03",
  downPaymentDate: "2026-11-03",
  interimPaymentDate: null,
  balanceDate: "2026-11-28",
  moveInDate: null,
  moveInReportDate: null,
  brokerFeeDate: "2026-11-28",
  leaseEndDate: "2028-11-27",
  currentPhase: "DURING",
  updatedAt: "2026-11-02T21:10:00+09:00",
};

/** 계약이 아직 없을 때 — 404 가 아니라 값이 모두 null 인 본문 */
export const emptyContractMock: ContractResponse = {
  houseType: null,
  leaseType: null,
  deposit: null,
  monthlyRent: null,
  address: null,
  contractDate: null,
  downPaymentDate: null,
  interimPaymentDate: null,
  balanceDate: null,
  moveInDate: null,
  moveInReportDate: null,
  brokerFeeDate: null,
  leaseEndDate: null,
  currentPhase: "BEFORE",
  updatedAt: null,
};
