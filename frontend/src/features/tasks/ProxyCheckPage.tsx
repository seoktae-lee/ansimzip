import { TaskCompletionBoundary } from "./TaskCompletionBoundary";
import { useNavigate } from "react-router";
import { ProxyCheck } from "./ProxyCheck";

/** 실제 등기부·이름 대조 연결 전에는 비교 결과와 완료 상태를 만들지 않는다. */
export default function ProxyCheckPage() {
  const navigate = useNavigate();
  return (
    <TaskCompletionBoundary taskCode="PROXY_CHECK">
      {(completion) => (
        <ProxyCheck
          {...completion}
          registryName={null}
          identityHref="/tasks/LANDLORD_IDENTITY"
          onNext={() => navigate("/tasks/AGENT_LICENSE")}
          onBack={() => navigate("/timeline?phase=DURING")}
        />
      )}
    </TaskCompletionBoundary>
  );
}
