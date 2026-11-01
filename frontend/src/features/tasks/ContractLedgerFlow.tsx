import { useMe } from "@/lib/api/auth";
import { useState } from "react";
import { Outlet } from "react-router";
import { searchAddresses } from "@/lib/api/addresses";
import { LedgerFlowContext } from "./ledgerState";
import type { ContractLedgerDraft } from "./ledgerModel";
import type { LedgerAddressSearch } from "./ContractLedgerInput";

/** 입력과 다음 단계 사이에서만 유지하고 흐름을 벗어나면 버린다. */
export default function ContractLedgerFlow({
  initialDraft = null,
  search = searchAddresses,
  searchScope = "api",
  basePath = "/tasks/CONTRACT_LEDGER_MATCH",
}: {
  initialDraft?: ContractLedgerDraft | null;
  search?: LedgerAddressSearch;
  searchScope?: string;
  basePath?: string;
}) {
  const me = useMe({ staleTime: 0, refetchOnWindowFocus: true });
  return (
    <LedgerWorkspace
      key={basePath.startsWith("/dev/") ? "preview" : (me.data?.id ?? "guest")}
      initialDraft={initialDraft}
      search={search}
      searchScope={searchScope}
      basePath={basePath}
    />
  );
}
function LedgerWorkspace({
  initialDraft,
  search,
  searchScope,
  basePath,
}: {
  initialDraft: ContractLedgerDraft | null;
  search: LedgerAddressSearch;
  searchScope: string;
  basePath: string;
}) {
  const [draft, setDraft] = useState(initialDraft);
  return (
    <LedgerFlowContext.Provider value={{ draft, setDraft, search, searchScope, basePath }}>
      <Outlet />
    </LedgerFlowContext.Provider>
  );
}
