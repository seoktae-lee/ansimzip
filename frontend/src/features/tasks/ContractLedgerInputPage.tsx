import { useLocation, useNavigate } from "react-router";
import { ContractLedgerInput } from "./ContractLedgerInput";
import { useLedgerFlow } from "./ledgerState";

export default function ContractLedgerInputPage() {
  const flow = useLedgerFlow();
  const navigate = useNavigate();
  const location = useLocation();
  return (
    <ContractLedgerInput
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
}
