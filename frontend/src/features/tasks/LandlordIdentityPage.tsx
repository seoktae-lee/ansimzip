import { TaskCompletionBoundary } from "./TaskCompletionBoundary";
import { LandlordIdentityCheck } from "./LandlordIdentityCheck";

export default function LandlordIdentityPage() {
  return (
    <TaskCompletionBoundary taskCode="LANDLORD_IDENTITY">
      {(completion) => <LandlordIdentityCheck {...completion} />}
    </TaskCompletionBoundary>
  );
}
