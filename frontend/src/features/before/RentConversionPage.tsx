import { CircleAlert, ExternalLink } from "lucide-react";
import { useState } from "react";
import { Trans, useTranslation } from "react-i18next";
import { useNavigate } from "react-router";
import { BottomCTA } from "@/components/app/BottomCTA";
import { StepHeader } from "@/components/app/StepHeader";
import { MARKET_LINKS } from "@/constants/externalLinks";
import { cn } from "@/lib/utils";
import { INPUT_CLASS } from "./AddressField";
import { getBeforePosition } from "./beforeTimelineModel";
import {
  BASE_RATE,
  calculateRentConversion,
  formatManwonKo,
  legalConversionRate,
} from "./rentConversionModel";
import { useBeforeTaskFinish } from "./useBeforeTaskFinish";

const TIMELINE_PATH = "/timeline?phase=BEFORE";

/** 주변 시세는 사용자가 직접 비교한다. 이 화면은 시세를 가져오지 않는다(가격 추정 금지, AGENTS.md) */
const MARKET_LINK_KEYS = Object.keys(MARKET_LINKS) as (keyof typeof MARKET_LINKS)[];

/**
 * 계약 전 3번: 전월세 전환율 확인 (API.md 8-4 · 12장). 단계 · 상세 화면 (디자인시스템 5-1).
 * 브라우저에서만 계산하고 입력값을 저장하지 않는다. 결과는 법정 전환율로 바꾼 월세일 뿐이라
 * "적정 월세"라고 부르지 않고, 새 계약에는 법적 효력이 없다는 것을 결과 바로 아래에 붙인다.
 */
export default function RentConversionPage() {
  const { t, i18n } = useTranslation();
  const navigate = useNavigate();
  const toTimeline = () => navigate(TIMELINE_PATH);
  const done = useBeforeTaskFinish("RENT_CONVERSION", toTimeline);
  const [jeonse, setJeonse] = useState("");
  const [deposit, setDeposit] = useState("");

  const rate = legalConversionRate();
  const result = calculateRentConversion(jeonse, deposit, rate);
  const depositError = jeonse && deposit && !result.ok && result.deposit;
  const amount =
    result.ok &&
    (i18n.language === "ko"
      ? formatManwonKo(result.monthlyWon)
      : result.monthlyWon.toLocaleString("en-US"));

  return (
    <>
      <StepHeader position={getBeforePosition("RENT_CONVERSION")} onBack={toTimeline} />
      <div className="flex flex-col gap-3 px-6 pb-6">
        <h1 className="font-display text-title text-fg">{t("rentConversion.title")}</h1>
        <p className="text-body text-fg-muted">{t("rentConversion.intro")}</p>

        <div className="mt-4">
          <div className="flex flex-wrap items-center justify-between gap-x-3 gap-y-1">
            <label htmlFor="rent-jeonse" className="text-heading text-fg font-bold">
              {t("rentConversion.jeonseLabel")}
            </label>
            <div className="flex flex-wrap gap-x-3 gap-y-1">
              {MARKET_LINK_KEYS.map((key) => (
                <a
                  key={key}
                  href={MARKET_LINKS[key]}
                  target="_blank"
                  rel="noreferrer"
                  className="text-label text-lime inline-flex items-center gap-1 font-semibold"
                >
                  {t(`rentConversion.links.${key}`)}
                  <ExternalLink className="size-3.5" aria-hidden />
                </a>
              ))}
            </div>
          </div>
          <input
            id="rent-jeonse"
            value={jeonse}
            onChange={(event) => setJeonse(event.target.value.replace(/\D/g, ""))}
            inputMode="numeric"
            autoComplete="off"
            maxLength={7}
            placeholder={t("rentConversion.jeonsePlaceholder")}
            className={cn(INPUT_CLASS, "mt-2")}
          />
        </div>

        <div className="mt-2">
          <label htmlFor="rent-deposit" className="text-heading text-fg font-bold">
            {t("rentConversion.depositLabel")}
          </label>
          <input
            id="rent-deposit"
            value={deposit}
            onChange={(event) => setDeposit(event.target.value.replace(/\D/g, ""))}
            inputMode="numeric"
            autoComplete="off"
            maxLength={7}
            placeholder={t("rentConversion.depositPlaceholder")}
            aria-invalid={depositError ? true : undefined}
            aria-describedby={depositError ? "rent-deposit-error" : undefined}
            className={cn(INPUT_CLASS, "mt-2", depositError && "border-fg")}
          />
          {depositError && (
            <p
              id="rent-deposit-error"
              role="alert"
              className="text-label text-fg mt-1.5 flex items-center gap-1.5"
            >
              <CircleAlert className="text-fg-muted size-4 shrink-0" aria-hidden />
              {t("rentConversion.depositNotLess")}
            </p>
          )}
        </div>

        <section
          aria-live="polite"
          className="bg-surface mt-4 flex flex-col items-center gap-3 rounded-lg p-5 text-center"
        >
          <p className="text-label text-fg-muted">
            {t("rentConversion.resultLabel", { rate: String(rate) })}
          </p>
          {amount ? (
            <p className="font-display text-hero text-fg">
              {t("rentConversion.monthly", { amount })}
            </p>
          ) : (
            <p className="text-body text-fg-dim py-2">{t("rentConversion.empty")}</p>
          )}
          <p className="text-caption text-fg-dim">{t("rentConversion.formula")}</p>
        </section>

        {/* 결과 바로 아래: 이 숫자가 법적으로 어디까지 힘이 있는지 (AGENTS.md 표현 수위) */}
        <section className="bg-surface mt-2 flex flex-col gap-3 rounded-lg p-5">
          <div className="flex flex-wrap items-start justify-between gap-2">
            <h2 className="text-heading text-fg min-w-0 flex-1 font-bold">
              {t("rentConversion.legal.title")}
            </h2>
            {/* 노랑 = 확인 필요. 위험이 아니라 "이 숫자를 기준 삼아 직접 비교해 보라"는 표시 */}
            <span className="bg-amber text-ink text-label rounded-sm px-2 py-1 font-semibold">
              {t("rentConversion.legal.chip")}
            </span>
          </div>
          <dl className="flex flex-col gap-3">
            <div>
              <dt className="text-label text-fg font-semibold">
                {t("rentConversion.legal.newTitle")}
              </dt>
              <dd className="text-body text-fg-muted mt-1">
                <Trans
                  i18nKey="rentConversion.legal.newDesc"
                  components={{ em: <strong className="text-fg font-semibold" /> }}
                />
              </dd>
            </div>
            <div>
              <dt className="text-label text-fg font-semibold">
                {t("rentConversion.legal.duringTitle")}
              </dt>
              <dd className="text-body text-fg-muted mt-1">
                {t("rentConversion.legal.duringDesc")}
              </dd>
            </div>
          </dl>
        </section>

        <div className="mt-2 flex flex-col gap-1.5">
          <p className="text-label text-fg font-semibold">{t("rentConversion.caution.title")}</p>
          <ul className="text-caption text-fg-muted flex list-disc flex-col gap-1 pl-4">
            <li>{t("rentConversion.caution.compare")}</li>
            <li>{t("rentConversion.caution.negotiate")}</li>
            <li>
              {t("rentConversion.caution.baseRate", {
                base: String(BASE_RATE.percent),
                date: BASE_RATE.decidedOn.replaceAll("-", "."),
              })}
            </li>
          </ul>
        </div>
      </div>

      <BottomCTA
        primary={{
          label: t("rentConversion.done"),
          onClick: done.finish,
          loading: done.saving,
          disabled: !result.ok,
        }}
        secondary={{ label: t("before.toTimeline"), onClick: toTimeline }}
        note={done.failed ? t("taskSave.failed") : t("rentConversion.privacyNote")}
      />
    </>
  );
}
