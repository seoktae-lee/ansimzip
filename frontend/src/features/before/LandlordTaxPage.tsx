import { Trans, useTranslation } from "react-i18next";
import { useNavigate } from "react-router";
import { BottomCTA } from "@/components/app/BottomCTA";
import { LinkCard } from "@/components/app/LinkCard";
import { StepHeader } from "@/components/app/StepHeader";
import type { ExternalLinkKey } from "@/constants/externalLinks";
import { TaskDetailStep } from "@/features/tasks/TaskDetailStep";
import { getBeforePosition } from "./beforeTimelineModel";
import { useBeforeTaskFinish } from "./useBeforeTaskFinish";

const TIMELINE_PATH = "/timeline?phase=BEFORE";

/** 집주인이 증명서를 떼는 곳. 세입자가 대신 뗄 수는 없어서 설명을 "집주인이 ~"로 바꿔 단다 */
const ISSUE_LINKS: ExternalLinkKey[] = ["hometax", "gov24", "wetax"];

/**
 * 계약 전 5번: 집주인 밀린 세금 확인 (API.md 8-4 "안내 + 링크", 시안 흐름도 7쪽). 단계 · 상세 화면 (디자인시스템 5-1).
 * 조회 API가 없다. 세입자가 집주인 세금을 직접 볼 수 없어서, 법이 정한 "보여 달라고 하기"를 안내하고 사용자가 끝낸다.
 */
export default function LandlordTaxPage() {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const toTimeline = () => navigate(TIMELINE_PATH);
  const done = useBeforeTaskFinish("LANDLORD_TAX", toTimeline);

  return (
    <>
      <StepHeader position={getBeforePosition("LANDLORD_TAX")} onBack={toTimeline} />
      <div className="flex flex-col gap-3 px-6 pb-6">
        <h1 className="font-display text-title text-fg whitespace-pre-line">
          {t("landlordTax.title")}
        </h1>
        <p className="text-body text-fg-muted">{t("landlordTax.intro")}</p>

        <section className="bg-surface mt-3 flex flex-col gap-3 rounded-lg p-5">
          <div className="flex flex-wrap items-start justify-between gap-2">
            <h2 className="text-heading text-fg min-w-0 flex-1 font-bold">
              {t("landlordTax.dutyTitle")}
            </h2>
            {/* 노랑 = 확인 필요. 위험하다는 뜻이 아니라 꼭 받아 봐야 한다는 표시 */}
            <span className="bg-amber text-ink text-label rounded-sm px-2 py-1 font-semibold">
              {t("landlordTax.dutyChip")}
            </span>
          </div>
          <p className="text-body text-fg">
            <Trans
              i18nKey="landlordTax.dutyDesc"
              components={{ em: <strong className="text-lime font-semibold" /> }}
            />
          </p>
        </section>

        <h2 className="font-display text-heading text-fg mt-5">{t("landlordTax.howTitle")}</h2>
        <ol className="mt-2 flex flex-col gap-6">
          <TaskDetailStep number={1} title={t("landlordTax.askTitle")} mode={t("identity.manual")}>
            <p className="text-body text-fg-muted">{t("landlordTax.askDesc")}</p>
            <p className="text-label text-fg-muted mt-3">{t("landlordTax.issueWhere")}</p>
            <div className="mt-2 flex flex-col gap-2">
              {ISSUE_LINKS.map((key) => (
                <LinkCard
                  key={key}
                  linkKey={key}
                  description={t(`landlordTax.issue.${key}` as "landlordTax.issue.hometax")}
                />
              ))}
            </div>
          </TaskDetailStep>
          <TaskDetailStep
            number={2}
            title={t("landlordTax.consentTitle")}
            mode={t("identity.manual")}
          >
            <p className="text-body text-fg-muted">{t("landlordTax.consentDesc")}</p>
          </TaskDetailStep>
          <TaskDetailStep
            number={3}
            title={t("landlordTax.unpaidTitle")}
            mode={t("identity.manual")}
          >
            <p className="text-body text-fg-muted">{t("landlordTax.unpaidDesc")}</p>
          </TaskDetailStep>
        </ol>

        <p className="text-caption text-fg-dim mt-4">{t("landlordTax.disclaimer")}</p>
      </div>

      <BottomCTA
        primary={{ label: t("landlordTax.done"), onClick: done.finish, loading: done.saving }}
        secondary={{ label: t("landlordTax.toTimeline"), onClick: toTimeline }}
        note={done.failed ? t("taskSave.failed") : undefined}
      />
    </>
  );
}
