import { useNavigate } from "react-router";
import { AgentLicense } from "./AgentLicense";

/** 조회·저장 API 연결 전에는 공식 외부 조회를 안내하고 가짜 성공 결과를 표시하지 않는다. */
export default function AgentLicensePage() {
  const navigate = useNavigate();
  return (
    <AgentLicense
      onBack={() => navigate("/timeline?phase=DURING")}
      onNext={() => navigate("/tasks/CONTRACT_LEDGER_MATCH")}
    />
  );
}
