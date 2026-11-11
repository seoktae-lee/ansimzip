import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { test } from "node:test";
import { cn } from "../src/lib/utils.ts";

test("CSS에 정의한 모든 글자 크기는 색상과 양쪽 순서로 공존한다", () => {
    const css = readFileSync(new URL("../src/index.css", import.meta.url), "utf8");
    const sizes = [...css.matchAll(/--text-([a-z0-9]+(?:-[a-z0-9]+)*):/g)].map(
        (match) => `text-${match[1]}`,
    );
    assert.ok(sizes.length > 0);
    for (const size of sizes) {
        for (const color of ["text-fg", "text-fg-muted", "text-fg-dim", "text-lime", "text-ink"]) {
            assert.equal(cn(size, color), `${size} ${color}`);
            assert.equal(cn(color, size), `${color} ${size}`);
        }
    }
});

test("글자 크기는 기본 Tailwind 크기와도 마지막 지정이 우선이다", () => {
    assert.equal(cn("text-caption", "text-body"), "text-body");
    assert.equal(cn("text-sm", "text-label"), "text-label");
    assert.equal(cn("text-heading", "text-lg"), "text-lg");
});

test("색상을 덮어써도 글자 크기는 유지한다", () => {
    assert.equal(cn("text-caption text-fg-muted", "text-lime"), "text-caption text-lime");
    assert.equal(cn("text-fg text-label", "text-ink"), "text-label text-ink");
    assert.equal(cn("text-caption text-fg", "text-body"), "text-fg text-body");
});

test("반응형·상태별 크기와 색상은 같은 변형 안에서만 덮어쓴다", () => {
    assert.equal(
        cn("text-caption md:text-label hover:text-fg-muted", "md:text-body hover:text-lime"),
        "text-caption md:text-body hover:text-lime",
    );
    assert.equal(cn("hover:text-caption", "hover:text-fg"), "hover:text-caption hover:text-fg");
    assert.equal(cn("text-caption/6 text-fg"), "text-caption/6 text-fg");
});

test("조건부·배열 입력과 기존 간격 충돌 처리를 유지한다", () => {
    assert.equal(
        cn(
            "text-caption px-2",
            false,
            [null, "text-fg"],
            { "text-lime": true, "text-coral": false },
            "px-4",
        ),
        "text-caption text-lime px-4",
    );
});
