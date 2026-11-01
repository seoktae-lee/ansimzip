import { useEffect, useRef, useState } from "react";
import { useTranslation } from "react-i18next";
import { useNavigate } from "react-router";
import { BottomCTA } from "@/components/app/BottomCTA";
import { CheckResultCard } from "@/components/app/CheckResultCard";
import { FieldError } from "@/components/app/FieldError";
import { LinkCard } from "@/components/app/LinkCard";
import { StepHeader } from "@/components/app/StepHeader";
import { fieldReason } from "@/lib/api";
import { useDefaulters } from "@/lib/api/defaulters";
import { readStorage, writeStorage } from "@/lib/storage";
import { getBeforePosition } from "./beforeTimelineModel";
import type { DefaulterItem, DefaulterResponse, FieldErrorReason, IsoDate } from "@/types/api";

const TIMELINE_PATH = "/timeline?phase=BEFORE";
const INPUT_ID = "defaulter-name";
const ERROR_ID = "defaulter-name-error";

/** 계약 전 4번: 집주인 이름 공개 명단 조회 (API.md 8-8). 상세 화면 (디자인시스템 5-1) */
export default function DefaulterListPage() {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const inputRef = useRef<HTMLInputElement>(null);
  const [draft, setDraft] = useState("");
  const [name, setName] = useState<string | null>(null);
  const [inputError, setInputError] = useState<FieldErrorReason>();
  const query = useDefaulters(name);
  const reason = inputError ?? fieldReason(query.error, "name");
  const response = !query.isFetching ? query.data : undefined;
  const failed =
    !query.isFetching &&
    ((query.isError && !fieldReason(query.error, "name")) || response?.match === "UNAVAILABLE");

  useEffect(() => {
    inputRef.current?.focus();
  }, []);

  function search() {
    const trimmed = draft.trim();
    if (!trimmed) {
      setInputError("REQUIRED");
      inputRef.current?.focus();
      return;
    }
    setInputError(undefined);
    if (trimmed === name) void query.refetch();
    else setName(trimmed);
  }

  function changeDraft(value: string) {
    setDraft(value);
    setInputError(undefined);
    // 입력을 고친 뒤에는 이전 이름의 결과를 새 이름의 결과처럼 보여주지 않는다
    setName(null);
  }

  function reset() {
    changeDraft("");
    inputRef.current?.focus();
  }

  const toTimeline = () => navigate(TIMELINE_PATH);

  /** PUT /tasks/{taskCode}/status 머지 전이라 비로그인 규칙(API.md 8-4)대로 브라우저에 남긴다 */
  function finish() {
    writeStorage("tasks", {
      ...readStorage("tasks"),
      DEFAULTER_LIST: { status: "DONE", updatedAt: new Date().toISOString() },
    });
    toTimeline();
  }

  return (
    <>
      <StepHeader position={getBeforePosition("DEFAULTER_LIST")} onBack={toTimeline} />
      <div className="flex flex-col gap-3 px-6 pb-6">
        <h1 className="font-display text-title text-fg">{t("defaulter.title")}</h1>
        <p className="text-body text-fg-muted">{t("defaulter.desc")}</p>

        <form
          className="mt-5"
          noValidate
          onSubmit={(event) => {
            event.preventDefault();
            search();
          }}
        >
          <label htmlFor={INPUT_ID} className="text-label text-fg-muted font-medium">
            {t("defaulter.nameLabel")}
          </label>
          <input
            ref={inputRef}
            id={INPUT_ID}
            value={draft}
            onChange={(event) => changeDraft(event.target.value)}
            maxLength={100}
            autoComplete="off"
            enterKeyHint="search"
            placeholder={t("defaulter.namePlaceholder")}
            aria-invalid={reason ? true : undefined}
            aria-describedby={reason ? ERROR_ID : undefined}
            className={`bg-surface-2 text-fg placeholder:text-fg-dim mt-2 h-12 w-full rounded-md border px-4 text-base outline-none ${
              reason ? "border-fg" : "focus:border-lime border-transparent"
            }`}
          />
          <FieldError id={ERROR_ID} reason={reason} />
        </form>

        <div aria-live="polite" className="mt-3 flex flex-col gap-3">
          {query.isFetching && (
            <p className="text-body text-fg-muted">{t("defaulter.searching")}</p>
          )}
          {failed && <UnavailableResult />}
          {response?.match === "MATCHED" && <MatchedResult response={response} />}
          {response?.match === "NOT_MATCHED" && <NotMatchedResult response={response} />}
        </div>
      </div>

      {failed ? (
        <BottomCTA
          primary={{ label: t("error.retry"), onClick: search }}
          secondary={{ label: t("defaulter.toTimeline"), onClick: toTimeline }}
        />
      ) : response ? (
        <BottomCTA
          primary={{ label: t("defaulter.done"), onClick: finish }}
          secondary={{ label: t("defaulter.searchAnother"), onClick: reset }}
        />
      ) : (
        <BottomCTA
          primary={{ label: t("defaulter.search"), onClick: search, loading: query.isFetching }}
          note={t("defaulter.privacy")}
        />
      )}
    </>
  );
}

function MatchedResult({ response }: { response: DefaulterResponse }) {
  const { t } = useTranslation();
  return (
    <>
      <CheckResultCard title={t("defaulter.matchedTitle")} result="NEEDS_CHECK">
        <p>{t("defaulter.sameName")}</p>
        <ul className="mt-3 flex flex-col gap-3">
          {response.items.map((item, index) => (
            <DefaulterRow key={`${item.name}-${index}`} item={item} />
          ))}
        </ul>
      </CheckResultCard>
      <BaseDate date={response.baseDate} />
    </>
  );
}

function DefaulterRow({ item }: { item: DefaulterItem }) {
  const { t } = useTranslation();
  const details = [
    item.isCorporation
      ? t("defaulter.corporation")
      : item.age !== null
        ? t("defaulter.age", { age: String(item.age) })
        : null,
    item.region,
  ].filter(Boolean);
  return (
    <li className="bg-surface-2 rounded-md p-4">
      <p className="text-heading text-fg font-bold">{item.name}</p>
      {details.length > 0 && <p className="text-label text-fg-muted mt-1">{details.join(" · ")}</p>}
    </li>
  );
}

/** "명단에 없음"을 안전으로 읽지 않게 '특이사항 없음' 배지를 쓰지 않는다 (AGENTS.md) */
function NotMatchedResult({ response }: { response: DefaulterResponse }) {
  const { t } = useTranslation();
  return (
    <>
      <section className="bg-surface flex flex-col gap-3 rounded-lg p-5">
        <h2 className="text-heading text-fg font-bold">{t("defaulter.notMatchedTitle")}</h2>
        <p className="text-body text-fg">{t("defaulter.notGuaranteed")}</p>
      </section>
      <BaseDate date={response.baseDate} />
    </>
  );
}

/** 실패에는 신호색을 쓰지 않고, 명단에 없다는 뜻이 아님을 먼저 알린다 (디자인시스템 5-3) */
function UnavailableResult() {
  const { t } = useTranslation();
  return (
    <>
      <section className="bg-surface flex flex-col gap-3 rounded-lg p-5">
        <h2 className="text-heading text-fg font-bold">{t("defaulter.unavailableTitle")}</h2>
        <p className="text-body text-fg">{t("defaulter.unavailableDesc")}</p>
      </section>
      <LinkCard linkKey="khug" description={t("defaulter.officialLink")} />
    </>
  );
}

function BaseDate({ date }: { date: IsoDate | null }) {
  const { t } = useTranslation();
  if (!date) return null;
  const [year, month, day] = date.split("-");
  return (
    <p className="text-caption text-fg-dim">
      {t("defaulter.baseDate", { date: `${year}.${Number(month)}.${Number(day)}` })}
    </p>
  );
}
