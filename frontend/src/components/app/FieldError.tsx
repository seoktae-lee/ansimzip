import { CircleAlert } from "lucide-react";
import { useTranslation } from "react-i18next";
import type { FieldErrorReason } from "@/types/api";

/**
 * 입력칸 아래 오류 한 줄. 신호색을 쓰지 않는다 — 코랄은 특약 위반 전용이라 입력 오류에 쓰면 위반으로 오해한다 (디자인시스템 1장).
 * reason 은 서버 VALIDATION_FAILED 의 errors[].reason(fieldReason(error, "deposit")) 또는 화면에서 직접 검사한 값.
 */
export function FieldError({ reason, id }: { reason: FieldErrorReason | undefined; id?: string }) {
  const { t } = useTranslation();
  if (!reason) return null;
  return (
    <p id={id} role="alert" className="text-label text-fg mt-1.5 flex items-center gap-1.5">
      <CircleAlert className="text-fg-muted size-4 shrink-0" aria-hidden />
      {t(`fieldError.${reason}`)}
    </p>
  );
}
