import { useState } from "react";
import { useQueryClient } from "@tanstack/react-query";
import { isApiError } from "@/lib/api";
import { meQueryKey, useMe } from "@/lib/api/auth";
import { beforeTimelineKey, putTaskStatus } from "@/lib/api/timeline";
import { readStorage, writeStorage } from "@/lib/storage";
import { withStoredStatus } from "./beforeTimelineModel";

type BeforeDetailCode = "REGISTRY_BEFORE_CONTRACT" | "DEPOSIT_RATIO" | "DEFAULTER_LIST";

/**
 * 계약 전 상세 화면의 "다 했어요" (API.md 8-4).
 * 로그인했으면 PUT /tasks/{taskCode}/status, 아니면 브라우저에 남기고 로그인 직후 POST /tasks/sync 가 옮긴다.
 * 로그인을 강제하지 않는다: 계약 전 단계는 로그인 없이 끝까지 쓸 수 있어야 한다.
 */
export function useBeforeTaskFinish(taskCode: BeforeDetailCode, onFinished: () => void) {
  const me = useMe();
  const queryClient = useQueryClient();
  const [saving, setSaving] = useState(false);
  const [failed, setFailed] = useState(false);

  function saveInBrowser() {
    writeStorage("tasks", withStoredStatus(readStorage("tasks"), taskCode, "DONE", new Date()));
    onFinished();
  }

  async function finish() {
    if (saving) return;
    const owner = me.data?.id;
    if (owner === undefined) {
      saveInBrowser();
      return;
    }
    setSaving(true);
    setFailed(false);
    try {
      await putTaskStatus(taskCode, "DONE");
      await queryClient.invalidateQueries({ queryKey: beforeTimelineKey(owner) });
      onFinished();
    } catch (cause) {
      if (isApiError(cause, "AUTH_REQUIRED")) {
        // 세션이 끊겼으면 비로그인 사용자와 같다. 브라우저에 남기면 다음 로그인 때 서버로 옮겨진다.
        queryClient.setQueryData(meQueryKey, null);
        saveInBrowser();
        return;
      }
      setFailed(true);
    } finally {
      setSaving(false);
    }
  }

  return {
    finish: () => {
      void finish();
    },
    saving,
    failed,
  };
}
