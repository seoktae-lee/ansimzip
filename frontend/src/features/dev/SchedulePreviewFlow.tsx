import { useState } from "react";
import { Outlet } from "react-router";
import type { ManualScheduleDraft } from "@/features/schedule/manualModel";
import { SchedulePreviewContext } from "./schedulePreviewState";
export default function SchedulePreviewFlow() {
  // 날짜·일정 이름은 URL이나 브라우저 저장소에 넣지 않고 이 흐름 안에서만 유지한다.
  const [draft, apply] = useState<ManualScheduleDraft | null>(null);
  return (
    <SchedulePreviewContext value={{ draft, apply }}>
      <Outlet />
    </SchedulePreviewContext>
  );
}
