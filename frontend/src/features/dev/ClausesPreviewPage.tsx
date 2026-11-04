import { useNavigate, useSearchParams } from "react-router";
import { StandardClauseCheck } from "@/features/tasks/StandardClauseCheck";
import { previewStandardClauses } from "@/mocks/standardClauses";
import type { ClauseSelections } from "@/features/tasks/clauseModel";
import { updatePreviewTask } from "./previewTaskStates";
const VIEWS = {
  idle: "12 · 대조 전",
  missing: "일부 특약 없음",
  included: "모두 있음",
  unclear: "판단 어려움",
  empty: "목록 없음",
  loading: "원문 불러오는 중",
  error: "원문 조회 실패",
} as const;
export default function ClausesPreviewPage() {
  const [params, setParams] = useSearchParams();
  const navigate = useNavigate();
  const requested = params.get("view");
  const view =
    requested && Object.hasOwn(VIEWS, requested) ? (requested as keyof typeof VIEWS) : "idle";
  const selections: ClauseSelections =
    view === "missing"
      ? { PREVIEW_1: "INCLUDED", PREVIEW_2: "MISSING" }
      : view === "included"
        ? { PREVIEW_1: "INCLUDED", PREVIEW_2: "INCLUDED" }
        : view === "unclear"
          ? { PREVIEW_1: "MISSING", PREVIEW_2: "UNCLEAR" }
          : {};
  const changeView = (value: string) =>
    setParams((previous) => {
      const next = new URLSearchParams(previous);
      next.set("view", value);
      return next;
    });
  const returnTimeline = (status: "DONE" | "SKIPPED") =>
    navigate(
      `/timeline/preview?state=progress&taskStates=${updatePreviewTask(params.get("taskStates"), 4, status)}`,
    );
  return (
    <>
      <aside data-preview-controls className="bg-surface text-label m-6 space-y-2 rounded-md p-3">
        <p>개발용 예시 · 실제 표준 특약 원문이 아닙니다. 법률 문안으로 사용하지 마세요</p>
        <p>AI 대조·원문 조회·완료 저장은 실행하지 않아요</p>
        <label className="flex items-center gap-2">
          대조 상태
          <select
            value={view}
            onChange={(event) => changeView(event.target.value)}
            className="bg-surface-2 min-h-11 min-w-0 flex-1 rounded-sm px-2"
          >
            {Object.entries(VIEWS).map(([key, label]) => (
              <option key={key} value={key}>
                {label}
              </option>
            ))}
          </select>
        </label>
      </aside>
      <StandardClauseCheck
        key={view}
        clauses={view === "empty" ? [] : previewStandardClauses}
        initialSelections={selections}
        state={view === "loading" || view === "error" ? view : "ready"}
        onRetry={() => changeView("idle")}
        onBack={() =>
          navigate(
            `/timeline/preview?state=progress&taskStates=${params.get("taskStates") ?? "TODO,TODO,TODO,TODO,TODO"}`,
          )
        }
        onDone={() => returnTimeline("DONE")}
        onSkip={() => returnTimeline("SKIPPED")}
      />
    </>
  );
}
