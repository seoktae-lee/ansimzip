import { useState } from "react";
import { useQueryClient } from "@tanstack/react-query";
import { Check } from "lucide-react";
import { useTranslation } from "react-i18next";
import { useNavigate } from "react-router";
import { ActionButton } from "@/components/app/ActionButton";
import { BottomCTA } from "@/components/app/BottomCTA";
import { StepHeader } from "@/components/app/StepHeader";
import { isApiError } from "@/lib/api";
import { meQueryKey, useMe } from "@/lib/api/auth";
import { deleteMe } from "@/lib/api/me";
import { useLoginSheet } from "@/lib/loginSheet";
import { clearAllStorage } from "@/lib/storage";
import { cn } from "@/lib/utils";

/** 지워지는 것. DELETE /me 가 FK cascade 로 지우는 테이블과 같은 순서 (API.md 8-1) */
const DELETED = ["contract", "schedule", "tasks", "registry", "push"] as const;

/** 내 정보 → 내 데이터 모두 지우기 (단계 · 상세 화면, 디자인시스템 5-1) */
export default function WithdrawPage() {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const client = useQueryClient();
  const login = useLoginSheet();
  const me = useMe({ staleTime: 0 });
  const [confirmed, setConfirmed] = useState(false);
  const [deleting, setDeleting] = useState(false);
  const [failed, setFailed] = useState(false);

  const toMe = () => navigate("/me");

  async function withdraw() {
    if (deleting || !confirmed) return;
    setDeleting(true);
    setFailed(false);
    try {
      await deleteMe();
    } catch (e) {
      // 다른 탭에서 이미 탈퇴했으면 서버에는 지울 것이 없다. 이 브라우저만 정리하면 된다
      if (!isApiError(e, "AUTH_REQUIRED")) {
        setDeleting(false);
        setFailed(true);
        return;
      }
    }
    clearAllStorage();
    client.clear();
    client.setQueryData(meQueryKey, null);
    navigate("/onboarding", { replace: true });
  }

  const signedOut = !me.isPending && !me.isError && !me.data;

  return (
    <>
      <StepHeader onBack={toMe} />
      <div className="flex flex-col gap-3 px-6 pb-6">
        <h1 className="font-display text-title text-fg">{t("withdraw.title")}</h1>
        <p className="text-body text-fg-muted">{t("withdraw.desc")}</p>

        {me.isPending && (
          <p role="status" className="text-body text-fg-muted">
            {t("me.loading")}
          </p>
        )}
        {me.isError && (
          <aside role="alert" className="bg-surface space-y-3 rounded-lg p-4">
            <p className="text-label">{t("me.loadError")}</p>
            <ActionButton variant="secondary" size="sub" onClick={() => void me.refetch()}>
              {t("error.retry")}
            </ActionButton>
          </aside>
        )}
        {signedOut && <p className="text-body text-fg-muted">{t("withdraw.signedOut")}</p>}

        {me.data && (
          <>
            <ul className="bg-surface mt-3 flex flex-col gap-3 rounded-lg p-4">
              {DELETED.map((key) => (
                <li key={key} className="text-body text-fg flex items-start gap-2">
                  <span aria-hidden className="bg-fg-muted mt-2.5 size-1.5 shrink-0 rounded-full" />
                  {t(`withdraw.items.${key}`)}
                </li>
              ))}
            </ul>
            <p className="text-label text-fg-muted">{t("withdraw.browser")}</p>

            <label className="mt-3 flex min-h-11 cursor-pointer items-center gap-3">
              <input
                type="checkbox"
                className="peer sr-only"
                checked={confirmed}
                onChange={(event) => setConfirmed(event.target.checked)}
              />
              <span
                aria-hidden
                className={cn(
                  "peer-focus-visible:ring-lime flex size-6 shrink-0 items-center justify-center rounded-sm border peer-focus-visible:ring-2",
                  confirmed ? "bg-lime border-lime text-ink" : "border-line",
                )}
              >
                {confirmed && <Check className="size-4" />}
              </span>
              <span className="text-body text-fg">{t("withdraw.confirm")}</span>
            </label>

            {failed && (
              <p role="alert" className="text-label text-fg bg-surface rounded-md p-3">
                {t("withdraw.failed")}
              </p>
            )}
          </>
        )}
      </div>

      {signedOut ? (
        <BottomCTA
          primary={{ label: t("me.login"), onClick: login.open }}
          secondary={{ label: t("withdraw.back"), onClick: toMe }}
        />
      ) : (
        <BottomCTA
          primary={{
            label: t("withdraw.submit"),
            onClick: () => void withdraw(),
            disabled: !me.data || !confirmed,
            loading: deleting,
          }}
          secondary={{ label: t("withdraw.back"), onClick: toMe, disabled: deleting }}
          note={t("withdraw.note")}
        />
      )}
    </>
  );
}
