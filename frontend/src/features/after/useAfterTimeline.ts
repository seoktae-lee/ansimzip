import { useQuery } from "@tanstack/react-query";
import { useMe } from "@/lib/api/auth";
import { afterTimelineKey, getAfterTimelineResponse } from "@/lib/api/timeline";
import { readStorage } from "@/lib/storage";
import { getAfterTimeline } from "./afterModel";

/**
 * 계약 후 타임라인 조회. 로그인 여부를 안 뒤에 부른다(비로그인이면 온보딩의 외국인 선택을 같이 보낸다).
 * 비로그인 완료 상태는 브라우저 값으로 덮는다 (API.md 8-4 status).
 */
export function useAfterTimeline() {
  const me = useMe({ staleTime: 0, refetchOnWindowFocus: true });
  const owner = me.data?.id;
  const guest = !me.isPending && !me.isError && !me.data;
  const foreigner = readStorage("profile")?.isForeigner ?? false;
  const query = useQuery({
    queryKey: afterTimelineKey(owner, foreigner),
    queryFn: ({ signal }) => getAfterTimelineResponse(foreigner, signal),
    enabled: !me.isPending && !me.isError,
    staleTime: 0,
    retry: false,
    refetchOnWindowFocus: true,
  });
  const timeline = query.data
    ? getAfterTimeline(query.data.tasks, guest ? readStorage("tasks") : undefined)
    : null;
  return {
    me,
    query,
    owner,
    guest,
    timeline,
    isLoading: me.isPending || (!me.isError && query.isPending),
    loadFailed: (me.isError && !me.data) || query.isError,
    retry: () => (me.isError ? void me.refetch() : void query.refetch()),
  };
}
