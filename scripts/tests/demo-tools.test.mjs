import assert from "node:assert/strict";
import { createHmac } from "node:crypto";
import test from "node:test";
import { seedDemo } from "../seed-demo.mjs";
import { verifyDemo } from "../verify-demo-flow.mjs";

test("SQL 오류는 시드 성공으로 보고하지 않는다", () => {
    const messages = [];
    assert.throws(
        () =>
            seedDemo({
                env: { DEMO_DB_CONTAINER: "isolated" },
                spawn: () => ({ status: 3 }),
                log: (message) => messages.push(message),
            }),
        /시드 실패/,
    );
    assert.ok(!messages.some((message) => message.includes("완료")));
});

test("명시한 PostgreSQL 접속은 자동 감지 Docker보다 우선한다", () => {
    const calls = [];
    seedDemo({
        env: {
            PGHOST: "127.0.0.1",
            PGPORT: "15469",
            PGDATABASE: "ansimzip_demo",
        },
        spawn: (...args) => {
            calls.push(args);
            return { status: 0 };
        },
        log: () => {},
    });
    assert.equal(calls.length, 1);
    assert.equal(calls[0][0], "psql");
    assert.ok(calls[0][1].includes("15469"));
    assert.ok(calls[0][1].includes("ansimzip_demo"));
    assert.ok(calls[0][1].includes("ON_ERROR_STOP=1"));
    assert.ok(calls[0][1].includes("-X"));
});

test("컨테이너·DB·사용자 지정과 HMAC 키가 반영되고 키는 출력되지 않는다", () => {
    const messages = [];
    let call;
    const secret = "test-only-custom-key";
    seedDemo({
        env: {
            DEMO_DB_CONTAINER: "isolated",
            PGDATABASE: "isolated_demo",
            PGUSER: "qa",
            NAME_HASH_SECRET: secret,
        },
        spawn: (...args) => {
            call = args;
            return { status: 0 };
        },
        log: (value) => messages.push(value),
    });
    assert.deepEqual(call[1].slice(0, 4), ["exec", "-i", "isolated", "psql"]);
    assert.ok(call[1].includes("isolated_demo"));
    assert.ok(call[1].includes("qa"));
    assert.ok(
        call[1].includes(
            `demo_owner_hash=${createHmac("sha256", secret).update("홍길동").digest("hex")}`,
        ),
    );
    assert.ok(!JSON.stringify(messages).includes(secret));
});

test("헬스 HTTP 오류 또는 DB 연결 실패를 성공으로 처리하지 않는다", async () => {
    await assert.rejects(
        verifyDemo({
            fetchImpl: async () => new Response("", { status: 503 }),
            log: () => {},
        }),
        /HTTP 200/,
    );
    await assert.rejects(
        verifyDemo({
            fetchImpl: async () =>
                Response.json({ status: "UP", database: "unreachable" }),
            log: () => {},
        }),
        /DB 연결 실패/,
    );
});

function untilContract({ wrongContract = false, missingCookie = false } = {}) {
    const calls = [];
    const fetchImpl = async (url, init) => {
        const route = new URL(url).pathname;
        calls.push({ route, body: init.body && JSON.parse(init.body) });
        switch (route) {
            case "/api/v1/health":
                return Response.json({
                    status: "UP",
                    database: "connected",
                    migration: "applied",
                    time: "2026-11-07T10:00:00+09:00",
                });
            case "/api/v1/demo/clock":
                return Response.json({ now: JSON.parse(init.body).now });
            case "/api/v1/auth/dev-login":
                return new Response(null, {
                    status: 204,
                    headers: missingCookie
                        ? {}
                        : {
                              "Set-Cookie":
                                  "SESSION=test-only-cookie; HttpOnly",
                          },
                });
            case "/api/v1/me":
                return Response.json({
                    id: 1,
                    nickname: "민준",
                    isForeigner: false,
                    language: "ko",
                });
            case "/api/v1/contracts/current":
                return Response.json(wrongContract ? { deposit: 1 } : {});
            case "/api/v1/auth/logout":
                return new Response(null, { status: 204 });
            default:
                throw new Error(`예상하지 않은 요청 ${route}`);
        }
    };
    return { calls, fetchImpl };
}

test("틀린 계약은 실패하며 이미 바꾼 시계와 세션은 정리한다", async () => {
    const fixture = untilContract({ wrongContract: true });
    const messages = [];
    await assert.rejects(
        verifyDemo({
            fetchImpl: fixture.fetchImpl,
            log: (value) => messages.push(value),
        }),
    );
    assert.equal(
        fixture.calls.filter((call) => call.route.endsWith("/clock")).length,
        2,
    );
    assert.equal(fixture.calls.at(-1).route, "/api/v1/auth/logout");
    assert.ok(!JSON.stringify(messages).includes("test-only-cookie"));
    assert.ok(!messages.some((message) => message.includes("API 검증 통과")));
});

test("쿠키 없는 로그인은 성공으로 표시하지 않고 시계를 복원한다", async () => {
    const fixture = untilContract({ missingCookie: true });
    await assert.rejects(
        verifyDemo({ fetchImpl: fixture.fetchImpl, log: () => {} }),
        /세션 쿠키 없음/,
    );
    assert.equal(
        fixture.calls.filter((call) => call.route.endsWith("/clock")).length,
        2,
    );
    assert.ok(!fixture.calls.some((call) => call.route.endsWith("/me")));
});
