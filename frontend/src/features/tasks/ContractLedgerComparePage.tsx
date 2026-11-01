import { TaskCompletionBoundary } from "./TaskCompletionBoundary";
import { Navigate, useLocation, useNavigate } from "react-router";
import { LedgerComparison } from "./LedgerComparison";
import { useLedgerFlow } from "./ledgerState";

export default function ContractLedgerComparePage() {
  const { draft, basePath } = useLedgerFlow();
  const navigate = useNavigate();
  const location = useLocation();
  if (!draft) return <Navigate to={basePath} replace />;
  return (
    <TaskCompletionBoundary taskCode="CONTRACT_LEDGER_MATCH">
      {(completion) => (
        <LedgerComparison
          {...completion}
          draft={draft}
          evidence={{ building: null, ownerMatch: "NO_REGISTRY", registryDate: null }}
          onEdit={() => navigate(`${basePath}${location.search}`)}
          onNext={() => navigate("/tasks/STANDARD_CLAUSE")}
        />
      )}
    </TaskCompletionBoundary>
  );
}
