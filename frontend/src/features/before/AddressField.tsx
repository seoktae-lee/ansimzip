import { useEffect, useState } from "react";
import { useTranslation } from "react-i18next";
import { FieldError } from "@/components/app/FieldError";
import { useAddressSearch } from "@/lib/api/addresses";
import { cn } from "@/lib/utils";
import type { AddressItem, FieldErrorReason } from "@/types/api";

export const INPUT_CLASS =
  "bg-surface-2 text-fg placeholder:text-fg-dim focus:border-lime h-12 w-full rounded-md border border-transparent px-4 text-base outline-none";

type Props = {
  id: string;
  address: AddressItem | null;
  onSelect: (address: AddressItem | null) => void;
  dong: string;
  onDong: (value: string) => void;
  ho: string;
  onHo: (value: string) => void;
  /** 주소 칸 오류 (예: 고르지 않음) */
  addressError?: FieldErrorReason;
  /** 호 칸 오류 */
  hoError?: FieldErrorReason;
  /** 호 칸 키패드. 등기부 화면은 오피스텔 "A-101" 도 받아야 해서 기본은 글자 키패드 */
  hoInputMode?: "text" | "numeric";
};

/**
 * 계약 전 1번(등기부) · 2번(공시가) 공통 주소 입력: 도로명주소 검색(8-2) + 동 · 호 칸.
 * 검색 결과는 서버가 만든 주소 키(4-2)를 그대로 들고 있다가 각 API 에 다시 보낸다.
 */
export function AddressField({
  id,
  address,
  onSelect,
  dong,
  onDong,
  ho,
  onHo,
  addressError,
  hoError,
  hoInputMode = "text",
}: Props) {
  const { t } = useTranslation();
  const [keyword, setKeyword] = useState("");
  const [debounced, setDebounced] = useState("");
  const search = useAddressSearch(address ? "" : debounced);

  // 글자마다 도로명주소 API 를 부르지 않게 입력이 멈춘 뒤 검색한다
  useEffect(() => {
    const timer = setTimeout(() => setDebounced(keyword), 300);
    return () => clearTimeout(timer);
  }, [keyword]);

  return (
    <div>
      <label htmlFor={id} className="text-heading text-fg font-bold">
        {t("before.address.label")}
      </label>
      {address ? (
        <div className="bg-surface-2 mt-2 flex items-center justify-between gap-3 rounded-md p-4">
          <p className="text-body text-fg min-w-0">{address.roadAddress}</p>
          <button
            type="button"
            onClick={() => onSelect(null)}
            className="text-label text-lime min-h-11 shrink-0 font-semibold"
          >
            {t("before.address.change")}
          </button>
        </div>
      ) : (
        <>
          <input
            id={id}
            value={keyword}
            onChange={(event) => setKeyword(event.target.value)}
            autoComplete="off"
            placeholder={t("before.address.placeholder")}
            aria-invalid={addressError ? true : undefined}
            className={cn(INPUT_CLASS, "mt-2", addressError && "border-fg")}
          />
          <FieldError reason={addressError} />
          {search.isError && (
            <p role="alert" className="text-label text-fg mt-1.5">
              {t("error.EXTERNAL_API_FAILED")}
            </p>
          )}
          {search.data && debounced.trim().length >= 2 && (
            <ul className="mt-2 flex flex-col gap-2">
              {search.data.items.length === 0 && (
                <li className="text-label text-fg-muted">{t("before.address.empty")}</li>
              )}
              {search.data.items.map((item) => (
                <li key={`${item.pnu}-${item.roadAddress}`}>
                  <button
                    type="button"
                    onClick={() => onSelect(item)}
                    className="bg-surface flex min-h-11 w-full flex-col gap-0.5 rounded-md p-3 text-left"
                  >
                    <span className="text-label text-fg font-semibold">{item.roadAddress}</span>
                    <span className="text-caption text-fg-muted">{item.jibunAddress}</span>
                  </button>
                </li>
              ))}
            </ul>
          )}
        </>
      )}
      <div className="mt-3 grid grid-cols-2 gap-3">
        <input
          aria-label={t("before.address.dong")}
          value={dong}
          onChange={(event) => onDong(event.target.value)}
          autoComplete="off"
          placeholder={t("before.address.dong")}
          className={INPUT_CLASS}
        />
        <div>
          <input
            aria-label={t("before.address.ho")}
            value={ho}
            onChange={(event) => onHo(event.target.value)}
            autoComplete="off"
            inputMode={hoInputMode}
            placeholder={t("before.address.ho")}
            aria-invalid={hoError ? true : undefined}
            className={cn(INPUT_CLASS, hoError && "border-fg")}
          />
          <FieldError reason={hoError} />
        </div>
      </div>
    </div>
  );
}
