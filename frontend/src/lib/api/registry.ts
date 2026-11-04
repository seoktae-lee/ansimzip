// 등기부 분석 (API.md 8-7). 올리면 202 + jobId → useJob 으로 폴링 → job.result 가 결과(비로그인·저장 안 함).
import { useMutation } from "@tanstack/react-query";
import { api } from "@/lib/api";
import type { JobAcceptedResponse, RegistryCheckPurpose } from "@/types/api";

export type RegistryCheckRequest = {
  file: File;
  purpose: RegistryCheckPurpose;
  /** 계약서상 집주인 이름. 서버는 대조 후 버린다 */
  landlordName: string;
  jibunAddress?: string;
  dong?: string;
  ho?: string;
};

export function postRegistryCheck(request: RegistryCheckRequest) {
  const body = new FormData();
  body.append("file", request.file);
  body.append("purpose", request.purpose);
  body.append("landlordName", request.landlordName);
  if (request.jibunAddress) body.append("jibunAddress", request.jibunAddress);
  if (request.dong) body.append("dong", request.dong);
  if (request.ho) body.append("ho", request.ho);
  return api<JobAcceptedResponse>("/registry-checks", { method: "POST", body });
}

/** 이름이 들어 있는 요청이라 재시도하지 않는다 (같은 파일을 다시 보내려면 사용자가 다시 누른다) */
export function useRegistryCheck() {
  return useMutation({ mutationFn: postRegistryCheck, retry: false });
}
