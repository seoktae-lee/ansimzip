import { TaskCompletionBoundary } from "./TaskCompletionBoundary";
import { useNavigate } from "react-router";
import { LandlordIdentity } from "./LandlordIdentity";

/** 조회 API 연결 전에는 확인하지 않은 소유자 정보나 완료 상태를 만들어 표시하지 않는다. */
export default function LandlordIdentityPage() {
  const navigate = useNavigate();
  return (
    <TaskCompletionBoundary taskCode="LANDLORD_IDENTITY">
      {(completion) => (
        <LandlordIdentity
          {...completion}
          registry={null}
          onBack={() => navigate("/timeline?phase=DURING")}
          onProxy={() => navigate("/tasks/PROXY_CHECK")}
          onNext={() => navigate("/tasks/PROXY_CHECK")}
        />
      )}
    </TaskCompletionBoundary>
  );
}
