import { useEffect, useRef, useState } from "react";
import type { TFunction } from "i18next";
import { useTranslation } from "react-i18next";
import { useNavigate } from "react-router";
import { BottomCTA } from "@/components/app/BottomCTA";
import { FieldError } from "@/components/app/FieldError";
import { LinkCard } from "@/components/app/LinkCard";
import { StepHeader } from "@/components/app/StepHeader";
import { fieldReason, isApiError } from "@/lib/api";
import { useHousingPrices } from "@/lib/api/housingPrices";
import { formatKrw, toWon } from "@/lib/money";
import { cn } from "@/lib/utils";
import type {
  AddressItem,
  FieldErrorReason,
  HousingPriceQuery,
  HousingPriceResponse,
  OfficetelCandidate,
  OfficialPriceType,
} from "@/types/api";
import { AddressField, INPUT_CLASS } from "./AddressField";
import { getBeforePosition } from "./beforeTimelineModel";
import { useBeforeTaskFinish } from "./useBeforeTaskFinish";

const TIMELINE_PATH = "/timeline?phase=BEFORE";
type PriceHouseType = HousingPriceQuery["houseType"];
const HOUSE_TYPES: PriceHouseType[] = ["VILLA", "APARTMENT", "OFFICETEL"];
/** 브이월드는 숫자 호만 받는다. 오피스텔 기준시가 파일은 "A-101" 처럼 글자가 섞인 호가 있다 */
const HO_PATTERN: Record<PriceHouseType, RegExp> = {
  VILLA: /^\d{1,6}$/,
  APARTMENT: /^\d{1,6}$/,
  OFFICETEL: /^[0-9A-Za-z가-힣-]{1,20}$/,
};

type Errors = Partial<Record<"address" | "ho" | "deposit", FieldErrorReason>>;

/**
 * 계약 전 2번: 보증금이 공시가격의 몇 %인지 (API.md 8-9). 단계 · 상세 화면 (디자인시스템 5-1).
 * 가격을 추정하지 않고 공시된 값과 보증금의 비율, 같은 건물 거래 목록만 보여 준다(평균 없음).
 * 아직 저장하지 않는 흐름이다. 로그인 시 주소 저장 · 미리 채움(8-3)은 내 계약 API 머지 뒤에 붙인다.
 */
export default function HousingPricePage() {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const [houseType, setHouseType] = useState<PriceHouseType>("VILLA");
  const [address, setAddress] = useState<AddressItem | null>(null);
  const [dong, setDong] = useState("");
  const [ho, setHo] = useState("");
  const [deposit, setDeposit] = useState("");
  const [area, setArea] = useState("");
  const [errors, setErrors] = useState<Errors>({});
  const [query, setQuery] = useState<HousingPriceQuery | null>(null);
  const result = useHousingPrices(query);
  const resultRef = useRef<HTMLDivElement>(null);

  const position = getBeforePosition("DEPOSIT_RATIO");
  const toTimeline = () => navigate(TIMELINE_PATH);
  const serverReason = (field: string) => fieldReason(result.error, field);
  const depositWon = Number(deposit) > 0 ? toWon(Number(deposit)) : null;

  /** 입력을 고친 뒤에는 이전 집의 결과를 새 집의 결과처럼 보여 주지 않는다 */
  function edit<T>(setter: (value: T) => void) {
    return (value: T) => {
      setter(value);
      setQuery(null);
      setErrors({});
    };
  }

  function search() {
    const hoValue = ho.trim().replace(/호$/, "");
    const next: Errors = {
      // pnu 가 없는 주소(확정 전 지번 등)는 공시가격을 찾을 수 없다
      address: !address ? "REQUIRED" : address.pnu ? undefined : "INVALID_FORMAT",
      ho: !hoValue
        ? "REQUIRED"
        : HO_PATTERN[houseType].test(hoValue)
          ? undefined
          : "INVALID_FORMAT",
      deposit: depositWon ? undefined : "REQUIRED",
    };
    setErrors(next);
    if (!address?.pnu || next.ho || !depositWon) return;
    const areaValue = Number(area);
    setQuery({
      houseType,
      pnu: address.pnu,
      lawdCd: address.lawdCd,
      jibunAddress: address.jibunAddress,
      dong: dong.trim() || undefined,
      ho: hoValue,
      deposit: depositWon,
      exclusiveArea: area.trim() && areaValue > 0 ? areaValue : undefined,
      // 오피스텔: 지번으로 건물을 못 찾으면 서버가 건물명으로 후보를 찾는다
      buildingName: houseType === "OFFICETEL" ? (address.buildingName ?? undefined) : undefined,
    });
  }

  /** 후보를 고르면 그 행으로 다시 계산한다. 입력은 그대로 둔다 */
  function pick(unitId: string) {
    setQuery((current) => (current ? { ...current, unitId } : current));
  }

  function reset() {
    setAddress(null);
    setDong("");
    setHo("");
    // 면적이 남아 있으면 다른 집의 실거래가 걸러져서 거래가 없는 것처럼 보인다
    setArea("");
    setQuery(null);
  }

  const done = useBeforeTaskFinish("DEPOSIT_RATIO", toTimeline);

  const isLoading = result.isFetching;
  const data = !isLoading ? result.data : undefined;
  // 입력 검증(400)은 칸 아래에 보여 주고, 그 밖의 실패(502 등)만 실패 화면으로
  const hasFieldError = isApiError(result.error, "VALIDATION_FAILED");
  const failed = !isLoading && result.isError && !hasFieldError;
  // 기관 장애면 비율을 못 봤으므로 완료 대신 다시 시도를 주 버튼으로 둔다 (명단 화면과 같은 방식)
  const unavailable = data?.officialPriceStatus === "UNAVAILABLE";
  const hasOutcome = Boolean(data) || failed;

  // 결과는 입력칸 아래에 나와서 버튼을 누른 뒤 화면 밖에 있다. 나오면 그 자리로 내려 준다
  useEffect(() => {
    if (hasOutcome) resultRef.current?.scrollIntoView({ behavior: "smooth", block: "start" });
  }, [hasOutcome]);

  return (
    <>
      <StepHeader position={position} onBack={toTimeline} />
      <div className="flex flex-col gap-6 px-6 pb-6">
        <div>
          <h1 className="font-display text-title text-fg whitespace-pre-line">
            {t("before.price.title")}
          </h1>
          <p className="text-body text-fg-muted mt-2">{t("before.price.desc")}</p>
        </div>

        <fieldset>
          <legend className="text-heading text-fg font-bold">
            {t("before.price.houseTypeLabel")}
          </legend>
          <div className="mt-2 flex flex-wrap gap-2">
            {HOUSE_TYPES.map((value) => (
              <button
                key={value}
                type="button"
                aria-pressed={houseType === value}
                onClick={() => edit(setHouseType)(value)}
                className={cn(
                  "text-label h-11 rounded-full px-5 font-semibold",
                  houseType === value ? "bg-lime text-ink" : "bg-surface text-fg-muted",
                )}
              >
                {t(`before.price.houseType.${value}`)}
              </button>
            ))}
          </div>
          {houseType === "OFFICETEL" && (
            <p className="text-caption text-fg-muted mt-1.5">{t("before.price.officetelHint")}</p>
          )}
        </fieldset>

        <AddressField
          id="price-address"
          address={address}
          onSelect={edit(setAddress)}
          dong={dong}
          onDong={edit(setDong)}
          ho={ho}
          onHo={edit(setHo)}
          addressError={errors.address ?? serverReason("pnu") ?? serverReason("lawdCd")}
          hoError={errors.ho ?? serverReason("ho")}
          hoInputMode={houseType === "OFFICETEL" ? "text" : "numeric"}
        />

        <div>
          <label htmlFor="price-deposit" className="text-heading text-fg font-bold">
            {t("before.price.depositLabel")}
          </label>
          <input
            id="price-deposit"
            value={deposit}
            onChange={(event) => edit(setDeposit)(event.target.value.replace(/\D/g, ""))}
            inputMode="numeric"
            autoComplete="off"
            maxLength={7}
            placeholder={t("before.price.depositPlaceholder")}
            aria-invalid={errors.deposit ? true : undefined}
            className={cn(INPUT_CLASS, "mt-2", errors.deposit && "border-fg")}
          />
          <FieldError reason={errors.deposit ?? serverReason("deposit")} />
          {depositWon && (
            <p className="text-caption text-fg-muted mt-1.5">
              {t("before.price.depositPreview", { amount: formatKrw(depositWon) })}
            </p>
          )}
        </div>

        <div>
          <label htmlFor="price-area" className="text-heading text-fg font-bold">
            {t("before.price.areaLabel")}
          </label>
          <input
            id="price-area"
            value={area}
            onChange={(event) => edit(setArea)(event.target.value.replace(/[^\d.]/g, ""))}
            inputMode="decimal"
            autoComplete="off"
            maxLength={8}
            placeholder={t("before.price.areaPlaceholder")}
            className={cn(INPUT_CLASS, "mt-2")}
          />
          <p className="text-caption text-fg-muted mt-1.5">{t("before.price.areaHint")}</p>
        </div>

        <div ref={resultRef} aria-live="polite" className="flex scroll-mt-4 flex-col gap-3">
          {isLoading && <p className="text-body text-fg-muted">{t("before.price.searching")}</p>}
          {failed && <FailedResult />}
          {data && <PriceResult data={data} onPick={pick} />}
        </div>
      </div>

      {failed || unavailable ? (
        <BottomCTA
          primary={{ label: t("error.retry"), onClick: () => void result.refetch() }}
          secondary={{ label: t("before.toTimeline"), onClick: toTimeline }}
        />
      ) : data ? (
        <BottomCTA
          primary={{ label: t("before.price.done"), onClick: done.finish, loading: done.saving }}
          secondary={{ label: t("before.price.searchAnother"), onClick: reset }}
          note={done.failed ? t("taskSave.failed") : undefined}
        />
      ) : (
        <BottomCTA
          primary={{ label: t("before.price.search"), onClick: search, loading: isLoading }}
          note={t("before.price.privacyNote")}
        />
      )}
    </>
  );
}

function PriceResult({
  data,
  onPick,
}: {
  data: HousingPriceResponse;
  onPick: (unitId: string) => void;
}) {
  const type = data.officialPriceType;
  return (
    <>
      {data.officialPriceStatus === "FOUND" && <RatioCard data={data} />}
      {data.officialPriceStatus === "AMBIGUOUS" &&
        (data.candidates.length > 0 ? (
          <CandidatesCard data={data} onPick={onPick} />
        ) : (
          <NotFoundCard type={type} />
        ))}
      {data.officialPriceStatus === "NOT_FOUND" && <NotFoundCard type={type} />}
      {data.officialPriceStatus === "UNAVAILABLE" && <UnavailableCard type={type} />}
      <TradesCard trades={data.trades} />
    </>
  );
}

/**
 * 오피스텔 기준시가 파일에 같은 호가 여러 줄이고 값이 달라 서버가 고르지 않았다 (API.md 8-9).
 * 임의로 고르거나 평균을 내지 않고, 계약서의 층 · 면적과 맞는 줄을 사용자가 고른다.
 */
function CandidatesCard({
  data,
  onPick,
}: {
  data: HousingPriceResponse;
  onPick: (unitId: string) => void;
}) {
  const { t } = useTranslation();
  return (
    <section className="bg-surface flex flex-col gap-3 rounded-lg p-5">
      <h2 className="text-heading text-fg font-bold">{t("before.price.candidatesTitle")}</h2>
      <p className="text-body text-fg-muted">{t("before.price.candidatesDesc")}</p>
      <ul className="flex flex-col gap-2">
        {data.candidates.map((c) => (
          <li key={c.unitId}>
            <button
              type="button"
              onClick={() => onPick(c.unitId)}
              className="bg-surface-2 flex min-h-11 w-full items-center justify-between gap-3 rounded-md p-4 text-left"
            >
              <span className="min-w-0">
                <span className="text-label text-fg block font-semibold">
                  {candidateTitle(c, t)}
                </span>
                <span className="text-caption text-fg-muted block">
                  {t("before.price.candidateArea", {
                    exclusive: String(c.exclusiveArea),
                    shared: c.sharedArea === null ? "-" : String(c.sharedArea),
                  })}
                  {c.buildingName ? ` · ${c.buildingName}` : ""}
                </span>
              </span>
              {c.officialPrice !== null && (
                <span className="font-display text-figure text-fg shrink-0">
                  {formatKrw(c.officialPrice)}
                </span>
              )}
            </button>
          </li>
        ))}
      </ul>
    </section>
  );
}

function candidateTitle(c: OfficetelCandidate, t: TFunction) {
  const ho = t("before.price.candidateHo", { ho: c.ho });
  if (c.floor === null) return ho;
  const floor =
    c.floor < 0
      ? t("before.price.tradeBasement", { floor: String(-c.floor) })
      : t("before.price.tradeFloor", { floor: String(c.floor) });
  return `${floor} · ${ho}`;
}

/** 비율은 판단이 아니라 값이라 신호색 없이 보여 준다. 위험 · 안전 기준선도 긋지 않는다 (AGENTS.md 표현 수위) */
function RatioCard({ data }: { data: HousingPriceResponse }) {
  const { t } = useTranslation();
  const priceName = t(`before.price.priceName.${data.officialPriceType}`);
  return (
    <section className="bg-surface flex flex-col gap-4 rounded-lg p-5">
      <div>
        <p className="text-label text-fg-muted font-medium">
          {t("before.price.ratioLabel", { priceName })}
        </p>
        {data.depositRatio !== null && (
          <p className="font-display text-hero text-fg mt-1">{data.depositRatio.toFixed(1)}%</p>
        )}
      </div>
      <dl className="bg-surface-2 flex flex-col gap-3 rounded-md p-4">
        <ValueRow label={t("before.price.deposit")} won={data.deposit} />
        {data.officialPrice !== null && (
          <ValueRow
            label={
              data.baseYear
                ? t("before.price.baseYear", { year: String(data.baseYear), priceName })
                : priceName
            }
            won={data.officialPrice}
          />
        )}
      </dl>
      <p className="text-caption text-fg-muted">
        {t(`before.price.priceNote.${data.officialPriceType}`)}
      </p>
    </section>
  );
}

function ValueRow({ label, won }: { label: string; won: number }) {
  return (
    <div className="flex items-baseline justify-between gap-3">
      <dt className="text-body text-fg-muted">{label}</dt>
      <dd className="font-display text-figure text-fg">{formatKrw(won)}</dd>
    </div>
  );
}

/** 직접 찾는 곳: 공동주택가격은 부동산공시가격알리미, 오피스텔 기준시가는 홈택스 */
function DirectLink({ type }: { type: OfficialPriceType }) {
  const { t } = useTranslation();
  return type === "NTS_STANDARD_PRICE" ? (
    <LinkCard linkKey="hometax" description={t("before.price.hometaxStandardPrice")} />
  ) : (
    <LinkCard linkKey="realtyprice" />
  );
}

function NotFoundCard({ type }: { type: OfficialPriceType }) {
  const { t } = useTranslation();
  return (
    <>
      <section className="bg-surface flex flex-col gap-3 rounded-lg p-5">
        <h2 className="text-heading text-fg font-bold">
          {t(`before.price.notFoundTitle.${type}`)}
        </h2>
        <p className="text-body text-fg">{t(`before.price.notFoundDesc.${type}`)}</p>
      </section>
      <DirectLink type={type} />
    </>
  );
}

/** 실패에는 신호색을 쓰지 않고, 공시가격이 없다는 뜻이 아님을 먼저 알린다 (디자인시스템 5-3) */
function UnavailableCard({ type }: { type: OfficialPriceType }) {
  const { t } = useTranslation();
  return (
    <>
      <section className="bg-surface flex flex-col gap-3 rounded-lg p-5">
        <h2 className="text-heading text-fg font-bold">
          {t(`before.price.unavailableTitle.${type}`)}
        </h2>
        <p className="text-body text-fg">{t(`before.price.unavailableDesc.${type}`)}</p>
      </section>
      <DirectLink type={type} />
    </>
  );
}

function FailedResult() {
  const { t } = useTranslation();
  return (
    <section className="bg-surface flex flex-col gap-3 rounded-lg p-5">
      <h2 className="text-heading text-fg font-bold">{t("before.price.failedTitle")}</h2>
      <p className="text-body text-fg-muted">{t("before.price.failedKept")}</p>
      <p className="text-body text-fg">{t("error.EXTERNAL_API_FAILED")}</p>
    </section>
  );
}

/** 거래 목록은 12달이라 해가 바뀌므로 연도까지 쓴다: "2026-09-14" → "2026.9.14" */
function formatDealDate(isoDate: string) {
  const [year, month, day] = isoDate.split("-");
  return `${year}.${Number(month)}.${Number(day)}`;
}

type TradeItem = HousingPriceResponse["trades"]["items"][number];

/** 층 · 면적을 못 읽은 거래(API.md 8-9)는 그 칸만 빼고 보여 준다. 둘 다 없으면 빈 줄 */
function tradeDetail(item: TradeItem, t: TFunction) {
  const parts: string[] = [];
  if (item.floor !== null) {
    parts.push(
      item.floor < 0
        ? t("before.price.tradeBasement", { floor: String(-item.floor) })
        : t("before.price.tradeFloor", { floor: String(item.floor) }),
    );
  }
  if (item.exclusiveArea !== null) {
    parts.push(t("before.price.tradeArea", { area: String(item.exclusiveArea) }));
  }
  return parts.join(" · ");
}

function TradesCard({ trades }: { trades: HousingPriceResponse["trades"] }) {
  const { t } = useTranslation();
  const month = (yyyyMm: string) => yyyyMm.replace("-", ".");
  return (
    <section className="bg-surface flex flex-col gap-3 rounded-lg p-5">
      <div>
        <h2 className="text-heading text-fg font-bold">{t("before.price.tradesTitle")}</h2>
        <p className="text-caption text-fg-muted mt-0.5">
          {t("before.price.tradesPeriod", { from: month(trades.from), to: month(trades.to) })}
        </p>
      </div>
      {trades.items.length === 0 ? (
        <p className="text-body text-fg-muted">{t("before.price.tradesEmpty")}</p>
      ) : (
        <ul className="flex flex-col gap-2">
          {trades.items.map((item, index) => (
            <li
              key={`${item.dealDate}-${item.floor}-${index}`}
              className="bg-surface-2 flex items-center justify-between gap-3 rounded-md p-4"
            >
              <div className="min-w-0">
                <p className="text-label text-fg font-semibold">{formatDealDate(item.dealDate)}</p>
                <p className="text-caption text-fg-muted">{tradeDetail(item, t)}</p>
              </div>
              <p className="font-display text-figure text-fg shrink-0">
                {formatKrw(item.dealAmount)}
              </p>
            </li>
          ))}
        </ul>
      )}
      <p className="text-caption text-fg-muted">{t("before.price.tradesNote")}</p>
    </section>
  );
}
