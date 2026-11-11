import { useEffect, useRef } from "react";
import { useQueryClient } from "@tanstack/react-query";
import { useMe } from "@/lib/api/auth";
import { syncTasks } from "@/lib/api/timeline";
import { readStorage, removeStorage } from "@/lib/storage";
import { taskSyncBody } from "@/features/timeline/taskSyncModel";

/**
 * 로그인한 뒤 브라우저에 남은 비로그인 완료 상태를 서버로 한 번 옮긴다 (API.md 8-4).
 * 실패하면 지우지 않고 남겨 두어 다음에 앱을 열 때 다시 보낸다. 화면에는 아무것도 그리지 않는다.
 */
export function TaskSync() {
  const me = useMe();
  const queryClient = useQueryClient();
  const sentFor = useRef<number | null>(null);
  const userId = me.data?.id;

  useEffect(() => {
    if (userId === undefined || sentFor.current === userId) return;
    const body = taskSyncBody(readStorage("tasks"));
    if (!body) return;
    sentFor.current = userId;
    syncTasks(body)
      .then(() => {
        removeStorage("tasks");
        void queryClient.invalidateQueries({ queryKey: ["timeline"] });
      })
      .catch(() => {
        sentFor.current = null;
      });
  }, [userId, queryClient]);

  return null;
}
