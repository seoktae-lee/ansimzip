import { useRef, useState } from "react";
import { useQueryClient } from "@tanstack/react-query";
import { isApiError } from "@/lib/api";
import { getMe, meQueryKey, useMe } from "@/lib/api/auth";
import { beforeTimelineKey, putTaskStatus } from "@/lib/api/timeline";
import { readStorage, writeStorage } from "@/lib/storage";
import { resolveTaskOwner, withStoredStatus } from "./beforeTimelineModel";

type BeforeDetailCode =
  | "REGISTRY_BEFORE_CONTRACT"
  | "DEPOSIT_RATIO"
  | "RENT_CONVERSION"
  | "DEFAULTER_LIST"
  | "LANDLORD_TAX";

/**
 * 계약 전 상세 화면의 "다 했어요" (API.md 8-4).
 * 로그인했으면 PUT /tasks/{taskCode}/status, 비로그인이 확정됐으면 브라우저에 남기고 로그인 직후 POST /tasks/sync 가 옮긴다.
 * 로그인을 강제하지 않는다: 계약 전 단계는 로그인 없이 끝까지 쓸 수 있어야 한다.
 */
export function useBeforeTaskFinish(taskCode: BeforeDetailCode, onFinished: () => void) {
  const me = useMe();
  const queryClient = useQueryClient();
  const [saving, setSaving] = useState(false);
  const [failed, setFailed] = useState(false);
  // /me 확인을 기다리는 사이 두 번 눌러도 한 번만 저장한다 (state 는 다음 렌더까지 안 바뀐다).
  const locked = useRef(false);

  function saveInBrowser() {
    writeStorage("tasks", withStoredStatus(readStorage("tasks"), taskCode, "DONE", new Date()));
    onFinished();
  }

  async function finish() {
    if (locked.current) return;
    locked.current = true;
    setSaving(true);
    setFailed(false);
    try {
      // /me 를 아직 모르면(조회 중·실패) 비로그인으로 넘겨짚지 않는다.
      // 로그인한 사람이 브라우저에만 저장하면, 타임라인은 서버 값을 읽으므로 방금 완료한 일이 안 한 일로 보인다.
      const owner = await resolveTaskOwner(me.data, () =>
        queryClient.fetchQuery({ queryKey: meQueryKey, queryFn: getMe, staleTime: 0 }),
      );
      if (owner === null) {
        saveInBrowser();
        return;
      }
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
      // /me 확인 실패도 여기로 온다. 브라우저에 저장하지 않고 같은 버튼으로 다시 시도하게 한다.
      setFailed(true);
    } finally {
      locked.current = false;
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
