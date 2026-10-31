import assert from "node:assert/strict";
import { test } from "node:test";
import { prepareLedgerDraft, addressKey } from "../src/features/tasks/ledgerModel.ts";
const address = {
    roadAddress: "예시로 1",
    jibunAddress: "예시동 1-1",
    zipCode: "00000",
    buildingName: null,
    admCd: "1123011000",
    sigunguCd: "11230",
    bjdongCd: "11000",
    isMountain: false,
    mainNo: "1",
    subNo: "1",
    pnu: null,
    lawdCd: "11230",
    isMultiUnitHousing: true,
};
const empty = { dong: "", ho: "", use: "", area: "" };

test("비어 있는 계약서 값은 0이나 추정값 대신 null로 전달하고 주소 코드를 보존한다", () => {
    const result = prepareLedgerDraft(address, empty);
    assert.equal(result.ok, true);
    assert.equal(result.draft.exclusiveAreaM2, null);
    assert.equal(result.draft.dong, null);
    assert.equal(result.draft.ho, null);
    assert.equal(result.draft.use, null);
    assert.deepEqual(result.draft.address, address);
    assert.notEqual(result.draft.address, address);
});

test("면적 소수 정밀도와 사용자가 적은 동·호를 보존하며 주소는 다시 만들지 않는다", () => {
    const result = prepareLedgerDraft(address, {
        dong: " 가동 ",
        ho: " 301호 ",
        use: " 주택 ",
        area: "29.80",
    });
    assert.equal(result.ok, true);
    assert.equal(result.draft.exclusiveAreaM2, "29.80");
    assert.equal(result.draft.dong, "가동");
    assert.equal(result.draft.ho, "301호");
    assert.equal(result.draft.address.pnu, null);
    assert.equal(address.mainNo, "1");
});

test("음수·0·쉼표·지수·단위가 섞인 면적을 조용히 다른 면적으로 바꾸지 않는다", () => {
    for (const area of ["-1", "0", "0.00", "29,8", "1e3", "29.8㎡", "Infinity"]) {
        assert.equal(prepareLedgerDraft(address, { ...empty, area }).ok, false, area);
    }
});

test("PNU가 같거나 없어도 다른 도로명 주소를 같은 선택으로 취급하지 않는다", () => {
    assert.notEqual(addressKey(address), addressKey({ ...address, roadAddress: "예시로 2" }));
    assert.equal(addressKey(address), addressKey({ ...address }));
});
