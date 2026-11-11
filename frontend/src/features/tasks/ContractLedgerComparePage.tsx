import { useQuery } from "@tanstack/react-query";
import { useMe } from "@/lib/api/auth";
import { getBuildingLedger } from "@/lib/api/buildings";
import type { ComponentProps } from "react";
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
        <BuildingComparison
          {...completion}
          draft={draft}
          onEdit={() => navigate(`${basePath}${location.search}`)}
          onNext={() => navigate("/tasks/STANDARD_CLAUSE")}
        />
      )}
    </TaskCompletionBoundary>
  );
}

function BuildingComparison(
  props: Omit<ComponentProps<typeof LedgerComparison>, "evidence" | "state" | "onRetry">,
) {
  const me = useMe();
  const { draft } = props;
  const pnu = draft.address.pnu;
  const query = useQuery({
    queryKey: ["building-ledger", me.data?.id ?? "guest", pnu, draft.dong, draft.ho],
    queryFn: ({ signal }) => {
      if (!pnu) throw new Error("Missing parcel identifier");
      return getBuildingLedger({ pnu, dong: draft.dong, ho: draft.ho }, signal);
    },
    enabled: Boolean(pnu),
    retry: false,
    gcTime: 0,
    staleTime: 0,
    refetchOnWindowFocus: false,
  });
  const state =
    !pnu || query.isError ? "error" : query.isFetching || query.isPending ? "loading" : "ready";
  return (
    <LedgerComparison
      {...props}
      state={state}
      evidence={{
        building: state === "ready" ? (query.data ?? null) : null,
        ownerMatch: "NO_REGISTRY",
        registryDate: null,
      }}
      onRetry={
        pnu
          ? () => {
              void query.refetch();
            }
          : undefined
      }
    />
  );
}
