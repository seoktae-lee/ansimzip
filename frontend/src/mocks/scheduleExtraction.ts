import type { ExtractionCard } from "@/features/schedule/extractionModel";
/** 입력 대화를 분석한 결과가 아닌, 시안 5를 확인하기 위한 고정 예시. */
export const extractionExample: ExtractionCard[] = [
  {
    field: "downPaymentDate",
    date: "2026-11-10",
    time: "14:00",
    title: "계약금 지불",
    evidence: "계약은 10일 오후 2시에",
  },
  {
    field: "registryCheckDate",
    date: "2026-11-10",
    time: null,
    title: "등기부 확인",
    evidence: "계약 당일에 떼서 보여드릴게요",
    needsCheck: true,
  },
  {
    field: "balanceDate",
    date: "2026-11-20",
    time: null,
    title: "잔금 치르는 날",
    evidence: "잔금은 20일이에요",
  },
  {
    field: "brokerFeeDate",
    date: "2026-11-20",
    time: null,
    title: "중개보수 지급",
    evidence: "중개수수료도 그날 같이 주세요",
  },
];
