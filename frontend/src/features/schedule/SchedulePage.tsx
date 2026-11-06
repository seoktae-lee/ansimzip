import { useState } from "react";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { useTranslation } from "react-i18next";
import { useNavigate, useSearchParams } from "react-router";
import { useMe } from "@/lib/api/auth";
import { isApiError } from "@/lib/api";
import { getManualSchedule, manualScheduleKey, putManualSchedule } from "@/lib/api/manualSchedule";
import { useLoginSheet } from "@/lib/loginSheet";
import { ActionButton } from "@/components/app/ActionButton";
import { ManualSchedule, type ScheduleMode } from "./ManualSchedule";
import { scheduleDraft, scheduleWrite } from "./storageModel";
import { ExtractionResult } from "./ExtractionResult";
import type { ExtractionCard } from "./extractionModel";
import { parseScheduleMode, type ManualScheduleDraft } from "./manualModel";
type Props = { exampleCards?: ExtractionCard[] };
export default function SchedulePage({ exampleCards }: Props) {
  const me = useMe();
  // 계정이 바뀌면 확인 전 초안을 다음 사용자에게 넘기지 않는다.
  return <ScheduleWorkspace key={me.data?.id ?? "guest"} me={me} exampleCards={exampleCards} />;
}
function ScheduleWorkspace({ me, exampleCards }: Props & { me: ReturnType<typeof useMe> }) {
  const { t } = useTranslation();
  const navigate = useNavigate();
  // 주소에 남겨서 로그인 복귀 · 새로고침 뒤에도 보던 탭을 유지한다.
  const [params, setParams] = useSearchParams();
  const mode = parseScheduleMode(params.get("mode"));
  function setMode(next: ScheduleMode) {
    setParams(
      (previous) => {
        const search = new URLSearchParams(previous);
        if (next === "manual") search.set("mode", "manual");
        else search.delete("mode");
        return search;
      },
      { replace: true },
    );
  }
  const [failure, setFailure] = useState<"conflict" | "invalid" | null>(null);
  const login = useLoginSheet();
  const [result, setResult] = useState(false);
  const [editing, setEditing] = useState<ManualScheduleDraft | null>(null);
  const client = useQueryClient();
  const query = useQuery({
    queryKey: manualScheduleKey(me.data?.id),
    queryFn: getManualSchedule,
    enabled: Boolean(me.data) && (mode === "manual" || Boolean(exampleCards)),
    retry: false,
    refetchOnWindowFocus: false,
  });
  const access = me.isPending
    ? "loading"
    : me.isError
      ? "error"
      : !me.data
        ? "guest"
        : query.isPending
          ? "loading"
          : query.isError
            ? "error"
            : "member";
  async function save(draft: ManualScheduleDraft) {
    const ownerId = me.data?.id;
    const revision = query.data?.revision;
    if (ownerId === undefined || revision === undefined) throw new Error("Schedule unavailable");
    setFailure(null);
    try {
      const saved = await putManualSchedule(scheduleWrite(draft, revision));
      client.setQueryData(manualScheduleKey(ownerId), saved);
      // PUT 성공은 되돌리지 않는다. 다음 화면의 재조회 실패와 구분한다.
      await client.invalidateQueries({ queryKey: manualScheduleKey(ownerId), refetchType: "none" });
      navigate("/timeline?phase=DURING");
    } catch (error) {
      if (isApiError(error, "SCHEDULE_CHANGED")) setFailure("conflict");
      else if (isApiError(error, "VALIDATION_FAILED")) setFailure("invalid");
      throw error;
    }
  }
  const saveErrorText = failure
    ? t(failure === "conflict" ? "scheduleStorage.conflict" : "scheduleStorage.invalid")
    : undefined;
  return (
    <>
      {failure === "conflict" && (
        <aside role="alert" className="bg-surface text-label m-6 space-y-3 rounded-lg p-4">
          <p>{t("scheduleStorage.conflict")}</p>
          <ActionButton
            variant="secondary"
            size="sub"
            loading={query.isFetching}
            onClick={async () => {
              const result = await query.refetch();
              if (result.isSuccess) {
                setEditing(null);
                setFailure(null);
              }
            }}
          >
            {t("scheduleStorage.reload")}
          </ActionButton>
          <p className="text-caption text-fg-muted">{t("scheduleStorage.reloadNote")}</p>
        </aside>
      )}
      {result && exampleCards && query.data ? (
        <ExtractionResult
          key={query.data.revision}
          cards={exampleCards}
          base={scheduleDraft(query.data)}
          onBack={() => setResult(false)}
          onConfirm={save}
          onEdit={(draft) => {
            setEditing(draft);
            setMode("manual");
            setResult(false);
          }}
          onEmptyEdit={() => {
            setMode("manual");
            setResult(false);
          }}
          saveNote={t("extractionStorage.note")}
          saveErrorText={saveErrorText}
        />
      ) : (
        <ManualSchedule
          key={`${query.data?.revision ?? "loading"}-${editing ? "edit" : "base"}`}
          mode={mode}
          onModeChange={(next) => {
            setMode(next);
            if (next === "auto") setEditing(null);
          }}
          onPreviewCheck={
            exampleCards && query.data && !query.isError
              ? async () => {
                  setFailure(null);
                  setResult(true);
                }
              : undefined
          }
          pasteAccess={
            exampleCards
              ? access
              : me.isPending
                ? "loading"
                : me.isError
                  ? "error"
                  : me.data
                    ? "member"
                    : "guest"
          }
          onPasteRetry={() => {
            if (me.isError) void me.refetch();
            else void query.refetch();
          }}
          access={access}
          initialDraft={editing ?? (query.data ? scheduleDraft(query.data) : undefined)}
          onBack={() => navigate("/timeline?phase=DURING")}
          onLogin={login.open}
          onRetry={() => {
            if (me.isError) void me.refetch();
            else void query.refetch();
          }}
          saveNote={
            me.data
              ? t(exampleCards ? "extractionStorage.note" : "scheduleStorage.note")
              : undefined
          }
          saveErrorText={saveErrorText}
          onSave={me.data && query.data ? save : undefined}
        />
      )}
    </>
  );
}
