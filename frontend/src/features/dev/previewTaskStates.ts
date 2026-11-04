import type { TaskStatus } from "@/types/api";
export function parsePreviewTaskStates(raw: string | null): TaskStatus[] | null {
  const values = raw?.split(",");
  return values?.length === 5 &&
    values.every((value) => value === "TODO" || value === "DONE" || value === "SKIPPED")
    ? (values as TaskStatus[])
    : null;
}
export function updatePreviewTask(raw: string | null, index: number, status: TaskStatus): string {
  const values = parsePreviewTaskStates(raw) ?? Array<TaskStatus>(5).fill("TODO");
  return values.map((value, i) => (i === index ? status : value)).join(",");
}
