import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import { test } from "node:test";
import ts from "typescript";

// Vite 별칭과 환경변수만 해석하고 실제 API 함수·파서·fetch 경계를 함께 검사한다.
const moduleUrl = (source) =>
    `data:text/javascript;base64,${Buffer.from(
        ts.transpileModule(source, {
            compilerOptions: { module: ts.ModuleKind.ESNext, target: ts.ScriptTarget.ES2023 },
        }).outputText,
    ).toString("base64")}`;
const apiUrl = moduleUrl(
    (await readFile(new URL("../src/lib/api.ts", import.meta.url), "utf8")).replace(
        "import.meta.env.VITE_API_BASE",
        "undefined",
    ),
);
const modelUrl = moduleUrl(
    await readFile(new URL("../src/features/tasks/clauseAiModel.ts", import.meta.url), "utf8"),
);
const requestUrl = moduleUrl(
    (await readFile(new URL("../src/lib/api/clauseChecks.ts", import.meta.url), "utf8"))
        .replace('"@/lib/api"', JSON.stringify(apiUrl))
        .replace('"@/features/tasks/clauseAiModel"', JSON.stringify(modelUrl)),
);
const { checkClauses, ClauseCheckError } = await import(requestUrl);
const clauses = ["A", "B", "C"].map((clauseCode) => ({ clauseCode }));
const accepted = { jobId: "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa", status: "PENDING" };
const done = {
    type: "CLAUSE_CHECK",
    status: "DONE",
    result: {
        items: clauses.map(({ clauseCode }) => ({ clauseCode, status: "INCLUDED" })),
        requestMessage: "",
    },
};
const flush = async () => {
    for (let i = 0; i < 30; i++) await Promise.resolve();
};
const stall = (signal) =>
    new Promise((_, reject) => {
        const abort = () => reject(new DOMException("Aborted", "AbortError"));
        if (signal.aborted) abort();
        else signal.addEventListener("abort", abort, { once: true });
    });

for (const stage of ["POST", "GET", "body"]) {
    test(`${stage} 응답이 멈춰도 요청 시작 30초에 끝나며 자동 재전송 없이 수동 재시도한다`, async (t) => {
        t.mock.timers.enable({ apis: ["setTimeout", "Date"] });
        let blocked = true;
        const calls = [];
        t.mock.method(globalThis, "fetch", async (url, options) => {
            calls.push(options.method ?? "GET");
            const post = options.method === "POST";
            if (blocked && ((stage === "POST" && post) || (stage === "GET" && !post)))
                return stall(options.signal);
            if (blocked && stage === "body" && !post)
                return {
                    ok: true,
                    status: 200,
                    text: () => stall(options.signal),
                    json: () => stall(options.signal),
                };
            return Response.json(post ? accepted : done);
        });
        const outer = new AbortController();
        let result;
        const request = checkClauses("가린 예시", clauses, outer.signal).then(
            (value) => {
                result = value;
            },
            (error) => {
                result = error;
            },
        );
        await flush();
        t.mock.timers.tick(29_999);
        await flush();
        assert.equal(result, undefined);
        t.mock.timers.tick(1);
        await flush();
        const timedOut = result instanceof ClauseCheckError && result.kind === "timeout";
        // 수정 전 실패도 열린 promise를 남기지 않고 정리한다.
        if (!timedOut) {
            outer.abort();
            await flush();
        }
        await request;
        assert.equal(timedOut, true, `${stage} 요청이 30초 안에 timeout으로 끝나야 한다`);
        assert.equal(calls.filter((x) => x === "POST").length, 1);
        blocked = false;
        assert.deepEqual(await checkClauses("가린 예시", clauses, new AbortController().signal), {
            A: "INCLUDED",
            B: "INCLUDED",
            C: "INCLUDED",
        });
        assert.equal(calls.filter((x) => x === "POST").length, 2);
    });
}

test("사용자 이탈 취소는 timeout으로 바꾸지 않고 재전송하지 않는다", async (t) => {
    t.mock.timers.enable({ apis: ["setTimeout", "Date"] });
    let count = 0;
    t.mock.method(globalThis, "fetch", (_, options) => {
        count++;
        return stall(options.signal);
    });
    const outer = new AbortController();
    const request = checkClauses("예시", clauses, outer.signal);
    const rejection = assert.rejects(request, (error) => error.name === "AbortError");
    outer.abort();
    await rejection;
    t.mock.timers.tick(60_000);
    await flush();
    assert.equal(count, 1);
});

test("정상 폴링은 POST 한 번으로 완료하며 완료 뒤 타이머가 남지 않는다", async (t) => {
    t.mock.timers.enable({ apis: ["setTimeout", "Date"] });
    let count = 0,
        activeSignal;
    t.mock.method(globalThis, "fetch", async (_, options) => {
        count++;
        activeSignal = options.signal;
        return Response.json(
            count === 1
                ? accepted
                : count === 2
                  ? { type: "CLAUSE_CHECK", status: "RUNNING" }
                  : done,
        );
    });
    const outer = new AbortController();
    const request = checkClauses("예시", clauses, outer.signal);
    await flush();
    t.mock.timers.tick(700);
    await flush();
    assert.deepEqual(await request, { A: "INCLUDED", B: "INCLUDED", C: "INCLUDED" });
    t.mock.timers.tick(60_000);
    assert.equal(activeSignal.aborted, false);
    outer.abort();
    assert.equal(activeSignal.aborted, false);
    assert.equal(count, 3);
});

test("접수에 20초가 걸려도 폴링에 새 30초를 주지 않는다", async (t) => {
    t.mock.timers.enable({ apis: ["setTimeout", "Date"] });
    t.mock.method(globalThis, "fetch", async (_, options) => {
        if (options.method === "POST") {
            await new Promise((resolve) => setTimeout(resolve, 20_000));
            return Response.json(accepted);
        }
        return stall(options.signal);
    });
    const request = checkClauses("예시", clauses, new AbortController().signal);
    const rejection = assert.rejects(request, (error) => error.kind === "timeout");
    t.mock.timers.tick(20_000);
    await flush();
    t.mock.timers.tick(10_000);
    await rejection;
});

test("이미 취소된 요청은 POST도 보내지 않는다", async (t) => {
    const fetch = t.mock.method(globalThis, "fetch", () => {
        throw new Error("unexpected fetch");
    });
    const outer = new AbortController();
    outer.abort();
    await assert.rejects(
        checkClauses("예시", clauses, outer.signal),
        (error) => error.name === "AbortError",
    );
    assert.equal(fetch.mock.callCount(), 0);
});

test("횟수 제한 오류는 자동 재전송 없이 기존 rate 안내를 유지한다", async (t) => {
    const fetch = t.mock.method(globalThis, "fetch", async () =>
        Response.json({ code: "RATE_LIMITED" }, { status: 429 }),
    );
    await assert.rejects(
        checkClauses("예시", clauses, new AbortController().signal),
        (error) => error.kind === "rate",
    );
    assert.equal(fetch.mock.callCount(), 1);
});

test("서비스 전체 하루 상한(AI_QUOTA_EXCEEDED)도 자동 재전송 없이 rate 안내로 보여 준다", async (t) => {
    const fetch = t.mock.method(globalThis, "fetch", async () =>
        Response.json({ code: "AI_QUOTA_EXCEEDED" }, { status: 429 }),
    );
    await assert.rejects(
        checkClauses("예시", clauses, new AbortController().signal),
        (error) => error.kind === "rate",
    );
    assert.equal(fetch.mock.callCount(), 1);
});
