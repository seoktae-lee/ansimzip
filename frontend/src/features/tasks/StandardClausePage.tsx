import { TaskCompletionBoundary } from "./TaskCompletionBoundary";
import { useQuery } from "@tanstack/react-query";
import { useNavigate } from "react-router";
import { getStandardClauses } from "@/lib/api/clauses";
import { StandardClauseCheck } from "./StandardClauseCheck";
export default function StandardClausePage() {
  const navigate = useNavigate();
  const query = useQuery({
    queryKey: ["standard-clauses", "api"],
    queryFn: getStandardClauses,
    retry: false,
    staleTime: 60_000,
    refetchOnWindowFocus: false,
  });
  const clauses = query.data ?? [];
  return (
    <TaskCompletionBoundary taskCode="STANDARD_CLAUSE">
      {(completion) => (
        <StandardClauseCheck
          {...completion}
          key={JSON.stringify(clauses)}
          clauses={clauses}
          state={query.isFetching ? "loading" : query.isError ? "error" : "ready"}
          onRetry={() => {
            void query.refetch();
          }}
          onBack={() => navigate("/timeline?phase=DURING")}
        />
      )}
    </TaskCompletionBoundary>
  );
}
