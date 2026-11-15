import { useState } from "react";
import { useOwnerNameCheck } from "./useOwnerNameCheck";
import { LedgerOwnerCheck } from "./LedgerOwnerCheck";
import type { OwnerMatchResponse } from "@/types/api";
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
  props: Omit<
    ComponentProps<typeof LedgerComparison>,
    "evidence" | "state" | "onRetry" | "ownerCheck" | "ownerConfirmed"
  >,
) {
  const me = useMe();
  const check = useOwnerNameCheck(props.saving ?? false);
  const [confirmedResult, setConfirmedResult] = useState<OwnerMatchResponse | null>(null);
  const sameHouse = check.result !== null && confirmedResult === check.result;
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
      onDone={
        props.onDone
          ? () => {
              if (check.canComplete()) props.onDone?.();
            }
          : undefined
      }
      state={state}
      evidence={{
        building: state === "ready" ? (query.data ?? null) : null,
        ownerMatch: check.result?.ownerNameMatch ?? "NOT_PROVIDED",
        registryDate: null,
      }}
      ownerConfirmed={sameHouse && !check.pending && !check.blocked}
      ownerCheck={
        <LedgerOwnerCheck
          check={check}
          saving={props.saving ?? false}
          sameHouse={sameHouse}
          onConfirm={(confirmed) => setConfirmedResult(confirmed ? check.result : null)}
        />
      }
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
