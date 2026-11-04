import { useNavigate, useSearchParams } from "react-router";
import { DuringTimeline } from "@/features/timeline/DuringTimeline";
import { TimelinePhaseBar } from "@/features/timeline/TimelinePhaseBar";
import { parsePreviewTaskStates } from "./previewTaskStates";
import { createDuringPreview } from "@/mocks/timeline-during";

const STATES = {
  empty: "1 · 날짜 미정",
  identityDone: "집주인 확인 완료",
  identitySkipped: "집주인 확인 나중에",
  proxySkipped: "대리인 확인 나중에",
  proxyDone: "대리인 확인 완료",
  agentReady: "중개사 확인 전",
  agentDone: "중개사 확인 완료",
  agentSkipped: "중개사 확인 나중에",
  progress: "7 · 2개 완료",
  complete: "7-1 · 모두 완료",
  skipped: "나중에 할 일 남음",
} as const;

export default function TimelinePreviewPage() {
  const [params, setParams] = useSearchParams();
  const navigate = useNavigate();
  const requested = params.get("state");
  const state =
    requested === "progress" ||
    requested === "complete" ||
    requested === "skipped" ||
    requested === "identityDone" ||
    requested === "identitySkipped" ||
    requested === "proxySkipped" ||
    requested === "proxyDone" ||
    requested === "agentReady" ||
    requested === "agentDone" ||
    requested === "agentSkipped"
      ? requested
      : "empty";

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
  const data = createDuringPreview(state, identityStatus, proxyStatus);
  const override = parsePreviewTaskStates(params.get("taskStates"));
  if (override)
    data.tasks = data.tasks.map((task, index) => ({ ...task, status: override[index] }));

  return (
    <>
      <TimelinePhaseBar value="DURING" onChange={(phase) => navigate(`/timeline?phase=${phase}`)} />
      <div className="px-6 pb-8">
        <aside
          data-preview-controls
          className="bg-surface text-label mb-4 space-y-2 rounded-md p-3"
          aria-label="개발용 미리보기"
        >
          <p>개발용 예시 · 입력·저장되지 않아요</p>
          <label className="flex items-center gap-2">
            시안 상태
            <select
              value={state}
              onChange={(event) => setParams({ state: event.target.value })}
              className="bg-surface-2 min-h-11 min-w-0 flex-1 rounded-sm px-2"
            >
              {Object.entries(STATES).map(([value, title]) => (
                <option key={value} value={value}>
                  {title}
                </option>
              ))}
            </select>
          </label>
        </aside>
        <DuringTimeline
          data={data}
          taskHref={(task) =>
            task.taskCode === "LANDLORD_IDENTITY"
              ? "/dev/identity?state=ready"
              : task.taskCode === "PROXY_CHECK"
                ? `/dev/proxy?state=ready&identityStatus=${data.tasks[0].status}`
                : task.taskCode === "AGENT_LICENSE"
                  ? `/dev/agent?state=idle&identityStatus=${data.tasks[0].status}&proxyStatus=${data.tasks[1].status}`
                  : task.taskCode === "CONTRACT_LEDGER_MATCH"
                    ? `/dev/ledger?state=idle&taskStates=${data.tasks.map((task) => task.status).join(",")}`
                    : task.taskCode === "STANDARD_CLAUSE"
                      ? `/dev/clauses?view=idle&taskStates=${data.tasks.map((task) => task.status).join(",")}`
                      : `/tasks/${task.taskCode}`
          }
          onAfter={() => navigate("/timeline?phase=AFTER")}
        />
      </div>
    </>
  );
}
