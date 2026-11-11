import { useState } from "react";
import { useSearchParams } from "react-router";
import { LoginSheet } from "@/components/app/LoginSheet";
import { ActionButton } from "@/components/app/ActionButton";
import { StepHeader } from "@/components/app/StepHeader";
const VIEWS = {
  ready: "카카오·구글 선택",
  googleError: "구글 실패",
  googleCancel: "구글 취소",
  embedded: "내장 브라우저",
  kakaoCancel: "카카오 취소",
  kakaoError: "카카오 실패",
} as const;
export default function LoginPreviewPage() {
  const [params, setParams] = useSearchParams();
  const requested = params.get("view");
  const view =
    requested && Object.hasOwn(VIEWS, requested) ? (requested as keyof typeof VIEWS) : "ready";
  const [open, setOpen] = useState(false);
  return (
    <>
      <StepHeader context="로그인 미리보기" />
      <div className="space-y-5 px-6 py-4">
        <h1 className="font-display text-title">로그인 상태 예시</h1>
        <p className="text-body text-fg-muted">
          실제 구글·카카오 요청 없이 화면만 확인해요. 예시 성공은 실제 로그인으로 처리하지 않아요.
        </p>
        <label className="text-label block">
          시안 상태
          <select
            value={view}
            onChange={(event) => {
              setOpen(false);
              setParams({ view: event.target.value });
            }}
            className="bg-surface-2 mt-2 min-h-11 w-full rounded-sm px-3"
          >
            {Object.entries(VIEWS).map(([value, label]) => (
              <option key={value} value={value}>
                {label}
              </option>
            ))}
          </select>
        </label>
        <ActionButton
          onClick={() => {
            setOpen(true);
          }}
        >
          로그인 시트 열기
        </ActionButton>
      </div>
      <LoginSheet
        key={view}
        open={open}
        onOpenChange={setOpen}
        kakaoAction={async () => {
          await new Promise((resolve) => setTimeout(resolve, 300));
          if (view === "kakaoError") throw new Error("Preview");
          return "cancelled";
        }}
        embedded={view === "embedded"}
        googleAction={async () => {
          await new Promise((resolve) => setTimeout(resolve, 300));
          if (view === "googleError") throw new Error("Preview");
          return "cancelled";
        }}
      />
    </>
  );
}
