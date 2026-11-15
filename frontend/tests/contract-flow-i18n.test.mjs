import assert from "node:assert/strict";
import { test } from "node:test";
import { createInstance } from "i18next";
import ko from "../src/i18n/locales/ko.ts";
import en from "../src/i18n/locales/en.ts";
import zh from "../src/i18n/locales/zh.ts";
import vi from "../src/i18n/locales/vi.ts";
import enFlow from "../src/i18n/locales/contractFlow/en.ts";
import zhFlow from "../src/i18n/locales/contractFlow/zh.ts";
import viFlow from "../src/i18n/locales/contractFlow/vi.ts";

// 계약 전 · 후 · 내 정보 · 온보딩 화면. 이 파일들이 맡는 최상위 키
const NAMESPACES = [
    "onboarding",
    "before",
    "rentConversion",
    "landlordTax",
    "defaulter",
    "me",
    "withdraw",
    "after",
    "easy",
];
const languages = {
    en: [en, enFlow],
    zh: [zh, zhFlow],
    vi: [vi, viFlow],
};

function flatten(value, prefix = "") {
    return Object.fromEntries(
        Object.entries(value).flatMap(([key, v]) => {
            const path = prefix ? `${prefix}.${key}` : key;
            return typeof v === "string" ? [[path, v]] : Object.entries(flatten(v, path));
        }),
    );
}
const source = flatten(Object.fromEntries(NAMESPACES.map((name) => [name, ko[name]])));
const variables = (value) => [...value.matchAll(/{{\s*([^{}]+?)\s*}}/g)].map((m) => m[1]).sort();
const tags = (value) => [...value.matchAll(/<\/?([a-z]+)>/g)].map((m) => m[0]).sort();

for (const [language, [base, flow]] of Object.entries(languages)) {
    test(`${language}: 계약 전 · 후 화면 키를 빠짐없이, 한국어 없이 옮겼다`, () => {
        assert.deepEqual(Object.keys(flow).sort(), [...NAMESPACES].sort());
        const values = flatten(flow);
        assert.deepEqual(Object.keys(values).sort(), Object.keys(source).sort());
        for (const [key, original] of Object.entries(source)) {
            assert.ok(values[key].trim(), key);
            // {{date}} 같은 자리 표시와 <em> 강조가 빠지면 화면에 값이 안 나온다
            assert.deepEqual(variables(values[key]), variables(original), key);
            assert.deepEqual(tags(values[key]), tags(original), key);
            assert.equal(/[가-힣]/.test(values[key]), false, key);
        }
    });

    test(`${language}: 공통 번역 파일과 최상위 키가 겹치지 않는다`, () => {
        // index.ts 가 두 파일을 펼쳐 합치므로, 겹치면 한쪽이 통째로 사라진다
        for (const name of Object.keys(flow)) assert.equal(name in base, false, name);
    });

    test(`${language}: 합친 리소스로 실제 i18next 보간이 된다`, async () => {
        const instance = createInstance();
        await instance.init({
            lng: language,
            fallbackLng: "ko",
            resources: {
                ko: { translation: ko },
                [language]: { translation: { ...base, ...flow } },
            },
            interpolation: { escapeValue: false },
        });
        const text = instance.t("after.registry.result.stale", { date: "11.28" });
        assert.ok(text.includes("11.28"));
        assert.equal(/[가-힣]/.test(text), false);
    });
}
