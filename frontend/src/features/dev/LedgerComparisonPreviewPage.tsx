import { Navigate, useLocation, useNavigate, useSearchParams } from "react-router";
import { LedgerComparison } from "@/features/tasks/LedgerComparison";
import { useLedgerFlow } from "@/features/tasks/ledgerState";
import { createComparisonEvidence } from "@/mocks/ledgerComparison";
import { updatePreviewTask } from "./previewTaskStates";
const VIEWS = {
  matched: "11 · 비교 일치",
  different: "동호·이름 불일치",
  noRegistry: "S4 · 등기부 없음",
  noUnit: "호실 없음",
  missing: "공식 서류 확인 전",
  loading: "조회 중",
  error: "조회 실패",
} as const;
export default function LedgerComparisonPreviewPage() {
  const { draft, basePath } = useLedgerFlow();
  const [params, setParams] = useSearchParams();
  const location = useLocation();
  const navigate = useNavigate();
  const requested = params.get("view");
  const view =
    requested && Object.hasOwn(VIEWS, requested) ? (requested as keyof typeof VIEWS) : "matched";
  if (!draft) return <Navigate to={`${basePath}${location.search}`} replace />;
  const changeView = (value: string) =>
    setParams((previous) => {
      const next = new URLSearchParams(previous);
      next.set("view", value);
      return next;
    });
  const returnTimeline = (status: "DONE" | "SKIPPED") =>
    navigate(
      `/timeline/preview?state=progress&taskStates=${updatePreviewTask(params.get("taskStates"), 3, status)}`,
    );
  return (
    <>
      <aside data-preview-controls className="bg-surface text-label m-6 space-y-2 rounded-md p-3">
        <p>개발용 예시 · 공식 조회·완료 저장은 하지 않아요</p>
        <label className="flex items-center gap-2">
          대조 상태
          <select
            className="bg-surface-2 min-h-11 min-w-0 flex-1 rounded-sm px-2"
            value={view}
            onChange={(event) => changeView(event.target.value)}
          >
            {Object.entries(VIEWS).map(([key, label]) => (
              <option key={key} value={key}>
                {label}
              </option>
            ))}
          </select>
        </label>
        <details>
          <summary className="min-h-11 py-3">입력 전달값 확인</summary>
          <pre data-ledger-draft className="text-caption overflow-x-auto">
            {JSON.stringify(draft, null, 2)}
          </pre>
        </details>
      </aside>
      <LedgerComparison
        key={view}
        draft={draft}
        evidence={createComparisonEvidence(view)}
        state={view === "loading" || view === "error" ? view : "ready"}
        onEdit={() =>
          navigate(
            basePath === "/dev/compare"
              ? "/dev/ledger?state=prefilled"
              : `${basePath}${location.search}`,
          )
        }
        onRetry={() => changeView("matched")}
        onDone={() => returnTimeline("DONE")}
        onSkip={() => returnTimeline("SKIPPED")}
        onNext={() =>
          navigate(
            `/dev/clauses?view=idle&taskStates=${params.get("taskStates") ?? "TODO,TODO,TODO,TODO,TODO"}`,
          )
        }
      />
    </>
  );
}
