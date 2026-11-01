import { TaskCompletionBoundary } from "./TaskCompletionBoundary";
import { useNavigate } from "react-router";
import { lookupBusinessStatus } from "@/lib/api/business";
import { AgentLicense } from "./AgentLicense";

/** 사업자 상태 조회만 연결한다. 완료 저장과 중개사 등록 자동 조회는 후속이다. */
export default function AgentLicensePage() {
  const navigate = useNavigate();
  return (
    <TaskCompletionBoundary taskCode="AGENT_LICENSE">
      {(completion) => (
        <AgentLicense
          {...completion}
          lookup={lookupBusinessStatus}
          onBack={() => navigate("/timeline?phase=DURING")}
          onNext={() => navigate("/tasks/CONTRACT_LEDGER_MATCH")}
        />
      )}
    </TaskCompletionBoundary>
  );
}
