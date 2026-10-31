import type { ReactNode } from "react";
import { Check } from "lucide-react";
import { cn } from "@/lib/utils";

/**
 * 타임라인 한 줄.
 * - task: 할 일. done(lime 체크) · current(ink + lime 링) · todo(surface-2) · skipped(점선)
 * - event: 내 일정(잔금일 · 직접 추가 · 카톡에서). 점과 날짜를 pink 로 — 할 일과 구분 (API.md 4-1)
 */
export type TimelineRailItem = {
  id: string;
  kind: "task" | "event";
  state?: "done" | "current" | "todo" | "skipped";
  title: ReactNode;
  /** 날짜·D-Day·보조 문구 */
  meta?: ReactNode;
  /** 오른쪽 끝(배지 등) */
  trailing?: ReactNode;
  onClick?: () => void;
};

export function TimelineRail({ items }: { items: TimelineRailItem[] }) {
  return (
    <ol className="relative">
      {items.map((item, i) => (
        <li key={item.id} className="relative flex gap-4 pb-6 last:pb-0">
          {i < items.length - 1 && (
            <span className="bg-line absolute top-7 bottom-0 left-2.75 w-0.5" aria-hidden />
          )}
          <Dot item={item} />
          <Row item={item} />
        </li>
      ))}
    </ol>
  );
}

function Dot({ item }: { item: TimelineRailItem }) {
  if (item.kind === "event") {
    return (
      <span className="flex size-6 shrink-0 items-center justify-center" aria-hidden>
        <span className="bg-pink size-2.5 rounded-full" />
      </span>
    );
  }
  const state = item.state ?? "todo";
  return (
    <span
      className={cn(
        "flex size-6 shrink-0 items-center justify-center rounded-full",
        state === "done" && "bg-lime text-ink",
        state === "current" && "bg-ink ring-lime ring-2",
        state === "todo" && "bg-surface-2",
        state === "skipped" && "border-fg-dim border-2 border-dashed",
      )}
      aria-hidden
    >
      {state === "done" && <Check className="size-4" strokeWidth={3} />}
    </span>
  );
}

function Row({ item }: { item: TimelineRailItem }) {
  const done = item.kind === "task" && (item.state === "done" || item.state === "skipped");
  const content = (
    <>
      <span className="flex min-w-0 flex-1 flex-col gap-0.5 text-left">
        <span
          className={cn(
            "text-body font-semibold",
            done ? "text-fg-muted" : "text-fg",
            item.kind === "event" && "text-pink",
          )}
        >
          {item.title}
        </span>
        {item.meta && <span className="text-label text-fg-muted">{item.meta}</span>}
      </span>
      {item.trailing}
    </>
  );
  return item.onClick ? (
    <button
      type="button"
      onClick={item.onClick}
      className="-mt-0.5 flex min-h-11 flex-1 items-start gap-3"
    >
      {content}
    </button>
  ) : (
    <div className="-mt-0.5 flex min-h-11 flex-1 items-start gap-3">{content}</div>
  );
}
