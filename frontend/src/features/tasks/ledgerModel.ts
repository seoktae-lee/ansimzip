import type { AddressItem, FieldErrorReason } from "@/types/api";

export type LedgerFields = { dong: string; ho: string; use: string; area: string };
/** 입력 중인 화면용 값이다. 계약 저장 API에 임의 필드를 추가하지 않는다. */
export type ContractLedgerDraft = {
  address: AddressItem;
  dong: string | null;
  ho: string | null;
  use: string | null;
  exclusiveAreaM2: string | null;
};

export function addressKey(address: AddressItem): string {
  return JSON.stringify([address.admCd, address.roadAddress, address.jibunAddress]);
}

export function prepareLedgerDraft(
  address: AddressItem,
  fields: LedgerFields,
): { ok: true; draft: ContractLedgerDraft } | { ok: false; reason: FieldErrorReason } {
  const area = fields.area.trim();
  if (area) {
    if (/^-\d+(\.\d+)?$/.test(area) || Number(area) === 0)
      return { ok: false, reason: "OUT_OF_RANGE" };
    if (!/^\d+(\.\d+)?$/.test(area)) return { ok: false, reason: "INVALID_FORMAT" };
    if (!Number.isFinite(Number(area))) return { ok: false, reason: "OUT_OF_RANGE" };
  }
  return {
    ok: true,
    draft: {
      address: { ...address },
      dong: fields.dong.trim() || null,
      ho: fields.ho.trim() || null,
      use: fields.use.trim() || null,
      exclusiveAreaM2: area || null,
    },
  };
}
