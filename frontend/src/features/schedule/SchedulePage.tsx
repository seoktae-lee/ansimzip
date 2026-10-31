import { useQuery } from "@tanstack/react-query";
import { useNavigate } from "react-router";
import { useMe } from "@/lib/api/auth";
import { getCurrentContract } from "@/lib/api/contracts";
import { useLoginSheet } from "@/lib/loginSheet";
import { ManualSchedule } from "./ManualSchedule";
import { scheduleFromContract } from "./manualModel";

export default function SchedulePage() {
  const navigate = useNavigate();
  const login = useLoginSheet();
  const me = useMe();
  const contract = useQuery({
    queryKey: ["current-contract", me.data?.id],
    queryFn: getCurrentContract,
    enabled: Boolean(me.data),
    retry: false,
    refetchOnWindowFocus: false,
  });
  const access = me.isPending
    ? "loading"
    : me.isError
      ? "error"
      : !me.data
        ? "guest"
        : contract.isPending
          ? "loading"
          : contract.isError
            ? "error"
            : "member";
  return (
    <ManualSchedule
      key={`${access}-${contract.data?.updatedAt ?? "empty"}`}
      access={access}
      initialDraft={
        access === "member" && contract.data ? scheduleFromContract(contract.data) : undefined
      }
      onBack={() => navigate("/timeline?phase=DURING")}
      onLogin={login.open}
      onRetry={() => {
        if (me.isError) void me.refetch();
        else void contract.refetch();
      }}
    />
  );
}
