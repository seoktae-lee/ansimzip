import { TaskCompletionBoundary } from "./TaskCompletionBoundary";
import { useLocation, useNavigate } from "react-router";
import { ContractLedgerInput } from "./ContractLedgerInput";
import { useLedgerFlow } from "./ledgerState";

export default function ContractLedgerInputPage() {
  const flow = useLedgerFlow();
  const navigate = useNavigate();
  const location = useLocation();
  const render = (completion = {}) => (
    <ContractLedgerInput
      {...completion}
      initialDraft={flow.draft}
      search={flow.search}
      searchScope={flow.searchScope}
      onBack={() => navigate("/timeline?phase=DURING")}
      onContinue={() => navigate("/tasks/STANDARD_CLAUSE")}
      onNext={(draft) => {
        flow.setDraft(draft);
        navigate(`${flow.basePath}/compare${location.search}`);
      }}
    />
  );
  return flow.basePath.startsWith("/dev/") ? (
    render()
  ) : (
    <TaskCompletionBoundary taskCode="CONTRACT_LEDGER_MATCH">{render}</TaskCompletionBoundary>
  );
}
