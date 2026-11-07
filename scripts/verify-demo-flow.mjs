#!/usr/bin/env node

import assert from "node:assert/strict";
import { pathToFileURL } from "node:url";

/** 격리된 local,demo 서버의 시드만 검증한다. 시계와 바꾼 완료 상태는 마지막에 복원한다. */
export async function verifyDemo({
    baseUrl = process.env.API_BASE_URL || "http://localhost:8080",
    demoToken = process.env.DEMO_ADMIN_TOKEN,
    fetchImpl = fetch,
    timeoutMs = 15000,
    log = console.log,
} = {}) {
    const cookies = [];
    let initialClock;
    let clockChanged = false;
    let restoreTask;
    const started = Date.now();
    const demoHeaders = demoToken ? { "X-Demo-Token": demoToken } : {};
    async function request(
        path,
        { method = "GET", body, cookie, headers = {}, status = 200 } = {},
    ) {
        const response = await fetchImpl(`${baseUrl}${path}`, {
            method,
            redirect: "error",
            signal: AbortSignal.timeout(timeoutMs),
            headers: {
                ...(body ? { "Content-Type": "application/json" } : {}),
                ...(cookie ? { Cookie: cookie } : {}),
                ...headers,
            },
            ...(body ? { body: JSON.stringify(body) } : {}),
        });
        assert.equal(
            response.status,
            status,
            `${method} ${path}: 예상 HTTP ${status}, 실제 ${response.status}`,
        );
        return response;
    }
    async function json(path, options) {
        return (await request(path, options)).json();
    }
    async function login(nickname) {
        const response = await request("/api/v1/auth/dev-login", {
            method: "POST",
            body: { nickname },
            status: 204,
        });
        const cookie = response.headers
            .getSetCookie()
            .map((value) => value.split(";")[0])
            .filter(Boolean)
            .join("; ");
        assert.match(
            cookie,
            /(?:^|; )SESSION=.+/,
            "개발 로그인 세션 쿠키 없음",
        );
        cookies.push(cookie);
        return cookie;
    }
    async function setClock(now) {
        const result = await json("/api/v1/demo/clock", {
            method: "PUT",
            body: { now },
            headers: demoHeaders,
        });
        const elapsed = Date.parse(result.now) - Date.parse(now);
        assert.ok(
            Number.isFinite(elapsed) && elapsed >= 0 && elapsed < 10000,
            "시연 시계 응답 불일치",
        );
    }
    const timeline = (cookie, phase) =>
        json(`/api/v1/timeline${phase ? `?phase=${phase}` : ""}`, { cookie });
    const task = (value, code) => {
        const found = value.tasks?.find((t) => t.taskCode === code);
        assert.ok(found, `할 일 누락: ${code}`);
        return found;
    };
    try {
        log(`[verify:demo] 대상 ${baseUrl}`);
        const health = await json("/api/v1/health");
        assert.equal(health.status, "UP");
        assert.equal(health.database, "connected", "DB 연결 실패");
        assert.equal(health.migration, "applied", "마이그레이션 미적용");
        assert.ok(Number.isFinite(Date.parse(health.time)), "서버 시각 없음");
        initialClock = Date.parse(health.time);
        log("1. 서버·DB·마이그레이션 확인");

        // 기존 시간이 아닌 시드의 날짜로 검증해 실행 날짜가 바뀌어도 결과가 같게 한다.
        // 요청이 서버에 도착하고 응답만 유실돼도 finally에서 복원한다.
        clockChanged = true;
        await setClock("2026-11-22T10:00:00+09:00");
        const korean = await login("민준");
        const me = await json("/api/v1/me", { cookie: korean });
        assert.equal(me.id, 1);
        assert.equal(me.nickname, "민준");
        assert.equal(me.isForeigner, false);
        assert.equal(me.language, "ko");
        log("2. 민준 로그인·회원 값 확인 (쿠키는 출력하지 않음)");

        const contract = await json("/api/v1/contracts/current", {
            cookie: korean,
        });
        assert.equal(
            contract.address?.jibunAddress,
            "서울특별시 은평구 구산동 12-34",
        );
        assert.equal(contract.address?.ho, "502호");
        assert.equal(contract.deposit, 80000000);
        assert.equal(contract.contractDate, "2026-11-22");
        assert.equal(contract.balanceDate, "2026-12-06");
        assert.equal(contract.moveInDate, "2026-12-06");
        log("3. 주소·보증금·계약일·잔금일 확인");

        for (const [name, expected] of [
            ["홍길동", "MATCHED"],
            ["이순신", "NOT_MATCHED"],
        ]) {
            const result = await json("/api/v1/registry-checks/owner-match", {
                method: "POST",
                body: { name },
                cookie: korean,
            });
            assert.equal(result.ownerNameMatch, expected);
            assert.equal(result.registryCheckId, 1001);
        }
        log("4. 집주인 이름 일치·불일치와 기준 결과 확인");

        const during = await timeline(korean);
        assert.equal(during.today, "2026-11-22");
        assert.equal(during.currentPhase, "DURING");
        assert.equal(during.totalCount, 5);
        assert.equal(during.doneCount, 0);
        assert.equal(during.nextTask?.taskCode, "LANDLORD_IDENTITY");
        assert.equal(task(during, "PROXY_CHECK").status, "SKIPPED");
        const after = await timeline(korean, "AFTER");
        assert.equal(task(after, "MOVE_IN_REPORT").dueDate, "2026-12-06");
        assert.equal(task(after, "MOVE_IN_REPORT").dDay, 14);
        assert.equal(task(after, "MOVE_IN_REPORT").deadline, "2026-12-20");
        assert.equal(task(after, "MOVE_IN_REPORT").effectiveAt, null);
        const balanceTask = after.tasks.find(
            (t) => t.taskCode === "REGISTRY_BEFORE_BALANCE",
        );
        if (balanceTask) {
            assert.equal(balanceTask.dueDate, "2026-12-06");
            assert.equal(balanceTask.dDay, 14);
        } else log("   잔금 전 할 일은 #170 선행 통합 후 별도 확인 대상");
        log("5. 타임라인 단계·상태·14일 기한·잔금일까지 D-14 확인");

        await setClock("2026-12-06T10:00:00+09:00");
        const balance = await timeline(korean);
        assert.equal(balance.today, "2026-12-06");
        assert.equal(balance.currentPhase, "AFTER");
        assert.equal(task(balance, "MOVE_IN_REPORT").dDay, 0);
        const originalStatus = task(balance, "MOVE_IN_REPORT").status;
        assert.equal(originalStatus, "TODO", "시드 재실행 후 검증하세요");
        const originalReportDate = contract.moveInReportDate;
        assert.equal(
            originalReportDate,
            "2026-12-06",
            "신고일 시드가 달라 완료 상태를 변경하지 않습니다",
        );
        restoreTask = { cookie: korean, status: originalStatus };
        await json("/api/v1/tasks/MOVE_IN_REPORT/status", {
            method: "PUT",
            body: { status: "DONE" },
            cookie: korean,
        });
        assert.equal(
            task(await timeline(korean), "MOVE_IN_REPORT").effectiveAt,
            "2026-12-07T00:00:00+09:00",
        );
        assert.equal(
            task(await timeline(korean), "REGISTRY_AFTER_MOVE_IN").dueDate,
            "2026-12-07",
        );
        log(
            "6. 잔금일 D-Day·명시적 완료 뒤 익일 0시와 다음 날 등기부 기한 확인",
        );

        const foreigner = await login("응우옌");
        const foreignMe = await json("/api/v1/me", { cookie: foreigner });
        assert.equal(foreignMe.id, 2);
        assert.equal(foreignMe.nickname, "응우옌");
        assert.equal(foreignMe.isForeigner, true);
        assert.equal(foreignMe.language, "vi");
        const foreignTimeline = await timeline(foreigner, "AFTER");
        assert.equal(
            task(foreignTimeline, "MOVE_IN_REPORT").isApplicable,
            false,
        );
        assert.equal(
            task(foreignTimeline, "RESIDENCE_CHANGE_REPORT").isApplicable,
            true,
        );
        assert.equal(
            task(foreignTimeline, "RESIDENCE_CHANGE_REPORT").deadline,
            "2026-12-21",
        );
        log(
            "7. 응우옌 회원·언어 설정 값·15일 기한 확인 (화면 번역 검증은 별도)",
        );
    } finally {
        // 한 복원이 실패해도 나머지 상태·시계·세션 정리를 모두 시도한다.
        const errors = [];
        if (restoreTask)
            try {
                await json("/api/v1/tasks/MOVE_IN_REPORT/status", {
                    method: "PUT",
                    body: { status: restoreTask.status },
                    cookie: restoreTask.cookie,
                });
            } catch (error) {
                errors.push(error);
            }
        if (clockChanged && initialClock)
            try {
                await setClock(
                    new Date(initialClock + Date.now() - started).toISOString(),
                );
            } catch (error) {
                errors.push(error);
            }
        for (const cookie of cookies)
            try {
                await request("/api/v1/auth/logout", {
                    method: "POST",
                    cookie,
                    status: 204,
                });
            } catch (error) {
                errors.push(error);
            }
        if (errors.length)
            throw new AggregateError(
                errors,
                "검증 상태 복원 실패: 시드/시계 및 세션을 확인하세요",
            );
    }
    log("8. 완료 상태·시계 복원·로그아웃 완료");
    log(
        "[verify:demo] API 검증 통과. AI·외부 조회·화면·푸시 전달은 검증 범위 밖입니다.",
    );
}

if (
    process.argv[1] &&
    import.meta.url === pathToFileURL(process.argv[1]).href
) {
    verifyDemo().catch((error) => {
        console.error(`[verify:demo] 실패: ${error.message}`);
        process.exitCode = 1;
    });
}
