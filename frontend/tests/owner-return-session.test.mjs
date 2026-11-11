import assert from "node:assert/strict";
import { test } from "node:test";
import { createOwnerReturnSession } from "../src/features/tasks/ownerReturnSession.ts";

function fixture(load, extra = {}) {
    const states = [],
        changed = [];
    let cancelled = 0;
    const guard = createOwnerReturnSession({
        owner: 1,
        load,
        timeoutMs: 100,
        cancelPending: () => cancelled++,
        onState: (value) => states.push(value),
        onChanged: (value) => changed.push(value),
        ...extra,
    });
    return { guard, states, changed, cancelled: () => cancelled };
}
function deferred() {
    let resolve;
    const promise = new Promise((r) => {
        resolve = r;
    });
    return { promise, resolve };
}

test("복귀 중에는 잠그고 같은 계정이면 결과 폐기 없이 다시 완료 가능", async () => {
    const request = deferred();
    const f = fixture(() => request.promise);
    const pending = f.guard.refresh();
    assert.equal(f.guard.isReady(), false);
    assert.deepEqual(f.states, ["checking"]);
    request.resolve({ id: 1 });
    await pending;
    assert.equal(f.guard.isReady(), true);
    assert.deepEqual(f.changed, []);
    assert.equal(f.cancelled(), 1);
    f.guard.dispose();
});

for (const session of [{ id: 2 }, null]) {
    test(`다른 계정/로그아웃(${session?.id ?? "guest"})이면 초안 폐기 콜백, 완료 잠금`, async () => {
        const f = fixture(async () => session);
        await f.guard.refresh();
        assert.deepEqual(f.changed, [session]);
        assert.equal(f.guard.isReady(), false);
        assert.deepEqual(f.states, ["checking", "changed"]);
        f.guard.dispose();
    });
}

test("세션 실패는 결과를 폐기하지 않고 잠근 뒤 수동 재확인으로 복구", async () => {
    let fail = true;
    const f = fixture(async () => {
        if (fail) throw Error("offline");
        return { id: 1 };
    });
    await f.guard.refresh();
    assert.equal(f.guard.isReady(), false);
    assert.equal(f.states.at(-1), "failed");
    assert.deepEqual(f.changed, []);
    fail = false;
    await f.guard.refresh();
    assert.equal(f.guard.isReady(), true);
    assert.deepEqual(f.changed, []);
    f.guard.dispose();
});

test("연속 복귀에서 오래된 세션 응답은 새 확인 결과를 덮지 않는다", async () => {
    const old = deferred(),
        latest = deferred();
    let calls = 0;
    const f = fixture(() => (++calls === 1 ? old.promise : latest.promise));
    const p1 = f.guard.refresh();
    const p2 = f.guard.refresh();
    latest.resolve({ id: 1 });
    await p2;
    old.resolve({ id: 2 });
    await p1;
    assert.equal(f.guard.isReady(), true);
    assert.deepEqual(f.changed, []);
    assert.deepEqual(f.states, ["checking", "checking", "ready"]);
    f.guard.dispose();
});

test("이탈 뒤 늦은 응답은 UI나 계정 캐시를 바꾸지 않는다", async () => {
    const late = deferred();
    const f = fixture(() => late.promise);
    const pending = f.guard.refresh();
    f.guard.dispose();
    late.resolve({ id: 2 });
    await pending;
    await f.guard.refresh();
    assert.deepEqual(f.changed, []);
    assert.deepEqual(f.states, ["checking"]);
    assert.equal(f.guard.isReady(), false);
});

test("취소를 무시하는 세션 요청도 제한시간 뒤 실패로 풀리고 재확인 가능", async () => {
    let calls = 0;
    const f = fixture(() => (++calls === 1 ? new Promise(() => {}) : Promise.resolve({ id: 1 })), {
        timeoutMs: 5,
    });
    await f.guard.refresh();
    assert.equal(f.states.at(-1), "failed");
    assert.equal(f.guard.isReady(), false);
    assert.deepEqual(f.changed, []);
    await f.guard.refresh();
    assert.equal(f.guard.isReady(), true);
    f.guard.dispose();
});

test("비로그인 화면에서 다른 사람이 로그인해도 계정 변경으로 처리", async () => {
    const f = fixture(async () => ({ id: 2 }), { owner: null });
    await f.guard.refresh();
    assert.deepEqual(f.changed, [{ id: 2 }]);
    assert.equal(f.guard.isReady(), false);
    f.guard.dispose();
});
