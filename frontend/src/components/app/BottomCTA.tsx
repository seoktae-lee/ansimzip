import type { ReactNode } from "react";
import { ActionButton, type ActionButtonProps } from "./ActionButton";

type ButtonSpec = Pick<ActionButtonProps, "onClick" | "disabled" | "loading" | "variant"> & {
  label: ReactNode;
};

type Props = {
  primary: ButtonSpec;
  secondary?: Omit<ButtonSpec, "variant">;
  /** 버튼을 누르기 전에 알아야 할 것 한 줄 (걸리는 시간 · 저장 안 함 · 면책) */
  note?: ReactNode;
};

/**
 * 하단 고정 영역: 주 버튼 1 → 보조 0~1 → 안내문 0~1 (디자인시스템 5-2).
 * 화면 스크롤 영역의 맨 끝에 두면 sticky 로 아래에 붙는다. 탭 화면에서는 탭바 바로 위에 온다.
 */
export function BottomCTA({ primary, secondary, note }: Props) {
  const { label, ...primaryProps } = primary;
  return (
    <div className="bg-ink sticky bottom-0 mt-auto flex flex-col gap-3 px-6 pt-3 pb-[max(1rem,env(safe-area-inset-bottom))]">
      <ActionButton {...primaryProps}>{label}</ActionButton>
      {secondary && (
        <ActionButton
          variant="secondary"
          size="sub"
          onClick={secondary.onClick}
          disabled={secondary.disabled}
          loading={secondary.loading}
        >
          {secondary.label}
        </ActionButton>
      )}
      {note && <p className="text-caption text-fg-dim text-center">{note}</p>}
    </div>
  );
}
