import { createContext, useContext } from "react";
import type { ManualScheduleDraft } from "@/features/schedule/manualModel";
export const SchedulePreviewContext = createContext<{
  draft: ManualScheduleDraft | null;
  apply: (draft: ManualScheduleDraft) => void;
} | null>(null);
export function useSchedulePreview() {
  const flow = useContext(SchedulePreviewContext);
  if (!flow) throw new Error("SchedulePreviewContext is required");
  return flow;
}
