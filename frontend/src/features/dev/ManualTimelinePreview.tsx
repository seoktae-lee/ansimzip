import { Link, useNavigate, useSearchParams } from "react-router";
import { DuringTimeline } from "@/features/timeline/DuringTimeline";
import { TimelinePhaseBar } from "@/features/timeline/TimelinePhaseBar";
import { manualPreviewTimeline, emptySchedule } from "@/features/schedule/manualModel";
import { useSchedulePreview } from "./schedulePreviewState";
import { parsePreviewTaskStates } from "./previewTaskStates";
export default function ManualTimelinePreview() {
  const flow = useSchedulePreview();
  const navigate = useNavigate();
  const [params] = useSearchParams();
  const data = manualPreviewTimeline(flow.draft ?? emptySchedule());
  if (params.get("origin") === "chat-example")
    data.events = data.events.map((event) => ({
      ...event,
      source: ["downPaymentDate", "balanceDate", "brokerFeeDate", "registryCheckDate"].includes(
        event.id,
      )
        ? "EXTRACTED"
        : event.source,
    }));
  const states = parsePreviewTaskStates(params.get("taskStates"));
  if (states) data.tasks = data.tasks.map((task, index) => ({ ...task, status: states[index] }));
  const editPath = `/dev/schedule${params.toString() ? `?${params}` : ""}`;
  return (
    <>
      <TimelinePhaseBar value="DURING" onChange={(phase) => navigate(`/timeline?phase=${phase}`)} />
      <div className="px-6 pb-8">
        <aside
          data-preview-controls
          className="bg-surface text-label mb-4 space-y-2 rounded-md p-3"
          aria-label="개발용 미리보기"
        >
          <p>
            {flow.draft ? "입력한 날짜를 반영한 예시예요." : "새로고침하면 입력한 날짜는 사라져요."}{" "}
            서버 저장·D-Day 계산·자동 재확인·알림 예약은 하지 않아요.
          </p>
          <Link
            className="text-lime focus-visible:ring-lime inline-flex min-h-11 items-center rounded-sm px-2 font-semibold focus-visible:ring-2"
            to={editPath}
          >
            일정 수정
          </Link>
        </aside>
        <DuringTimeline
          data={data}
          scheduleHref={editPath}
          onAfter={() => navigate("/timeline?phase=AFTER")}
        />
      </div>
    </>
  );
}
