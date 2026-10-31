import { createContext, useContext } from "react";
import type { ContractLedgerDraft } from "./ledgerModel";
import type { LedgerAddressSearch } from "./ContractLedgerInput";

type LedgerFlowState = {
  draft: ContractLedgerDraft | null;
  setDraft: (draft: ContractLedgerDraft) => void;
  search: LedgerAddressSearch;
  searchScope: string;
  basePath: string;
};
export const LedgerFlowContext = createContext<LedgerFlowState | null>(null);
export function useLedgerFlow() {
  const context = useContext(LedgerFlowContext);
  if (!context) throw new Error("LedgerFlowContext is required");
  return context;
}
