import { useEffect, useRef, useState } from "react";
import { useTranslation } from "react-i18next";
import { Check, LoaderCircle } from "lucide-react";
import { useNavigate, useSearchParams } from "react-router";
import { ManualSchedule } from "@/features/schedule/ManualSchedule";
import { ExtractionResult } from "@/features/schedule/ExtractionResult";
import type { ManualScheduleDraft } from "@/features/schedule/manualModel";
import { StepHeader } from "@/components/app/StepHeader";
import { BottomCTA } from "@/components/app/BottomCTA";
import { ActionButton } from "@/components/app/ActionButton";
import { extractionExample } from "@/mocks/scheduleExtraction";
import { useLoginSheet } from "@/lib/loginSheet";
import { useSchedulePreview } from "./schedulePreviewState";
const STATES = {
  member: "로그인 · 입력 전",
  guest: "2 · 비로그인",
  loading: "로그인 확인 중",
  error: "로그인 확인 실패",
  checkError: "추출 실패·재시도",
  partial: "일부 일정만 찾음",
  result: "5 · 일정 4개 예시",
  noDates: "일정 없음 예시",
} as const;
type View = keyof typeof STATES;
export default function ScheduleAutoPreviewPage() {
  const [params, setParams] = useSearchParams();
  const requested = params.get("view");
  const view = requested && Object.hasOwn(STATES, requested) ? (requested as View) : "member";
  return (
    <>
      <aside
        data-preview-controls
        aria-label="개발용 미리보기"
        className="bg-surface text-label m-6 space-y-2 rounded-md p-3"
      >
        <p>고정 일정 예시예요. 입력한 대화의 분석 결과가 아니며 대화를 전송하지 않아요.</p>
        <label className="flex items-center gap-2">
          시안 상태
          <select
            value={view}
            className="bg-surface-2 min-h-11 min-w-0 flex-1 rounded-sm px-2"
            onChange={(event) => {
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
      <PreviewCase key={view} view={view} />
    </>
  );
}
function PreviewCase({ view }: { view: View }) {
  const { t } = useTranslation();
  const [params] = useSearchParams();
  const flow = useSchedulePreview();
  const login = useLoginSheet();
  const navigate = useNavigate();
  const [stage, setStage] = useState<"input" | "pending" | "result" | "error">(
    view === "result" || view === "noDates" || view === "partial" ? "result" : "input",
  );
  const [retried, setRetried] = useState(false);
  const failed = useRef(false);
  const generation = useRef(0);
  useEffect(
    () => () => {
      generation.current++;
    },
    [],
  );
  function reset() {
    generation.current++;
    setStage("input");
  }
  async function start() {
    const request = ++generation.current;
    setStage("pending");
    await new Promise((resolve) => setTimeout(resolve, 800));
    if (request !== generation.current) return;
    if (view === "checkError" && !failed.current) {
      failed.current = true;
      setStage("error");
    } else setStage("result");
  }
  function move(draft: ManualScheduleDraft | null, timeline: boolean) {
    if (draft) flow.apply(draft);
    const next = new URLSearchParams(params);
    next.set("view", "empty");
    next.set("origin", "chat-example");
    navigate(`${timeline ? "/timeline/manual-preview" : "/dev/schedule"}?${next}`);
  }
  if (stage === "result")
    return (
      <ExtractionResult
        cards={
          view === "noDates"
            ? []
            : view === "partial"
              ? extractionExample.filter((card) => card.field === "balanceDate")
              : extractionExample
        }
        base={flow.draft}
        onBack={reset}
        onConfirm={(draft) => move(draft, true)}
        onEdit={(draft) => move(draft, false)}
        onEmptyEdit={() => move(null, false)}
      />
    );
  if (stage === "pending" || stage === "error")
    return (
      <>
        <StepHeader context={t("app.schedule")} onBack={reset} />
        <section className="space-y-4 px-6 pt-4 pb-8">
          <h1 className="font-display text-title">
            {t(stage === "pending" ? "extraction.pendingTitle" : "extraction.errorTitle")}
          </h1>
          <p className="text-body text-fg-muted" role={stage === "error" ? "alert" : undefined}>
            {t(stage === "pending" ? "extraction.pendingIntro" : "extraction.errorIntro")}
          </p>
          {stage === "pending" && (
            <div role="status" aria-live="polite">
              <div className="bg-surface-2 h-2 overflow-hidden rounded-full">
                <div className="bg-lime h-full w-1/2 animate-pulse" />
              </div>
              <ol className="mt-6 space-y-5">
                {(["maskStep", "prepareStep", "resultStep"] as const).map((key, index) => (
                  <li key={key} className="text-label flex items-center gap-3">
                    {index === 0 ? (
                      <Check className="text-lime size-6" aria-hidden />
                    ) : index === 1 ? (
                      <LoaderCircle className="text-lime size-6 animate-spin" aria-hidden />
                    ) : (
                      <span className="bg-surface-2 size-6 rounded-full" aria-hidden />
                    )}
                    {t(`extraction.${key}`)}
                  </li>
                ))}
              </ol>
            </div>
          )}
        </section>
        {stage === "pending" ? (
          <div className="bg-ink sticky bottom-0 mt-auto space-y-3 px-6 pt-3 pb-[max(1rem,env(safe-area-inset-bottom))]">
            <ActionButton variant="secondary" onClick={reset}>
              {t("extraction.cancel")}
            </ActionButton>
            <p className="text-caption text-fg-dim text-center">{t("extraction.cancelNote")}</p>
          </div>
        ) : (
          <BottomCTA
            primary={{ label: t("extraction.retry"), onClick: () => void start() }}
            secondary={{ label: t("extraction.restart"), onClick: reset }}
            note={t("scheduleReview.previewNote")}
          />
        )}
      </>
    );
  return (
    <ManualSchedule
      key={String(retried)}
      initialMode="auto"
      initialDraft={flow.draft ?? undefined}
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
      onPreviewCheck={start}
    />
  );
}
