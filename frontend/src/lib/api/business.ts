import { api } from "@/lib/api";
import type { BusinessStatusRequest, BusinessStatusResponse } from "@/types/api";

export function lookupBusinessStatus(body: BusinessStatusRequest) {
  return api<BusinessStatusResponse>("/business-status", { method: "POST", json: body });
}
