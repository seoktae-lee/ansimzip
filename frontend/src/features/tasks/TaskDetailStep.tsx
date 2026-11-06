import type { ReactNode } from "react";
import { cn } from "@/lib/utils";

export function TaskDetailStep({
  number,
  title,
  mode,
  children,
}: {
  number: number;
  title: string;
  mode: string;
  children: ReactNode;
}) {
  return (
    <li className="relative pl-9">
      <span className="bg-line absolute top-6 bottom-0 left-3 w-0.5" aria-hidden />
      <span
        className={cn(
          "text-label absolute top-0 left-0 flex size-6 items-center justify-center rounded-full font-semibold",
          number === 1 ? "bg-lime text-ink" : "bg-surface-2",
        )}
        aria-hidden
      >
        {number}
      </span>
      <div className="mb-2 flex flex-wrap items-start justify-between gap-2">
        <h2 className="text-heading min-w-0 flex-1 font-bold">{title}</h2>
        <span className="bg-surface-2 text-caption text-fg-muted rounded-sm px-2 py-1 font-semibold">
          {mode}
        </span>
      </div>
      {children}
    </li>
  );
}
