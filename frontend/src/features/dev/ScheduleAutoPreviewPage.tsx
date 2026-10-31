import { useRef, useState } from "react";
import { useNavigate, useSearchParams } from "react-router";
import { ManualSchedule } from "@/features/schedule/ManualSchedule";
import { useLoginSheet } from "@/lib/loginSheet";
const STATES = {
  member: "로그인 · 입력 전",
  guest: "2 · 비로그인",
  loading: "로그인 확인 중",
  error: "로그인 확인 실패",
  checkError: "입력 확인 실패·재시도",
} as const;
export default function ScheduleAutoPreviewPage() {
  const [params, setParams] = useSearchParams();
  const requested = params.get("view");
  const view =
    requested && Object.hasOwn(STATES, requested) ? (requested as keyof typeof STATES) : "member";
  const [retried, setRetried] = useState(false);
  const failed = useRef(false);
  const login = useLoginSheet();
  const navigate = useNavigate();
  return (
    <>
      <aside
        data-preview-controls
        aria-label="개발용 미리보기"
        className="bg-surface text-label m-6 space-y-2 rounded-md p-3"
      >
        <p>입력 화면 예시예요. ‘일정 찾기’는 글자 수 확인만 하며 대화는 전송하지 않아요.</p>
        <label className="flex items-center gap-2">
          시안 상태
          <select
            value={view}
            className="bg-surface-2 min-h-11 min-w-0 flex-1 rounded-sm px-2"
            onChange={(event) => {
              setRetried(false);
              failed.current = false;
              setParams({ view: event.target.value });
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
        initialMode="auto"
        access={
          view === "guest"
            ? "guest"
            : view === "loading"
              ? "loading"
              : view === "error" && !retried
                ? "error"
                : "member"
        }
        onLogin={login.open}
        onRetry={() => setRetried(true)}
        onBack={() => navigate("/timeline/preview?state=empty")}
        onPreviewCheck={async () => {
          await new Promise((resolve) => setTimeout(resolve, 600));
          if (view === "checkError" && !failed.current) {
            failed.current = true;
            throw new Error("Preview check failure");
          }
        }}
      />
    </>
  );
}
