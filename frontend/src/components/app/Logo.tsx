import { cn } from "@/lib/utils";

// 로고 = 앱 아이콘 이미지 + 글자 (디자인시스템 5-4). 반경은 크기의 24% — 화면마다 따로 적지 않게 여기서만 계산한다.
export function LogoIcon({ size = 40, className }: { size?: number; className?: string }) {
  return (
    <img
      src="/logo-512.png"
      alt=""
      width={size}
      height={size}
      className={cn("shrink-0", className)}
      style={{ borderRadius: Math.round(size * 0.24) }}
    />
  );
}

/** 글자 로고. 이미지 안의 .zip 글자를 따로 만들어 붙이지 않는다 */
export function LogoWordmark({ className }: { className?: string }) {
  return (
    <span className={cn("font-display", className)}>
      ansim<span className="text-lime">.zip</span>
    </span>
  );
}

export function Logo({ size = 40, className }: { size?: number; className?: string }) {
  return (
    <span className={cn("inline-flex items-center gap-2", className)} aria-label="안심집">
      <LogoIcon size={size} />
      <LogoWordmark className="text-heading" />
    </span>
  );
}
