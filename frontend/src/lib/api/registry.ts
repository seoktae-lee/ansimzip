// 등기부 분석 (API.md 8-7). 올리면 202 + jobId → useJob 으로 폴링.
// 비로그인은 job.result 가 결과(저장 안 함), 로그인은 저장한 뒤 job.resultId → GET /registry-checks/{id}.
import { useMutation, useQuery } from "@tanstack/react-query";
import { api } from "@/lib/api";
import type {
  JobAcceptedResponse,
  OwnerMatchResponse,
  RegistryCheckPurpose,
  RegistryCheckResponse,
} from "@/types/api";

export type RegistryCheckRequest = {
  file: File;
  purpose: RegistryCheckPurpose;
  /** 계약서상 집주인 이름. 서버는 대조 후 버린다. 계약 전만 필수 */
  landlordName?: string;
  jibunAddress?: string;
  dong?: string;
  ho?: string;
};

export function postRegistryCheck(request: RegistryCheckRequest) {
  const body = new FormData();
  body.append("file", request.file);
  body.append("purpose", request.purpose);
  if (request.landlordName) body.append("landlordName", request.landlordName);
  if (request.jibunAddress) body.append("jibunAddress", request.jibunAddress);
  if (request.dong) body.append("dong", request.dong);
  if (request.ho) body.append("ho", request.ho);
  return api<JobAcceptedResponse>("/registry-checks", { method: "POST", body });
}

/** 이름이 들어 있는 요청이라 재시도하지 않는다 (같은 파일을 다시 보내려면 사용자가 다시 누른다) */
export function useRegistryCheck() {
  return useMutation({ mutationFn: postRegistryCheck, retry: false });
}

export function getRegistryCheck(id: number) {
  return api<RegistryCheckResponse>(`/registry-checks/${id}`);
}

/** 로그인 사용자의 저장된 결과. id 가 null 이면 부르지 않는다 */
export function useSavedRegistryCheck(id: number | null) {
  return useQuery({
    queryKey: ["registry-checks", id],
    queryFn: () => getRegistryCheck(id!),
    enabled: id !== null,
    retry: false,
  });
}

/** 이름은 명시적 클릭 때만 전송한다. 쿼리 키·캐시·저장소에는 넣지 않는다. */
export function postOwnerMatch(name: string, signal: AbortSignal) {
  return api<OwnerMatchResponse>("/registry-checks/owner-match", {
    method: "POST",
    json: { name },
    signal,
    cache: "no-store",
  });
}
