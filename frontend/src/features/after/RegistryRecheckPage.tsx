import { useEffect, useRef, useState } from "react";
import { Lock } from "lucide-react";
import { useTranslation } from "react-i18next";
import { useNavigate } from "react-router";
import { BottomCTA } from "@/components/app/BottomCTA";
import { CheckResultCard } from "@/components/app/CheckResultCard";
import { LoadingSteps } from "@/components/app/LoadingSteps";
import { PdfUploadBox } from "@/components/app/PdfUploadBox";
import { RegistryNotice } from "@/components/app/RegistryNotice";
import { StepHeader } from "@/components/app/StepHeader";
import { RegistryFailure, type StepPosition } from "@/features/before/RegistryFailure";
import { easyLinkState } from "@/features/easy/easyModel";
import { toFailure } from "@/features/before/registryFailureCode";
import { formatTimelineDate } from "@/features/timeline/model";
import { isApiError } from "@/lib/api";
import { formatShortDate } from "@/lib/dday";
import { useJob } from "@/lib/api/jobs";
import { useRegistryCheck, useSavedRegistryCheck } from "@/lib/api/registry";
import { useLoginSheet } from "@/lib/loginSheet";
import { formatKrw } from "@/lib/money";
import type { RegistryCheckResponse } from "@/types/api";
import { seoulToday, withYear, type RecheckCode } from "./afterModel";
import {
  getLoanCard,
  needsFreshCopy,
  RECHECK_PURPOSE,
  shouldAutoFinish,
  shouldOfferManualFinish,
  shouldOfferFinishRetry,
} from "./recheckModel";
import { useAfterTaskFinish } from "./useAfterTaskFinish";
import { useAfterTimeline } from "./useAfterTimeline";

const TIMELINE_PATH = "/timeline?phase=AFTER";

type View = { kind: "form" } | { kind: "job"; jobId: string } | { kind: "saved"; id: number };

/**
 * 계약 후 잔금 전 · 전입 다음 날 등기부 다시 보기 (API.md 8-7, 시안 "잔금 송금 전 확인 결과 화면").
 * 올리는 화면은 PDF 칸만, 결과는 "계약일 이후 접수된 대출 여부" 카드 하나. 주소는 서버가 내 계약 주소로 대조한다.
 * 계약 전 결과와 비교해야 해서 로그인이 필요하다(서버도 비로그인은 401). 결과는 늘 저장되므로 resultId 로 다시 읽는다.
 */
export default function RegistryRecheckPage({ taskCode }: { taskCode: RecheckCode }) {
  const { t, i18n } = useTranslation();
  const navigate = useNavigate();
  const loginSheet = useLoginSheet();
  const { query, timeline, guest } = useAfterTimeline();
  const row = timeline?.rows.find((r) => r.taskCode === taskCode);
  const position: StepPosition | undefined =
    row && timeline
      ? { phase: "AFTER", order: row.position, total: timeline.totalCount }
      : undefined;
  const today = query.data?.today ?? seoulToday();

  const [file, setFile] = useState<File | null>(null);
  const [showErrors, setShowErrors] = useState(false);
  const [view, setView] = useState<View>({ kind: "form" });
  const submit = useRegistryCheck();

  const toTimeline = () => navigate(TIMELINE_PATH);
  const backToForm = () => {
    setView({ kind: "form" });
    submit.reset();
  };
  const chooseOtherFile = () => {
    setFile(null);
    backToForm();
  };
  const kept = t("after.registry.failedKept");

  function analyze() {
    if (!file) {
      setShowErrors(true);
      return;
    }
    submit.mutate(
      { file, purpose: RECHECK_PURPOSE[taskCode] },
      { onSuccess: (accepted) => setView({ kind: "job", jobId: accepted.jobId }) },
    );
  }

  // 401 이면 api.ts 가 로그인 시트를 이미 연다. 화면은 로그인 안내로 돌아간다
  const authLost = submit.isError && isApiError(submit.error, "AUTH_REQUIRED");
  if (guest || authLost) {
    return (
      <>
        <StepHeader position={position} onBack={toTimeline} />
        <div className="flex flex-col gap-3 px-6 pb-6">
          <Intro taskCode={taskCode} />
          <section className="border-lime flex flex-col gap-2 rounded-lg border p-5">
            <h2 className="text-heading text-fg font-bold">{t("after.registry.guestTitle")}</h2>
            <p className="text-body text-fg-muted">{t("after.registry.guestDesc")}</p>
          </section>
        </div>
        <BottomCTA
          primary={{ label: t("after.registry.login"), onClick: loginSheet.open }}
          note={<PdfNote />}
        />
      </>
    );
  }

  if (submit.isError && isApiError(submit.error)) {
    return (
      <RegistryFailure
        code={toFailure(submit.error.code)}
        kept={kept}
        position={position}
        onBack={backToForm}
        onRetry={chooseOtherFile}
      />
    );
  }

  if (view.kind !== "form") {
    return (
      <RecheckResult
        key={view.kind === "job" ? view.jobId : `saved-${view.id}`}
        taskCode={taskCode}
        view={view}
        position={position}
        kept={kept}
        onBack={toTimeline}
        onRetry={backToForm}
        onOtherFile={chooseOtherFile}
      />
    );
  }

  // 할 날이 아직 안 왔으면 오늘 뗀 등기부로는 그 사이 기록을 못 본다. 막지는 않고 알려만 준다
  const notYet = !!row?.dueDate && row.dueDate > today;

  // 지운다는 약속은 PdfUploadBox 안에 이미 있어 하단 안내문은 두지 않는다
  return (
    <>
      <StepHeader position={position} onBack={toTimeline} />
      <div className="flex flex-col gap-4 px-6 pb-6">
        <Intro taskCode={taskCode} />
        {row?.dueDate && (
          <p
            role={notYet ? "note" : undefined}
            className="bg-surface text-label text-fg rounded-md p-3"
          >
            {t(notYet ? `after.registry.notYet.${taskCode}` : `after.registry.when.${taskCode}`, {
              date: withYear(row.dueDate, today, formatTimelineDate(row.dueDate, i18n.language)),
            })}
          </p>
        )}
        <div>
          <PdfUploadBox file={file} onChange={setFile} />
          {showErrors && !file && (
            <p role="alert" className="text-label text-fg mt-1.5">
              {t("before.registry.fileRequired")}
            </p>
          )}
        </div>
        {row?.registryCheckId != null && (
          <button
            type="button"
            onClick={() => setView({ kind: "saved", id: row.registryCheckId! })}
            className="text-label text-lime self-start py-2 font-semibold"
          >
            {t("after.registry.lastResult")}
          </button>
        )}
      </div>

      <BottomCTA
        primary={{
          label: t("after.registry.analyze"),
          onClick: analyze,
          loading: submit.isPending,
        }}
      />
    </>
  );
}

function Intro({ taskCode }: { taskCode: RecheckCode }) {
  const { t } = useTranslation();
  return (
    <div>
      <h1 className="font-display text-title text-fg whitespace-pre-line">
        {t(`after.${taskCode}.title`)}
      </h1>
      <p className="text-body text-fg-muted mt-2">{t(`after.${taskCode}.intro`)}</p>
    </div>
  );
}

function PdfNote() {
  const { t } = useTranslation();
  return (
    <span className="inline-flex items-center gap-1.5">
      <Lock className="size-3.5" aria-hidden />
      {t("after.registry.pdfNote")}
    </span>
  );
}

/** 읽는 중 → 결과. 방금 올린 것(job)과 지난 결과(saved) 모두 저장된 결과를 GET 으로 읽는다 */
function RecheckResult({
  taskCode,
  view,
  position,
  kept,
  onBack,
  onRetry,
  onOtherFile,
}: {
  taskCode: RecheckCode;
  view: Exclude<View, { kind: "form" }>;
  position?: StepPosition;
  kept: string;
  onBack: () => void;
  onRetry: () => void;
  onOtherFile: () => void;
}) {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const jobId = view.kind === "job" ? view.jobId : null;
  const { data: job, isTimedOut, isError } = useJob<RegistryCheckResponse>(jobId);
  const resultId =
    view.kind === "saved" ? view.id : job?.status === "DONE" ? (job.resultId ?? null) : null;
  const saved = useSavedRegistryCheck(resultId);
  const result = saved.data ?? job?.result;

  // 문제없는 결과면 할 일을 끝낸다. 화면은 그대로 두고(시안에 "다 했어요" 없음) 저장만 한다.
  // 확인 필요면 사용자가 "확인 끝났어요"를 눌러 끝내고, 그때는 타임라인으로 돌아간다
  const manual = useRef(false);
  const done = useAfterTaskFinish(taskCode, () => {
    if (manual.current) onBack();
  });
  const finish = done.finish;
  const finished = useRef(false);
  const autoFinish = !!result && shouldAutoFinish(view.kind === "job", result);
  useEffect(() => {
    if (!autoFinish || finished.current) return;
    finished.current = true;
    finish();
  }, [autoFinish, finish]);

  if (job?.status === "FAILED" || isError || saved.isError) {
    return (
      <RegistryFailure
        code={toFailure(job?.error?.code)}
        kept={kept}
        position={position}
        onBack={onRetry}
        onRetry={onOtherFile}
      />
    );
  }

  if (!result) {
    return (
      <>
        <StepHeader position={position} onBack={onRetry} />
        <div className="px-6 pb-6">
          <LoadingSteps
            title={t("before.registry.reading")}
            steps={job?.steps ?? []}
            isTimedOut={isTimedOut}
          />
        </div>
      </>
    );
  }

  const card = getLoanCard(result);
  const needsCheck = card.result === "NEEDS_CHECK";
  const stale = needsFreshCopy(result);
  const otherFile = { label: t("before.registry.otherFile"), onClick: onOtherFile };
  const toTimeline = { label: t("after.registry.toTimeline"), onClick: onBack };
  const manualFinish = {
    label: t("after.registry.checkedDone"),
    loading: done.saving,
    onClick: () => {
      manual.current = true;
      finish();
    },
  };
  const retryFinish = shouldOfferFinishRetry(view.kind === "job", result, done.failed);
  const retry = {
    label: t("after.registry.retryFinish"),
    loading: done.saving,
    onClick: () => finish(),
  };
  const note = retryFinish ? (
    t("after.registry.autoFinishFailed")
  ) : done.failed ? (
    t("taskSave.failed")
  ) : (
    <PdfNote />
  );

  return (
    <>
      <StepHeader position={position} onBack={onBack} />
      <div className="flex flex-col gap-3 px-6 pb-6">
        <div className="flex flex-col gap-2">
          {needsCheck && (
            <span className="bg-amber text-ink text-label self-start rounded-sm px-2 py-1 font-semibold">
              {t("before.registry.result.needsCheckChip", { count: 1 })}
            </span>
          )}
          <h1 className="font-display text-title text-fg">
            {needsCheck
              ? t(`after.registry.result.needsCheckTitle.${taskCode}`)
              : t("after.registry.result.noIssueTitle")}
          </h1>
          <p className="text-caption text-fg-muted">
            {result.base ? t("after.registry.result.base") : t("after.registry.result.noBase")}
          </p>
        </div>

        {stale && (
          <p
            role="status"
            className="border-amber bg-amber-tint text-body text-fg rounded-md border p-4"
          >
            {result.issuedAt
              ? t("after.registry.result.stale", {
                  date: formatShortDate(result.issuedAt.slice(0, 10)),
                })
              : t("after.registry.result.staleUnknown")}
          </p>
        )}
        {result.pendingApplication && (
          <p
            role="status"
            className="border-amber bg-amber-tint text-body text-fg rounded-md border p-4"
          >
            {t("before.registry.result.pending")}
          </p>
        )}

        <CheckResultCard title={t("after.registry.result.loanTitle")} result={card.result}>
          {card.newItems.length > 0 && (
            <ul className="text-label text-fg mb-2 flex flex-col gap-1">
              {card.newItems.map((item) => (
                <li key={item.receiptNo}>
                  {t("after.registry.result.loanItem", {
                    date: formatShortDate(item.receiptDate),
                    amount:
                      item.maxClaimAmount === null
                        ? t("before.registry.result.mortgage.unknownAmount")
                        : formatKrw(item.maxClaimAmount),
                  })}
                </li>
              ))}
            </ul>
          )}
          <p className="text-fg-muted">
            {needsCheck
              ? t(`after.registry.result.loanAsk.${taskCode}`)
              : t("after.registry.result.loanNone")}
          </p>
          {result.mortgage.isSourceMismatch && (
            <p className="text-caption text-amber mt-2">
              {t("before.registry.result.sourceMismatch")}
            </p>
          )}
        </CheckResultCard>

        <RegistryNotice />
      </div>

      <BottomCTA
        primary={
          stale
            ? { label: t("after.registry.freshFile"), onClick: onOtherFile }
            : needsCheck
              ? {
                  // 문구 화면을 따로 만들지 않고 쉬운 말 탭 "부동산 용어 치환"으로 보낸다(2026-11-14 결정).
                  // 시작 문장만 채우고 보내지는 않는다(하루 횟수는 사용자가 누를 때만 쓴다)
                  label: t("after.registry.ask"),
                  variant: "check",
                  onClick: () =>
                    navigate("/easy", {
                      state: easyLinkState("REPHRASE", t("after.registry.askDraft")),
                    }),
                }
              : toTimeline
        }
        secondary={
          stale
            ? toTimeline
            : shouldOfferManualFinish(result)
              ? manualFinish
              : retryFinish
                ? retry
                : otherFile
        }
        note={note}
      />
    </>
  );
}
