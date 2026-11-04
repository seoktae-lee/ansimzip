import { useEffect, useRef } from "react";
import { useSearchParams } from "react-router";
import ContractLedgerFlow from "@/features/tasks/ContractLedgerFlow";
import { ledgerInputPrefill, ledgerAddressResults } from "@/mocks/ledgerInput";

const STATES = {
  idle: "11-0 · 주소 찾기",
  prefilled: "기존 주소·입력값 있음",
  empty: "검색 결과 없음",
  error: "연결 실패·재시도",
  pages: "여러 페이지",
} as const;
export default function LedgerInputPreviewFlow() {
  const [params, setParams] = useSearchParams();
  const requested = params.get("state");
  const state =
    requested && Object.hasOwn(STATES, requested) ? (requested as keyof typeof STATES) : "idle";
  const attempts = useRef(0);
  useEffect(() => {
    attempts.current = 0;
  }, [state]);
  return (
    <>
      <aside
        data-preview-controls
        className="bg-surface text-label m-6 space-y-2 rounded-md p-3"
        aria-label="개발용 미리보기"
      >
        <p>개발용 예시 · 주소 검색·입력 전달만 확인해요. 공식 서류 대조 결과는 만들지 않아요</p>
        <p>검색 예시: 예시로</p>
        <label className="flex items-center gap-2">
          시안 상태
          <select
            value={state}
            onChange={(event) => setParams({ state: event.target.value })}
            className="bg-surface-2 min-h-11 min-w-0 flex-1 rounded-sm px-2"
          >
            {Object.entries(STATES).map(([value, label]) => (
              <option key={value} value={value}>
                {label}
              </option>
            ))}
          </select>
        </label>
      </aside>
      <ContractLedgerFlow
        key={state}
        basePath="/dev/ledger"
        initialDraft={state === "prefilled" ? ledgerInputPrefill : null}
        searchScope={`preview-ledger-${state}`}
        search={async (_keyword, page = 1) => {
          const shouldFail = state === "error" && attempts.current++ === 0;
          await new Promise((resolve) => setTimeout(resolve, 400));
          if (shouldFail) throw new Error("Preview address failure");
          return state === "empty"
            ? { totalCount: 0, items: [] }
            : ledgerAddressResults(page, state === "pages");
        }}
      />
    </>
  );
}
