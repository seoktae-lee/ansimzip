import { useEffect, useState } from "react";
import { useTranslation } from "react-i18next";
import { useNavigate } from "react-router";
import { BottomCTA } from "@/components/app/BottomCTA";
import { FieldError } from "@/components/app/FieldError";
import { LinkCard } from "@/components/app/LinkCard";
import { PdfUploadBox } from "@/components/app/PdfUploadBox";
import { RegistryNotice } from "@/components/app/RegistryNotice";
import { StepHeader } from "@/components/app/StepHeader";
import { useAddressSearch } from "@/lib/api/addresses";
import { cn } from "@/lib/utils";
import type { AddressItem } from "@/types/api";
import { getBeforePosition } from "./beforeTimelineModel";

const TIMELINE_PATH = "/timeline?phase=BEFORE";
const INPUT_CLASS =
  "bg-surface-2 text-fg placeholder:text-fg-dim focus:border-lime h-12 w-full rounded-md border border-transparent px-4 text-base outline-none";

/**
 * 계약 전 1번 등기부 입력 (API.md 8-7, 시안 p14). POST /registry-checks 가 생기기 전이라
 * 파일과 이름을 서버로 보내지 않고, 분석이 아직 안 된다는 것을 화면에 그대로 알린다.
 */
export default function RegistryBeforeContractPage() {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const [file, setFile] = useState<File | null>(null);
  const [landlordName, setLandlordName] = useState("");
  const [address, setAddress] = useState<AddressItem | null>(null);
  const [dong, setDong] = useState("");
  const [ho, setHo] = useState("");
  const [showErrors, setShowErrors] = useState(false);
  const [isChecked, setIsChecked] = useState(false);

  const isFileMissing = showErrors && !file;
  const isNameMissing = showErrors && !landlordName.trim();
  const position = getBeforePosition("REGISTRY_BEFORE_CONTRACT");
  const toDefaulter = () => navigate("/tasks/DEFAULTER_LIST");

  function analyze() {
    if (!file || !landlordName.trim()) {
      setShowErrors(true);
      return;
    }
    setIsChecked(true);
  }

  if (isChecked) {
    return (
      <>
        <StepHeader position={position} onBack={() => setIsChecked(false)} />
        <div className="flex flex-col gap-3 px-6 pb-6">
          <h1 className="font-display text-title text-fg">{t("before.registry.readyTitle")}</h1>
          <p className="text-body text-fg-muted">{t("before.registry.readyDesc")}</p>
          <RegistryNotice />
          <LinkCard linkKey="iros" />
        </div>
        <BottomCTA
          primary={{ label: t("before.registry.toDefaulter"), onClick: toDefaulter }}
          secondary={{ label: t("before.toTimeline"), onClick: () => navigate(TIMELINE_PATH) }}
        />
      </>
    );
  }

  return (
    <>
      <StepHeader position={position} onBack={() => navigate(TIMELINE_PATH)} />
      <div className="flex flex-col gap-6 px-6 pb-6">
        <div>
          <h1 className="font-display text-title text-fg">{t("before.registry.title")}</h1>
          <p className="text-body text-fg-muted mt-2">{t("before.registry.desc")}</p>
        </div>

        <div>
          <PdfUploadBox file={file} onChange={setFile} />
          {isFileMissing && (
            <p role="alert" className="text-label text-fg mt-1.5">
              {t("before.registry.fileRequired")}
            </p>
          )}
        </div>

        <div>
          <label htmlFor="landlord-name" className="text-heading text-fg font-bold">
            {t("before.registry.nameLabel")}
          </label>
          <input
            id="landlord-name"
            value={landlordName}
            onChange={(event) => setLandlordName(event.target.value)}
            maxLength={100}
            autoComplete="off"
            placeholder={t("before.registry.namePlaceholder")}
            aria-invalid={isNameMissing || undefined}
            className={cn(INPUT_CLASS, "mt-2", isNameMissing && "border-fg")}
          />
          <FieldError reason={isNameMissing ? "REQUIRED" : undefined} />
          <p className="text-caption text-fg-muted mt-1.5">{t("before.registry.nameHint")}</p>
        </div>

        <AddressField
          address={address}
          onSelect={setAddress}
          dong={dong}
          onDong={setDong}
          ho={ho}
          onHo={setHo}
        />
      </div>

      <BottomCTA
        primary={{ label: t("before.registry.analyze"), onClick: analyze }}
        note={t("before.registry.preparingNote")}
      />
    </>
  );
}

type AddressFieldProps = {
  address: AddressItem | null;
  onSelect: (address: AddressItem | null) => void;
  dong: string;
  onDong: (value: string) => void;
  ho: string;
  onHo: (value: string) => void;
};

function AddressField({ address, onSelect, dong, onDong, ho, onHo }: AddressFieldProps) {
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
      <label htmlFor="registry-address" className="text-heading text-fg font-bold">
        {t("before.registry.addressLabel")}
      </label>
      {address ? (
        <div className="bg-surface-2 mt-2 flex items-center justify-between gap-3 rounded-md p-4">
          <p className="text-body text-fg min-w-0">{address.roadAddress}</p>
          <button
            type="button"
            onClick={() => onSelect(null)}
            className="text-label text-lime min-h-11 shrink-0 font-semibold"
          >
            {t("before.registry.addressChange")}
          </button>
        </div>
      ) : (
        <>
          <input
            id="registry-address"
            value={keyword}
            onChange={(event) => setKeyword(event.target.value)}
            autoComplete="off"
            placeholder={t("before.registry.addressPlaceholder")}
            className={cn(INPUT_CLASS, "mt-2")}
          />
          {search.isError && (
            <p role="alert" className="text-label text-fg mt-1.5">
              {t("error.EXTERNAL_API_FAILED")}
            </p>
          )}
          {search.data && debounced.trim().length >= 2 && (
            <ul className="mt-2 flex flex-col gap-2">
              {search.data.items.length === 0 && (
                <li className="text-label text-fg-muted">{t("before.registry.addressEmpty")}</li>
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
          aria-label={t("before.registry.dong")}
          value={dong}
          onChange={(event) => onDong(event.target.value)}
          autoComplete="off"
          placeholder={t("before.registry.dong")}
          className={INPUT_CLASS}
        />
        <input
          aria-label={t("before.registry.ho")}
          value={ho}
          onChange={(event) => onHo(event.target.value)}
          autoComplete="off"
          placeholder={t("before.registry.ho")}
          className={INPUT_CLASS}
        />
      </div>
    </div>
  );
}
