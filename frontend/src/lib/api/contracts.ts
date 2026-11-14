import { api } from "@/lib/api";
import type { ContractResponse, UpdateContractRequest } from "@/types/api";

export const contractKey = (userId?: number) => ["contract", userId] as const;

/** API.md 8-3: 계약이 없어도 날짜가 null인 리소스를 돌려준다. */
export const getCurrentContract = () => api<ContractResponse>("/contracts/current");

/** 내계약_API.md: 보낸 키만 바뀌고 null은 지운다. 일정 날짜는 수동 일정 PUT이 맡는다. */
export const patchCurrentContract = (body: UpdateContractRequest) =>
  api<ContractResponse>("/contracts/current", { method: "PATCH", json: body });
