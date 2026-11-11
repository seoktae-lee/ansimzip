import assert from "node:assert/strict";
import { test } from "node:test";
import { createInstance } from "i18next";
import ko from "../src/i18n/locales/ko.ts";
import en from "../src/i18n/locales/en.ts";
import zh from "../src/i18n/locales/zh.ts";
import vi from "../src/i18n/locales/vi.ts";
import { missingClauseRequest } from "../src/features/tasks/clauseModel.ts";

const languages = { en, zh, vi };
// before/defaulter 상세는 동규형 담당. 공통 메뉴/할 일 제목은 이번 범위에 포함한다.
// 동규 담당 화면 7묶음은 locales/contractFlow/{en,zh,vi}.ts 에 따로 있고 contract-flow-i18n.test.mjs 가 검사한다(#205)
const excluded = new Set([
    "onboarding",
    "before",
    "landlordTax",
    "defaulter",
    "me",
    "withdraw",
    "after",
]);
function flatten(value, prefix = "") {
    return Object.fromEntries(
        Object.entries(value).flatMap(([key, v]) => {
            const path = prefix ? `${prefix}.${key}` : key;
            return typeof v === "string" ? [[path, v]] : Object.entries(flatten(v, path));
        }),
    );
}
const source = Object.fromEntries(
    Object.entries(flatten(ko)).filter(([key]) => !excluded.has(key.split(".")[0])),
);
const variables = (value) => [...value.matchAll(/{{\s*([^{}]+?)\s*}}/g)].map((m) => m[1]).sort();

for (const [language, resource] of Object.entries(languages)) {
    test(`${language}: 담당/공통 범위 키 누락·빈값·임의 키·보간변수 유실 없음`, () => {
        const values = flatten(resource);
        assert.deepEqual(Object.keys(values).sort(), Object.keys(source).sort());
        for (const [key, original] of Object.entries(source)) {
            assert.ok(values[key].trim(), key);
            assert.deepEqual(variables(values[key]), variables(original), key);
            assert.equal(/[가-힣]/.test(values[key]), key === "identity.question", key);
        }
        assert.equal(values["identity.question"], ko.identity.question);
    });
    test(`${language}: 실제 i18next 보간과 범위 밖 한국어 fallback`, async () => {
        const instance = createInstance();
        await instance.init({
            lng: language,
            fallbackLng: "ko",
            resources: { ko: { translation: ko }, [language]: { translation: resource } },
            interpolation: { escapeValue: false },
        });
        const title = instance.t("timeline.nextTask", {
            order: 2,
            title: instance.t("task.PROXY_CHECK.title"),
        });
        assert.ok(title.includes("2"));
        assert.ok(title.includes(resource.task.PROXY_CHECK.title));
        assert.ok(!title.includes("{{"));
        assert.equal(instance.t("before.registry.title"), ko.before.registry.title);
        assert.equal(instance.t("identity.question"), ko.identity.question);
    });
}

test("특약 요청 문구는 언어와 관계없이 한국어 원문을 그대로 유지한다", () => {
    const originalText = "임대인은 임차인의 전입신고 다음날까지 근저당권을 설정하지 않는다.";
    const result = missingClauseRequest(
        [{ clauseCode: "A", originalText, source: "표준계약서", order: 1 }],
        { A: "MISSING" },
    );
    assert.ok(result.startsWith("안녕하세요."));
    assert.ok(result.endsWith(originalText));
});
