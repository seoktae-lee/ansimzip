import assert from "node:assert/strict";
import { test } from "node:test";
import { readFileSync } from "node:fs";
import ts from "typescript";
import * as identity from "../src/features/tasks/identityModel.ts";
import * as returning from "../src/features/tasks/ownerReturnSession.ts";

const source = readFileSync(
    new URL("../src/features/tasks/useOwnerNameCheck.ts", import.meta.url),
    "utf8",
);
const code = ts.transpileModule(source, {
    compilerOptions: { module: ts.ModuleKind.CommonJS, target: ts.ScriptTarget.ES2022 },
}).outputText;
const tick = () => new Promise(setImmediate);
function fixture() {
    const state = [],
        refs = [],
        effects = [],
        listeners = new Map();
    let index = 0,
        refIndex = 0,
        cache = { id: 1 },
        server = { id: 1 },
        posts = 0,
        sessions = 0;
    let load = async () => server;
    const events = {
        addEventListener: (type, callback) => listeners.set(type, callback),
        removeEventListener: (type) => listeners.delete(type),
        visibilityState: "visible",
    };
    const matched = { ownerNameMatch: "MATCHED", registryCheckId: 7, issuedAt: null };
    const client = {
        getQueryData: () => cache,
        setQueryData: (_key, value) => {
            cache = value;
        },
    };
    const login = { open() {} };
    const modules = {
        react: {
            useState: (initial) => {
                const i = index++;
                if (!(i in state)) state[i] = initial;
                return [
                    state[i],
                    (value) => {
                        state[i] = value;
                    },
                ];
            },
            useRef: (initial) => {
                const i = refIndex++;
                return refs[i] ?? (refs[i] = { current: initial });
            },
            useEffect: (effect) => effects.push(effect),
        },
        "@tanstack/react-query": { useQueryClient: () => client },
        "@/lib/api": {
            api: async () => {
                sessions++;
                return load();
            },
            isApiError: () => false,
        },
        "@/lib/api/auth": { meQueryKey: ["me"], useMe: () => ({ data: cache }) },
        "@/lib/api/registry": {
            postOwnerMatch: async () => {
                posts++;
                return matched;
            },
        },
        "@/lib/loginSheet": { useLoginSheet: () => login },
        "./identityModel": identity,
        "./ownerReturnSession": returning,
    };
    const exports = {};
    new Function("require", "exports", "window", "document", code)(
        (name) => {
            assert.ok(name in modules, name);
            return modules[name];
        },
        exports,
        events,
        events,
    );
    const render = () => {
        index = 0;
        refIndex = 0;
        return exports.useOwnerNameCheck(false);
    };
    let hook = render();
    const cleanup = effects.shift()();
    return {
        render,
        cleanup,
        matched,
        event: (type, value) => listeners.get(type)?.(value),
        changeServer: (value) => {
            server = value;
        },
        setLoad: (value) => {
            load = value;
        },
        sessions: () => sessions,
        posts: () => posts,
        match: async () => {
            hook = render();
            hook.changeName("test owner");
            hook = render();
            await hook.submit({ preventDefault() {} });
            return render();
        },
    };
}

test("실제 이름 훅: 같은 계정 복귀는 결과 객체/원본확인을 유지하고 이름 POST 없이 세션만 확인", async () => {
    const f = fixture();
    try {
        let h = await f.match();
        const confirmedResult = h.result;
        assert.equal(confirmedResult, f.matched);
        f.event("focus");
        h = f.render();
        assert.equal(h.blocked, true);
        assert.equal(h.canComplete(), false);
        assert.equal(h.result, confirmedResult);
        await tick();
        h = f.render();
        assert.equal(h.canComplete(), true);
        assert.equal(h.result, confirmedResult);
        assert.equal(confirmedResult === h.result, true); // #178 sameHouse 참조 유지
        assert.equal(h.name, "test owner");
        assert.equal(f.posts(), 1);
        assert.equal(f.sessions(), 3); // 대조 전후2 + 복귀1
        f.event("pageshow", { persisted: false });
        assert.equal(f.sessions(), 3);
        f.event("visibilitychange");
        await tick();
        f.event("pageshow", { persisted: true });
        await tick();
        assert.equal(f.render().result, confirmedResult);
        assert.equal(f.posts(), 1);
    } finally {
        f.cleanup();
    }
});

test("실제 이름 훅: 복귀 세션 실패는 이전 결과를 보존하되 완료차단, 수동 세션 재확인만으로 복구", async () => {
    const f = fixture();
    try {
        let h = await f.match();
        const result = h.result;
        f.setLoad(async () => {
            throw Error("offline");
        });
        f.event("focus");
        await tick();
        h = f.render();
        assert.equal(h.sessionState, "failed");
        assert.equal(h.canComplete(), false);
        assert.equal(h.result, result);
        assert.equal(h.name, "test owner");
        f.setLoad(async () => ({ id: 1 }));
        h.recheckSession();
        await tick();
        h = f.render();
        assert.equal(h.canComplete(), true);
        assert.equal(h.result, result);
        assert.equal(f.posts(), 1);
    } finally {
        f.cleanup();
    }
});

for (const account of [{ id: 2 }, null]) {
    test(`실제 이름 훅: 계정변경/로그아웃(${account?.id ?? "guest"}) 복귀는 이름과 결과 폐기`, async () => {
        const f = fixture();
        try {
            await f.match();
            f.changeServer(account);
            f.event("focus");
            await tick();
            const h = f.render();
            assert.equal(h.result, null);
            assert.equal(h.name, "");
            assert.equal(h.canComplete(), false);
            assert.equal(f.posts(), 1);
        } finally {
            f.cleanup();
        }
    });
}
