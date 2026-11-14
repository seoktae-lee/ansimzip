import type { ComponentProps } from "react";
import { cva, type VariantProps } from "class-variance-authority";
import { LoaderCircle } from "lucide-react";
import { cn } from "@/lib/utils";

// 디자인시스템 6장 Button. 알약형 · 폭 100% · 화면당 주 버튼 하나.
// check(amber)는 '확인 필요' 화면, violation(coral)은 ③ 특약 위반 화면에서만 쓴다 (1장).
const actionButtonVariants = cva(
  "inline-flex w-full items-center justify-center gap-2 rounded-full px-5 text-base font-bold transition-opacity outline-none focus-visible:ring-3 focus-visible:ring-ring/50 disabled:opacity-40 [&_svg]:size-5 [&_svg]:shrink-0",
  {
    variants: {
      variant: {
        primary: "bg-lime text-ink",
        check: "bg-amber text-ink",
        violation: "bg-coral text-ink",
        secondary: "bg-surface text-fg",
        outline: "border border-line bg-transparent text-fg",
        // 구글 버튼(google-button.css)과 같은 알약형 · 왼쪽 심볼 간격 12px
        kakao: "gap-3 bg-kakao text-kakao-ink",
      },
      size: {
        main: "h-14",
        sub: "h-12",
      },
    },
    defaultVariants: { variant: "primary", size: "main" },
  },
);

export type ActionButtonProps = ComponentProps<"button"> &
  VariantProps<typeof actionButtonVariants> & { loading?: boolean };

export function ActionButton({
  className,
  variant,
  size,
  loading = false,
  disabled,
  children,
  ...props
}: ActionButtonProps) {
  return (
    <button
      type="button"
      className={cn(actionButtonVariants({ variant, size }), className)}
      disabled={disabled || loading}
      aria-busy={loading || undefined}
      {...props}
    >
      {loading && <LoaderCircle className="animate-spin" aria-hidden />}
      {children}
    </button>
  );
}
