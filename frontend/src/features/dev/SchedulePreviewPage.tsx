import { useRef, useState } from "react";
import { useNavigate, useSearchParams } from "react-router";
import { ManualSchedule } from "@/features/schedule/ManualSchedule";
import { emptySchedule } from "@/features/schedule/manualModel";
import { useLoginSheet } from "@/lib/loginSheet";
import { useSchedulePreview } from "./schedulePreviewState";
const STATES = {
  empty: "6 · 빈 날짜",
  prefilled: "날짜 미리 채움",
  guest: "비로그인",
  loading: "날짜 불러오는 중",
  error: "불러오기 실패",
  saveError: "저장 실패·재시도",
} as const;
export default function SchedulePreviewPage() {
  const flow = useSchedulePreview();
  const login = useLoginSheet();
  const navigate = useNavigate();
  const [params, setParams] = useSearchParams();
  const requested = params.get("view");
  const view =
    requested && Object.hasOwn(STATES, requested) ? (requested as keyof typeof STATES) : "empty";
  const [retried, setRetried] = useState(false);
  const failed = useRef(false);
  return (
    <>
      <aside
        data-preview-controls
        aria-label="개발용 미리보기"
        className="bg-surface text-label m-6 space-y-2 rounded-md p-3"
      >
        <p>개발용 예시 · 날짜는 이 화면과 결과 화면 사이에서만 유지돼요. 새로고침하면 사라져요.</p>
        <label className="flex items-center gap-2">
          시안 상태
          <select
            className="bg-surface-2 min-h-11 min-w-0 flex-1 rounded-sm px-2"
            value={view}
            onChange={(event) => {
              failed.current = false;
              setRetried(false);
              const next = new URLSearchParams(params);
              next.set("view", event.target.value);
              setParams(next);
            }}
          >
            {Object.entries(STATES).map(([value, label]) => (
              <option key={value} value={value}>
                {label}
              </option>
            ))}
          </select>
        </label>
      </aside>
      <ManualSchedule
        key={`${view}-${retried}`}
        initialDraft={
          flow.draft ??
          (view === "prefilled"
            ? {
                ...emptySchedule(),
                downPaymentDate: "2026-11-10",
                downPaymentTime: "14:00",
                balanceDate: "2026-11-20",
                brokerFeeDate: "2026-11-20",
                registryCheckDate: "2026-11-10",
              }
            : undefined)
        }
        access={
          view === "guest"
            ? "guest"
            : view === "loading"
              ? "loading"
              : view === "error" && !retried
                ? "error"
                : "member"
        }
        onBack={() => navigate("/timeline/preview?state=empty")}
        onLogin={login.open}
        onRetry={() => setRetried(true)}
        onSave={async (draft) => {
          await new Promise((resolve) => setTimeout(resolve, 500));
          if (view === "saveError" && !failed.current) {
            failed.current = true;
            throw new Error("Preview save failure");
          }
          flow.apply(draft);
          navigate(`/timeline/manual-preview${params.toString() ? `?${params}` : ""}`);
        }}
      />
    </>
  );
}
