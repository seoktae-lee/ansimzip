import { api } from "@/lib/api";
import type { ContractResponse } from "@/types/api";

/** API.md 8-3: 계약이 없어도 날짜가 null인 리소스를 돌려준다. */
export const getCurrentContract = () => api<ContractResponse>("/contracts/current");
