import { useEffect, useRef, useState, type ReactNode } from "react";
import { useQueryClient } from "@tanstack/react-query";
import { useNavigate } from "react-router";
import { useTranslation } from "react-i18next";
import { getMe, meQueryKey, useMe } from "@/lib/api/auth";
import { isApiError } from "@/lib/api";
import { putTaskStatus, timelineKey } from "@/lib/api/timeline";
import { StepHeader } from "@/components/app/StepHeader";
import { ActionButton } from "@/components/app/ActionButton";
import { DURING_TASK_CODES } from "@/features/timeline/model";
import { useLoginSheet } from "@/lib/loginSheet";
import type { MeResponse, TaskCode, TaskStatus } from "@/types/api";

type Controls = {
  saving: boolean;
  onDone: () => void;
  onSkip: () => void;
  saveFeedback: ReactNode;
};
type Props = { taskCode: TaskCode; children: (controls: Controls) => ReactNode };

/** 계정이 바뀌면 확인 전 입력과 늦은 응답을 다음 계정에 넘기지 않는다. */
export function TaskCompletionBoundary(props: Props) {
  const me = useMe({ staleTime: 0, refetchOnWindowFocus: true });
  const navigate = useNavigate();
  const { t } = useTranslation();
  // 초기 세션 확인 전에는 입력을 받지 않아, 첫 계정 확정 때 초안이 사라지지 않게 한다.
  if (me.isPending || (me.isError && !me.data))
    return (
      <>
        <StepHeader
          position={{
            phase: "DURING",
            order: DURING_TASK_CODES.findIndex((code) => code === props.taskCode) + 1,
            total: 5,
          }}
          onBack={() => navigate("/timeline?phase=DURING")}
        />
        <div className="px-6 pt-4" role={me.isError ? "alert" : "status"}>
          <p className="text-body text-fg-muted">
            {t(me.isError ? "taskSave.sessionError" : "taskSave.checking")}
          </p>
          {me.isError && (
            <ActionButton
              variant="secondary"
              size="sub"
              onClick={() => {
                void me.refetch();
              }}
            >
              {t("scheduleStorage.retry")}
            </ActionButton>
          )}
        </div>
      </>
    );
  return <TaskWorkspace key={me.data?.id ?? "guest"} {...props} owner={me.data?.id} />;
}

function TaskWorkspace({ taskCode, children, owner }: Props & { owner?: number }) {
  const queryClient = useQueryClient();
  const navigate = useNavigate();
  const login = useLoginSheet();
  const { t } = useTranslation();
  const [pending, setPending] = useState(false);
  const [error, setError] = useState<"auth" | "failed" | null>(null);
  const locked = useRef(false);
  const active = useRef(true);
  useEffect(() => {
    active.current = true;
    return () => {
      active.current = false;
    };
  }, []);

  async function save(status: TaskStatus) {
    if (locked.current) return;
    if (!owner) {
      setError("auth");
      login.open();
      return;
    }
    locked.current = true;
    setPending(true);
    setError(null);
    try {
      // 캐시에 남은 이전 계정의 확인 내용을 현재 세션에 저장하지 않는다.
      const current = await getMe();
      if (!active.current) return;
      if (!current) {
        setError("auth");
        login.open();
        return;
      }
      if (current.id !== owner) {
        queryClient.setQueryData(meQueryKey, current);
        return;
      }
      const result = await putTaskStatus(taskCode, status);
      if (!active.current || queryClient.getQueryData<MeResponse | null>(meQueryKey)?.id !== owner)
        return;
      if (result.taskCode !== taskCode || result.status !== status)
        throw new Error("Unexpected task response");
      await queryClient.invalidateQueries({ queryKey: timelineKey(owner), refetchType: "none" });
      if (active.current) navigate("/timeline?phase=DURING");
    } catch (cause) {
      if (active.current) setError(isApiError(cause, "AUTH_REQUIRED") ? "auth" : "failed");
    } finally {
      locked.current = false;
      if (active.current) setPending(false);
    }
  }
  const feedback = (
    <aside className="bg-surface text-label mt-4 rounded-lg p-4" role={error ? "alert" : undefined}>
      <p className="text-fg-muted">{t(`taskSave.${pending ? "saving" : (error ?? "note")}`)}</p>
    </aside>
  );
  return (
    <>
      {pending && (
        <p role="status" className="sr-only">
          {t("taskSave.saving")}
        </p>
      )}
      <div className="contents" inert={pending || undefined} aria-busy={pending || undefined}>
        {/* 전달한 콜백은 클릭 때만 실행한다. 렌더 중에는 ref 값을 읽지 않는다. */}
        {/* oxlint-disable-next-line react/refs */}
        {children({
          onDone: () => {
            void save("DONE");
          },
          onSkip: () => {
            void save("SKIPPED");
          },
          saveFeedback: feedback,
          saving: pending,
        })}
      </div>
    </>
  );
}
