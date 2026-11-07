import type { ReactNode } from "react";
import { useRef, useState, type FormEvent } from "react";
import { useQuery } from "@tanstack/react-query";
import { Check } from "lucide-react";
import { useTranslation } from "react-i18next";
import { StepHeader } from "@/components/app/StepHeader";
import { BottomCTA } from "@/components/app/BottomCTA";
import { ActionButton } from "@/components/app/ActionButton";
import { FieldError } from "@/components/app/FieldError";
import { cn } from "@/lib/utils";
import type { AddressItem, AddressSearchResponse, FieldErrorReason } from "@/types/api";
import {
  addressKey,
  prepareLedgerDraft,
  type ContractLedgerDraft,
  type LedgerFields,
} from "./ledgerModel";

export type LedgerAddressSearch = (
  keyword: string,
  page?: number,
) => Promise<AddressSearchResponse>;
type Props = {
  saveFeedback?: ReactNode;
  saving?: boolean;
  onSkip?: () => void;
  initialDraft?: ContractLedgerDraft | null;
  search: LedgerAddressSearch;
  searchScope: string;
  onBack: () => void;
  onNext: (draft: ContractLedgerDraft) => void;
  onContinue?: () => void;
};
const EMPTY_FIELDS: LedgerFields = { dong: "", ho: "", use: "", area: "" };
const INPUT_CLASS =
  "bg-surface-2 text-body text-fg focus-visible:ring-lime mt-2 min-h-14 min-w-0 w-full rounded-md px-3 py-2 focus-visible:ring-2";

export function ContractLedgerInput({
  saveFeedback,
  saving = false,
  onSkip,
  initialDraft,
  search,
  searchScope,
  onBack,
  onNext,
  onContinue,
}: Props) {
  const { t } = useTranslation();
  const [keyword, setKeyword] = useState(initialDraft?.address.roadAddress ?? "");
  const [submitted, setSubmitted] = useState("");
  const [page, setPage] = useState(1);
  const [selected, setSelected] = useState<AddressItem | null>(initialDraft?.address ?? null);
  const lastAddress = useRef(initialDraft?.address ?? null);
  const [fields, setFields] = useState<LedgerFields>(
    initialDraft
      ? {
          dong: initialDraft.dong ?? "",
          ho: initialDraft.ho ?? "",
          use: initialDraft.use ?? "",
          area: initialDraft.exclusiveAreaM2 ?? "",
        }
      : EMPTY_FIELDS,
  );
  const [searchError, setSearchError] = useState<FieldErrorReason>();
  const [areaError, setAreaError] = useState<FieldErrorReason>();
  const areaInput = useRef<HTMLInputElement>(null);
  const query = useQuery({
    queryKey: ["ledger-addresses", searchScope, submitted, page],
    queryFn: () => search(submitted, page),
    enabled: submitted.length >= 2,
    retry: false,
    staleTime: 60_000,
  });
  const pages = Math.max(1, Math.ceil((query.data?.totalCount ?? 0) / 10));

  function submitSearch(event: FormEvent) {
    event.preventDefault();
    const next = keyword.trim();
    if (next.length < 2) {
      setSearchError(next ? "INVALID_FORMAT" : "REQUIRED");
      return;
    }
    setSearchError(undefined);
    setSelected(null);
    if (submitted === next && page === 1) void query.refetch();
    else {
      setPage(1);
      setSubmitted(next);
    }
  }

  function chooseAddress(address: AddressItem) {
    if (!lastAddress.current || addressKey(lastAddress.current) !== addressKey(address)) {
      setFields(EMPTY_FIELDS);
      setAreaError(undefined);
    }
    lastAddress.current = address;
    setSelected(address);
  }

  function continueToComparison() {
    if (!selected) return;
    const result = prepareLedgerDraft(selected, fields);
    if (!result.ok) {
      setAreaError(result.reason);
      areaInput.current?.focus();
      return;
    }
    setAreaError(undefined);
    onNext(result.draft);
  }

  return (
    <>
      <StepHeader position={{ phase: "DURING", order: 4, total: 5 }} onBack={onBack} />
      <div className="px-6 pt-4 pb-8">
        <h1 className="font-display text-title">{t("ledgerInput.title")}</h1>
        <p className="text-body text-fg-muted mt-4">{t("ledgerInput.intro")}</p>
        <section className="mt-6" aria-labelledby="ledger-address-title">
          <h2 id="ledger-address-title" className="text-heading font-bold">
            {t("ledgerInput.addressTitle")}
          </h2>
          <form onSubmit={submitSearch} noValidate className="mt-3">
            <label htmlFor="ledger-address-keyword" className="sr-only">
              {t("ledgerInput.searchLabel")}
            </label>
            <div className="flex items-start gap-2">
              <input
                id="ledger-address-keyword"
                type="search"
                value={keyword}
                maxLength={100}
                onChange={(event) => {
                  setKeyword(event.target.value);
                  setSubmitted("");
                  setSelected(null);
                  setSearchError(undefined);
                }}
                placeholder={t("ledgerInput.searchPlaceholder")}
                aria-invalid={Boolean(searchError)}
                aria-describedby="ledger-search-help ledger-search-error"
                className={cn(INPUT_CLASS, "mt-0 flex-1")}
              />
              <ActionButton
                type="submit"
                loading={query.isFetching}
                className="w-auto shrink-0 px-4"
              >
                {query.isFetching
                  ? t("ledgerInput.searching")
                  : query.isError
                    ? t("ledgerInput.retry")
                    : t("ledgerInput.search")}
              </ActionButton>
            </div>
            <p id="ledger-search-help" className="text-caption text-fg-muted mt-2">
              {t("ledgerInput.searchHelp")}
            </p>
            <FieldError id="ledger-search-error" reason={searchError} />
          </form>
          <div className="mt-3" aria-live="polite">
            {query.isFetching && (
              <p role="status" className="text-label text-fg-muted">
                {t("ledgerInput.loading")}
              </p>
            )}
            {!query.isFetching && submitted && query.isError && (
              <div className="bg-surface rounded-lg p-4" role="alert">
                <h3 className="text-heading font-bold">{t("ledgerInput.errorTitle")}</h3>
                <p className="text-body text-fg-muted mt-2">{t("ledgerInput.errorDesc")}</p>
              </div>
            )}
            {!query.isFetching && submitted && query.isSuccess && query.data.items.length === 0 && (
              <div className="bg-surface rounded-lg p-4" role="status">
                <h3 className="text-heading font-bold">{t("ledgerInput.noResults")}</h3>
                <p className="text-body text-fg-muted mt-2">{t("ledgerInput.noResultsDesc")}</p>
              </div>
            )}
          </div>
          {!query.isFetching && submitted && query.isSuccess && query.data.items.length > 0 && (
            <>
              <ul
                className="divide-line bg-surface mt-3 divide-y rounded-lg"
                aria-label={t("ledgerInput.results")}
              >
                {query.data.items.map((address) => (
                  <li key={addressKey(address)}>
                    <button
                      type="button"
                      aria-pressed={selected ? addressKey(selected) === addressKey(address) : false}
                      onClick={() => chooseAddress(address)}
                      className="focus-visible:ring-lime flex min-h-14 w-full items-center gap-3 rounded-md p-4 text-left focus-visible:ring-2"
                    >
                      <span className="min-w-0 flex-1">
                        <span className="text-body block font-semibold">{address.roadAddress}</span>
                        <span className="text-caption text-fg-muted mt-1 block">
                          {t("ledgerInput.jibun", { address: address.jibunAddress })}
                        </span>
                      </span>
                      {selected && addressKey(selected) === addressKey(address) && (
                        <Check className="text-lime size-5 shrink-0" aria-hidden />
                      )}
                    </button>
                  </li>
                ))}
              </ul>
              {pages > 1 && (
                <nav
                  aria-label={t("ledgerInput.pages")}
                  className="text-label mt-2 flex items-center justify-between gap-2"
                >
                  <button
                    type="button"
                    disabled={page === 1}
                    onClick={() => {
                      setSelected(null);
                      setPage(page - 1);
                    }}
                    className="focus-visible:ring-lime min-h-11 rounded-sm px-3 focus-visible:ring-2 disabled:opacity-40"
                  >
                    {t("ledgerInput.previous")}
                  </button>
                  <span>
                    {t("ledgerInput.page", { current: String(page), total: String(pages) })}
                  </span>
                  <button
                    type="button"
                    disabled={page >= pages}
                    onClick={() => {
                      setSelected(null);
                      setPage(page + 1);
                    }}
                    className="focus-visible:ring-lime min-h-11 rounded-sm px-3 focus-visible:ring-2 disabled:opacity-40"
                  >
                    {t("ledgerInput.next")}
                  </button>
                </nav>
              )}
            </>
          )}
          {selected && (
            <p className="text-label text-fg-muted mt-3" role="status">
              {t("ledgerInput.selected", { address: selected.roadAddress })}
            </p>
          )}
        </section>
        <section className="mt-6" aria-labelledby="ledger-fields-title">
          <h2 id="ledger-fields-title" className="text-heading font-bold">
            {t("ledgerInput.fieldsTitle")}
          </h2>
          <div className="mt-3 grid grid-cols-2 gap-3">
            {(["dong", "ho"] as const).map((field) => (
              <label key={field} className="text-label text-fg-muted">
                {t(`ledgerInput.${field}`)}
                <input
                  type="text"
                  value={fields[field]}
                  maxLength={50}
                  autoComplete="off"
                  onChange={(event) => setFields({ ...fields, [field]: event.target.value })}
                  className={INPUT_CLASS}
                />
              </label>
            ))}
          </div>
          <label className="text-label text-fg-muted mt-4 block">
            {t("ledgerInput.use")}
            <input
              type="text"
              value={fields.use}
              maxLength={100}
              autoComplete="off"
              onChange={(event) => setFields({ ...fields, use: event.target.value })}
              className={INPUT_CLASS}
            />
          </label>
          <label htmlFor="ledger-exclusive-area" className="text-label text-fg-muted mt-4 block">
            {t("ledgerInput.area")}
          </label>
          <input
            id="ledger-exclusive-area"
            ref={areaInput}
            type="text"
            inputMode="decimal"
            value={fields.area}
            maxLength={20}
            onChange={(event) => {
              setFields({ ...fields, area: event.target.value });
              setAreaError(undefined);
            }}
            placeholder={t("ledgerInput.optional")}
            aria-invalid={Boolean(areaError)}
            aria-describedby="ledger-area-help ledger-area-error"
            className={INPUT_CLASS}
          />
          <p id="ledger-area-help" className="text-caption text-fg-muted mt-2">
            {t("ledgerInput.areaHelp")}
          </p>
          <FieldError id="ledger-area-error" reason={areaError} />
        </section>
      </div>
      {saveFeedback}
      <BottomCTA
        primary={{
          loading: saving,
          label: saving ? t("taskSave.saving") : t("ledgerInput.compare"),
          onClick: continueToComparison,
          disabled: !selected || query.isFetching,
        }}
        secondary={
          onSkip
            ? { label: t("taskStatus.SKIPPED"), onClick: onSkip }
            : onContinue
              ? { label: t("taskDetail.nextClauses"), onClick: onContinue }
              : undefined
        }
        note={onContinue ? t("taskDetail.inputDraft") : t("ledgerInput.note")}
      />
    </>
  );
}
