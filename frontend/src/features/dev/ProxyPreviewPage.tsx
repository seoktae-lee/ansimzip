import { useNavigate, useSearchParams } from "react-router";
import { ProxyCheck } from "@/features/tasks/ProxyCheck";
import { comparePreviewAccountName } from "@/mocks/proxy";

const STATES = {
  ready: "9 · 대리인이 왔어요",
  landlord: "S6 · 집주인이 직접 왔어요",
  missing: "S4 · 등기부 없음",
  mismatch: "통장 이름이 달라요",
} as const;

export default function ProxyPreviewPage() {
  const [params, setParams] = useSearchParams();
  const navigate = useNavigate();
  const requested = params.get("state");
  const identityStatus =
    params.get("identityStatus") === "DONE"
      ? "DONE"
      : params.get("identityStatus") === "SKIPPED"
        ? "SKIPPED"
        : "TODO";
  const state =
    requested === "landlord" || requested === "missing" || requested === "mismatch"
      ? requested
      : "ready";
  return (
    <>
      <aside
        data-preview-controls
        className="bg-surface text-label m-6 space-y-2 rounded-md p-3"
        aria-label="개발용 미리보기"
      >
        <p>개발용 예시 · 이름과 완료 상태는 저장하지 않아요</p>
        <p>일치 예시 이름: 김안심</p>
        <label className="flex items-center gap-2">
          시안 상태
          <select
            value={state}
            onChange={(event) => setParams({ state: event.target.value, identityStatus })}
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
      <ProxyCheck
        key={state}
        registryName={state === "missing" ? null : "김○○"}
        compareAccountName={state === "missing" ? undefined : comparePreviewAccountName}
        initialVisitor={state === "landlord" ? "LANDLORD" : "PROXY"}
        initialAccountName={state === "mismatch" ? "이예시" : ""}
        contract={{ deposit: "8,000만 원", term: "2년" }}
        identityHref="/dev/identity?state=ready"
        onBack={() =>
          navigate(
            `/timeline/preview?state=${identityStatus === "DONE" ? "identityDone" : identityStatus === "SKIPPED" ? "identitySkipped" : "empty"}`,
          )
        }
        onDone={() =>
          navigate(`/timeline/preview?state=proxyDone&identityStatus=${identityStatus}`)
        }
        onSkip={() =>
          navigate(`/timeline/preview?state=proxySkipped&identityStatus=${identityStatus}`)
        }
      />
    </>
  );
}
