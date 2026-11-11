import { useRef, useState } from "react";
import { useQueryClient } from "@tanstack/react-query";
import { fieldReason, isApiError } from "@/lib/api";
import { getMe, meQueryKey, useMe } from "@/lib/api/auth";
import { putTaskStatus } from "@/lib/api/timeline";
import { readStorage, writeStorage } from "@/lib/storage";
import { resolveTaskOwner, withStoredStatus } from "@/features/before/beforeTimelineModel";
import type { FieldErrorReason, IsoDate } from "@/types/api";
import type { AfterTaskCode } from "./afterModel";

/**
 * 계약 후 상세의 "다 했어요" (API.md 8-4). 계약 전과 같이 로그인이면 서버, 비로그인이면 브라우저에 남긴다.
 * 전입신고 · 체류지 변경신고는 로그인했을 때 실제 신고한 날(doneDate)을 같이 보내 효력 시작일을 계산하게 한다.
 */
export function useAfterTaskFinish(taskCode: AfterTaskCode, onFinished: () => void) {
  const me = useMe();
  const queryClient = useQueryClient();
  const [saving, setSaving] = useState(false);
  const [failed, setFailed] = useState(false);
  const [dateReason, setDateReason] = useState<FieldErrorReason>();
  const locked = useRef(false);

  function saveInBrowser() {
    writeStorage("tasks", withStoredStatus(readStorage("tasks"), taskCode, "DONE", new Date()));
    onFinished();
  }

  async function finish(doneDate?: IsoDate) {
    if (locked.current) return;
    locked.current = true;
    setSaving(true);
    setFailed(false);
    setDateReason(undefined);
    try {
      const owner = await resolveTaskOwner(me.data, () =>
        queryClient.fetchQuery({ queryKey: meQueryKey, queryFn: getMe, staleTime: 0 }),
      );
      if (owner === null) {
        saveInBrowser();
        return;
      }
      await putTaskStatus(taskCode, "DONE", doneDate);
      // 신고한 날이 바뀌면 계약 후 다른 할 일 날짜도 바뀌어서 단계 구분 없이 타임라인을 모두 다시 받는다
      await queryClient.invalidateQueries({ queryKey: ["timeline", owner] });
      onFinished();
    } catch (cause) {
      if (isApiError(cause, "AUTH_REQUIRED")) {
        queryClient.setQueryData(meQueryKey, null);
        saveInBrowser();
        return;
      }
      const reason = fieldReason(cause, "doneDate");
      if (reason) setDateReason(reason);
      else setFailed(true);
    } finally {
      locked.current = false;
      setSaving(false);
    }
  }

  return {
    finish: (doneDate?: IsoDate) => {
      void finish(doneDate);
    },
    saving,
    failed,
    dateReason,
    clearDateReason: () => setDateReason(undefined),
  };
}
