import { useNavigate, useSearchParams } from "react-router";
import { LandlordIdentity } from "@/features/tasks/LandlordIdentity";

const STATES = {
  ready: "8 · 등기부 있음",
  missing: "S4 · 등기부 없음",
  mismatch: "S5 · 이름이 달라요",
} as const;

export default function IdentityPreviewPage() {
  const [params, setParams] = useSearchParams();
  const navigate = useNavigate();
  const requested = params.get("state");
  const state = requested === "missing" || requested === "mismatch" ? requested : "ready";
  return (
    <>
      <aside
        data-preview-controls
        className="bg-surface text-label m-6 space-y-2 rounded-md p-3"
        aria-label="개발용 미리보기"
      >
        <p>개발용 예시 · 이름과 완료 상태는 저장하지 않아요</p>
        <label className="flex items-center gap-2">
          시안 상태
          <select
            className="bg-surface-2 min-h-11 min-w-0 flex-1 rounded-sm px-2"
            value={state}
            onChange={(event) => setParams({ state: event.target.value })}
          >
            {Object.entries(STATES).map(([value, label]) => (
              <option key={value} value={value}>
                {label}
              </option>
            ))}
          </select>
        </label>
      </aside>
      <LandlordIdentity
        key={state}
        registry={
          state === "missing" ? null : { displayName: "김○○", ownerCount: 1, sourceDate: "10.20" }
        }
        initialAnswer={state === "mismatch" ? "different" : null}
        onBack={() => navigate("/timeline/preview?state=empty")}
        onDone={() => navigate("/timeline/preview?state=identityDone")}
        onSkip={() => navigate("/timeline/preview?state=identitySkipped")}
        onProxy={() => navigate("/dev/proxy?state=ready&identityStatus=TODO")}
      />
    </>
  );
}
