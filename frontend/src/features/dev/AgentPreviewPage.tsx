import { useNavigate, useSearchParams } from "react-router";
import { AgentLicense } from "@/features/tasks/AgentLicense";
import { createBusinessPreview, lookupBusinessPreview } from "@/mocks/agent";
import type { BusinessStatus } from "@/types/api";

const STATES = {
  idle: "번호 입력 전",
  active: "10 · 계속 영업 중",
  suspended: "S7 · 휴업",
  closed: "S7 · 폐업",
  notRegistered: "S7 · 국세청에 없음",
  error: "S7 · 연결 실패",
} as const;
const STATUSES: Record<keyof typeof STATES, BusinessStatus> = {
  idle: "ACTIVE",
  active: "ACTIVE",
  suspended: "SUSPENDED",
  closed: "CLOSED",
  notRegistered: "NOT_REGISTERED",
  error: "ACTIVE",
};

export default function AgentPreviewPage() {
  const [params, setParams] = useSearchParams();
  const navigate = useNavigate();
  const requested = params.get("state");
  const state =
    requested && Object.hasOwn(STATES, requested) ? (requested as keyof typeof STATES) : "idle";
  const identityStatus =
    params.get("identityStatus") === "DONE"
      ? "DONE"
      : params.get("identityStatus") === "SKIPPED"
        ? "SKIPPED"
        : "TODO";
  const proxyStatus =
    params.get("proxyStatus") === "DONE"
      ? "DONE"
      : params.get("proxyStatus") === "SKIPPED"
        ? "SKIPPED"
        : "TODO";
  const previous = `identityStatus=${identityStatus}&proxyStatus=${proxyStatus}`;
  return (
    <>
      <aside
        data-preview-controls
        className="bg-surface text-label m-6 space-y-2 rounded-md p-3"
        aria-label="개발용 미리보기"
      >
        <p>개발용 예시 · 국세청에 조회하거나 완료 상태를 저장하지 않아요</p>
        <p>입력 예시: 123-45-67890 · 연결 실패 예시: 0000000000</p>
        <label className="flex items-center gap-2">
          시안 상태
          <select
            value={state}
            onChange={(event) =>
              setParams({ state: event.target.value, identityStatus, proxyStatus })
            }
            className="bg-surface-2 min-h-11 min-w-0 flex-1 rounded-sm px-2"
          >
            {Object.entries(STATES).map(([value, label]) => (
              <option key={value} value={value}>
                {label}
              </option>
            ))}
          </select>
        </label>
      </aside>
      <AgentLicense
        key={state}
        initialNumber={state === "idle" ? "" : "123-45-67890"}
        initialResult={
          state === "idle" || state === "error" ? undefined : createBusinessPreview(STATUSES[state])
        }
        initialError={state === "error"}
        lookup={({ businessNumber }) => lookupBusinessPreview(businessNumber, STATUSES[state])}
        onBack={() => navigate(`/timeline/preview?state=agentReady&${previous}`)}
        onNext={() => navigate("/tasks/CONTRACT_LEDGER_MATCH")}
        onDone={() => navigate(`/timeline/preview?state=agentDone&${previous}`)}
        onSkip={() => navigate(`/timeline/preview?state=agentSkipped&${previous}`)}
      />
    </>
  );
}
