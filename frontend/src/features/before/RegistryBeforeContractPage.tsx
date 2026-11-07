import { useState } from "react";
import { useTranslation } from "react-i18next";
import { useNavigate } from "react-router";
import { BottomCTA } from "@/components/app/BottomCTA";
import { FieldError } from "@/components/app/FieldError";
import { LinkCard } from "@/components/app/LinkCard";
import { PdfUploadBox } from "@/components/app/PdfUploadBox";
import { RegistryNotice } from "@/components/app/RegistryNotice";
import { StepHeader } from "@/components/app/StepHeader";
import { LoadingSteps } from "@/components/app/LoadingSteps";
import { isApiError } from "@/lib/api";
import { useJob } from "@/lib/api/jobs";
import { useRegistryCheck, useSavedRegistryCheck } from "@/lib/api/registry";
import { cn } from "@/lib/utils";
import type { AddressItem, RegistryCheckResponse } from "@/types/api";
import { AddressField, INPUT_CLASS } from "./AddressField";
import { getBeforePosition } from "./beforeTimelineModel";
import { RegistryResultView } from "./RegistryResultView";
import { useBeforeTaskFinish } from "./useBeforeTaskFinish";

const TIMELINE_PATH = "/timeline?phase=BEFORE";

/** 접수 실패(400·413)와 job 실패 코드 → 실패 화면 문구 키 */
const FAILURE_CODES = [
  "REGISTRY_NO_TEXT",
  "REGISTRY_NOT_REGISTRY",
  "REGISTRY_PARSE_FAILED",
  "REGISTRY_NOT_PDF",
  "FILE_TOO_LARGE",
] as const;
type FailureCode = (typeof FAILURE_CODES)[number] | "unknown";

const toFailure = (code: string | undefined): FailureCode =>
  (FAILURE_CODES as readonly string[]).includes(code ?? "") ? (code as FailureCode) : "unknown";

/**
 * 계약 전 1번 등기부 (API.md 8-7, 시안 p14 입력 → 5-3 읽는 중 → 결과 · 3-4 읽기 실패).
 * 비로그인은 결과를 job result 로만 받고, 로그인은 서버가 저장한 결과를 resultId 로 다시 읽는다. 입력값은 실패해도 화면에 남긴다.
 */
export default function RegistryBeforeContractPage() {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const [file, setFile] = useState<File | null>(null);
  const [landlordName, setLandlordName] = useState("");
  const [address, setAddress] = useState<AddressItem | null>(null);
  const [dong, setDong] = useState("");
  const [ho, setHo] = useState("");
  const [showErrors, setShowErrors] = useState(false);
  const [jobId, setJobId] = useState<string | null>(null);
  const submit = useRegistryCheck();

  const isFileMissing = showErrors && !file;
  const isNameMissing = showErrors && !landlordName.trim();
  const position = getBeforePosition("REGISTRY_BEFORE_CONTRACT");
  // 결과를 보고 다음으로 넘어가면 1번은 끝낸 것으로 센다. 다른 파일로 다시 보는 건 완료가 아니다.
  const done = useBeforeTaskFinish("REGISTRY_BEFORE_CONTRACT", () =>
    navigate("/tasks/DEFAULTER_LIST"),
  );
  const backToForm = () => {
    setJobId(null);
    submit.reset();
  };
  const chooseOtherFile = () => {
    setFile(null);
    backToForm();
  };

  function analyze() {
    if (!file || !landlordName.trim()) {
      setShowErrors(true);
      return;
    }
    submit.mutate(
      {
        file,
        purpose: "BEFORE_CONTRACT",
        landlordName: landlordName.trim(),
        jibunAddress: address?.jibunAddress,
        dong: dong.trim() || undefined,
        ho: ho.trim() || undefined,
      },
      { onSuccess: (accepted) => setJobId(accepted.jobId) },
    );
  }

  // 접수 단계에서 막힌 경우(PDF 아님 · 10MB 초과): 화면 전환 없이 실패 화면으로
  if (submit.isError && isApiError(submit.error)) {
    return (
      <RegistryFailure
        code={toFailure(submit.error.code)}
        position={position}
        onBack={backToForm}
        onRetry={chooseOtherFile}
      />
    );
  }

  if (jobId) {
    return (
      <RegistryJob
        jobId={jobId}
        position={position}
        onBack={backToForm}
        onOtherFile={chooseOtherFile}
        onNext={done.finish}
        nextSaving={done.saving}
        nextFailed={done.failed}
      />
    );
  }

  return (
    <>
      <StepHeader position={position} onBack={() => navigate(TIMELINE_PATH)} />
      <div className="flex flex-col gap-6 px-6 pb-6">
        <div>
          <h1 className="font-display text-title text-fg">{t("before.registry.title")}</h1>
          <p className="text-body text-fg-muted mt-2">{t("before.registry.desc")}</p>
        </div>

        <div>
          <PdfUploadBox file={file} onChange={setFile} />
          {isFileMissing && (
            <p role="alert" className="text-label text-fg mt-1.5">
              {t("before.registry.fileRequired")}
            </p>
          )}
        </div>

        <div>
          <label htmlFor="landlord-name" className="text-heading text-fg font-bold">
            {t("before.registry.nameLabel")}
          </label>
          <input
            id="landlord-name"
            value={landlordName}
            onChange={(event) => setLandlordName(event.target.value)}
            maxLength={100}
            autoComplete="off"
            placeholder={t("before.registry.namePlaceholder")}
            aria-invalid={isNameMissing || undefined}
            className={cn(INPUT_CLASS, "mt-2", isNameMissing && "border-fg")}
          />
          <FieldError reason={isNameMissing ? "REQUIRED" : undefined} />
          <p className="text-caption text-fg-muted mt-1.5">{t("before.registry.nameHint")}</p>
        </div>

        <AddressField
          id="registry-address"
          address={address}
          onSelect={setAddress}
          dong={dong}
          onDong={setDong}
          ho={ho}
          onHo={setHo}
        />
      </div>

      <BottomCTA
        primary={{
          label: t("before.registry.analyze"),
          onClick: analyze,
          loading: submit.isPending,
        }}
        note={t("before.registry.privacyNote")}
      />
    </>
  );
}

type Position = ReturnType<typeof getBeforePosition>;

function RegistryJob({
  jobId,
  position,
  onBack,
  onOtherFile,
  onNext,
  nextSaving,
  nextFailed,
}: {
  jobId: string;
  position: Position;
  onBack: () => void;
  onOtherFile: () => void;
  onNext: () => void;
  nextSaving: boolean;
  nextFailed: boolean;
}) {
  const { t } = useTranslation();
  const { data: job, isTimedOut, isError } = useJob<RegistryCheckResponse>(jobId);
  const saved = useSavedRegistryCheck(job?.status === "DONE" ? (job.resultId ?? null) : null);
  const result = job?.result ?? saved.data;

  if (job?.status === "FAILED" || isError || saved.isError) {
    return (
      <RegistryFailure
        code={toFailure(job?.error?.code)}
        position={position}
        onBack={onBack}
        onRetry={onOtherFile}
      />
    );
  }

  if (job?.status === "DONE" && result) {
    return (
      <>
        <StepHeader position={position} onBack={onBack} />
        <div className="px-6 pb-6">
          <RegistryResultView result={result} />
        </div>
        <BottomCTA
          primary={{
            label: t("before.registry.toDefaulter"),
            onClick: onNext,
            loading: nextSaving,
          }}
          secondary={{ label: t("before.registry.otherFile"), onClick: onOtherFile }}
          note={nextFailed ? t("taskSave.failed") : t("before.registry.privacyNote")}
        />
      </>
    );
  }

  return (
    <>
      <StepHeader position={position} onBack={onBack} />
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

/** 3-4 등기부 읽기 실패: 신호색 없이 남아 있는 것 → 왜 → 어떻게 → 다시 시도 (디자인시스템 5-3) */
function RegistryFailure({
  code,
  position,
  onBack,
  onRetry,
}: {
  code: FailureCode;
  position: Position;
  onBack: () => void;
  onRetry: () => void;
}) {
  const { t } = useTranslation();
  return (
    <>
      <StepHeader position={position} onBack={onBack} />
      <div className="flex flex-col gap-3 px-6 pb-6">
        <h1 className="font-display text-title text-fg">{t("before.registry.failed.title")}</h1>
        <p className="text-body text-fg-muted">{t("before.registry.failed.kept")}</p>
        <p className="text-body text-fg">{t(`before.registry.failed.${code}`)}</p>
        <LinkCard linkKey="iros" />
        <RegistryNotice />
      </div>
      <BottomCTA primary={{ label: t("before.registry.otherFile"), onClick: onRetry }} />
    </>
  );
}
