import { useState } from "react";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { useTranslation } from "react-i18next";
import { useNavigate } from "react-router";
import { useMe } from "@/lib/api/auth";
import { isApiError } from "@/lib/api";
import { getManualSchedule, manualScheduleKey, putManualSchedule } from "@/lib/api/manualSchedule";
import { useLoginSheet } from "@/lib/loginSheet";
import { ActionButton } from "@/components/app/ActionButton";
import { ManualSchedule, type ScheduleMode } from "./ManualSchedule";
import { scheduleDraft, scheduleWrite } from "./storageModel";
export default function SchedulePage() {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const [mode, setMode] = useState<ScheduleMode>("auto");
  const [failure, setFailure] = useState<"conflict" | "invalid" | null>(null);
  const login = useLoginSheet();
  const me = useMe();
  const client = useQueryClient();
  const query = useQuery({
    queryKey: manualScheduleKey(me.data?.id),
    queryFn: getManualSchedule,
    enabled: Boolean(me.data) && mode === "manual",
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
              if (result.isSuccess) setFailure(null);
            }}
          >
            {t("scheduleStorage.reload")}
          </ActionButton>
          <p className="text-caption text-fg-muted">{t("scheduleStorage.reloadNote")}</p>
        </aside>
      )}
      <ManualSchedule
        key={`${me.data?.id ?? "guest"}-${query.data?.revision ?? "loading"}`}
        mode={mode}
        onModeChange={setMode}
        pasteAccess={me.isPending ? "loading" : me.isError ? "error" : me.data ? "member" : "guest"}
        onPasteRetry={() => void me.refetch()}
        access={access}
        initialDraft={query.data ? scheduleDraft(query.data) : undefined}
        onBack={() => navigate("/timeline?phase=DURING")}
        onLogin={login.open}
        onRetry={() => {
          if (me.isError) void me.refetch();
          else void query.refetch();
        }}
        saveNote={me.data ? t("scheduleStorage.note") : undefined}
        saveErrorText={
          failure
            ? t(failure === "conflict" ? "scheduleStorage.conflict" : "scheduleStorage.invalid")
            : undefined
        }
        onSave={
          me.data && query.data
            ? async (draft) => {
                const ownerId = me.data?.id;
                if (ownerId === undefined) return;
                setFailure(null);
                try {
                  const saved = await putManualSchedule(scheduleWrite(draft, query.data.revision));
                  client.setQueryData(manualScheduleKey(ownerId), saved);
                  // PUT 성공은 되돌리지 않는다. 다음 화면의 재조회 실패와 구분한다.
                  await client.invalidateQueries({
                    queryKey: manualScheduleKey(ownerId),
                    refetchType: "none",
                  });
                  navigate("/timeline?phase=DURING");
                } catch (error) {
                  if (isApiError(error, "SCHEDULE_CHANGED")) setFailure("conflict");
                  else if (isApiError(error, "VALIDATION_FAILED")) setFailure("invalid");
                  throw error;
                }
              }
            : undefined
        }
      />
    </>
  );
}
