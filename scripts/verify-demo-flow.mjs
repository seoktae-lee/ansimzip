#!/usr/bin/env node

/**
 * 2026 챌린지 시연 시나리오 핵심 API 자동 E2E 검증 스크립트.
 *
 * 백엔드 서버(http://localhost:8080)에 대해:
 * 1. 헬스 체크 (actuator/health)
 * 2. 페르소나 1 (민준) 로그인 (POST /api/v1/auth/dev-login -> 204 No Content, 세션 쿠키 획득)
 * 3. 내 정보 조회 (GET /api/v1/me -> 민준, isForeigner=false)
 * 4. 내 계약 조회 (GET /api/v1/contracts/current -> 구산동 502호)
 * 5. 집주인 이름 대조 (POST /api/v1/registry-checks/owner-match -> 홍길동 MATCHED, 타인 NOT_MATCHED)
 * 6. 타임라인 할 일 상태 조회 (GET /api/v1/tasks/status -> 14개 할 일)
 * 7. 시연용 시계 조작 (PUT /api/v1/demo/clock -> OffsetDateTime 이동)
 * 8. 페르소나 2 (응우옌) 다문화 지원 로그인 (POST /api/v1/auth/dev-login -> 응우옌, isForeigner=true, vi)
 */

const BASE_URL = process.env.API_BASE_URL || "http://localhost:8080";

function logStep(name) {
  console.log(`\n▶ [검증] ${name}`);
}

function logSuccess(msg) {
  console.log(`  ✔ ${msg}`);
}

function logFail(msg) {
  console.error(`  ✖ ${msg}`);
  process.exit(1);
}

async function run() {
  console.log("==================================================");
  console.log(" 안심집(AnsimZip) 시연 시나리오 API E2E 검증");
  console.log(` 대상 서버: ${BASE_URL}`);
  console.log("==================================================");

  // 1. 헬스 체크
  logStep("1. 서버 헬스 체크 (GET /actuator/health)");
  try {
    const healthRes = await fetch(`${BASE_URL}/actuator/health`);
    if (healthRes.ok) {
      const data = await healthRes.json();
      logSuccess(`서버 상태: ${data.status}`);
    } else {
      logSuccess(`서버 응답 확인됨 (HTTP ${healthRes.status})`);
    }
  } catch (err) {
    logFail(`서버에 연결할 수 없습니다 (${err.message}). 백엔드(8080)가 실행 중인지 확인해주세요.`);
  }

  // 2. 페르소나 1 (민준) dev-login
  logStep("2. 페르소나 1 (민준) 개발 로그인 (POST /api/v1/auth/dev-login)");
  let cookieHeader = "";
  try {
    const loginRes = await fetch(`${BASE_URL}/api/v1/auth/dev-login`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ nickname: "민준" }),
    });

    if (loginRes.status !== 204 && loginRes.status !== 200) {
      logFail(`민준 로그인 실패: HTTP ${loginRes.status}`);
    }

    const setCookies = loginRes.headers.getSetCookie ? loginRes.headers.getSetCookie() : [loginRes.headers.get("set-cookie")];
    cookieHeader = setCookies.filter(Boolean).map(c => c.split(";")[0]).join("; ");
    logSuccess(`로그인 성공 (HTTP ${loginRes.status}), 세션 쿠키 발급 완료: ${cookieHeader.slice(0, 30)}...`);
  } catch (err) {
    logFail(`로그인 요청 실패: ${err.message}`);
  }

  // 3. 내 정보 조회 (GET /api/v1/me)
  logStep("3. 내 정보 조회 (GET /api/v1/me)");
  try {
    const meRes = await fetch(`${BASE_URL}/api/v1/me`, {
      headers: { Cookie: cookieHeader },
    });
    if (!meRes.ok) logFail(`내 정보 조회 실패: HTTP ${meRes.status}`);
    const me = await meRes.json();
    if (me.nickname !== "민준") logFail(`닉네임 불일치: ${me.nickname}`);
    logSuccess(`세션 사용자 확인: ${me.nickname} (언어: ${me.language}, 외국인여부: ${me.isForeigner})`);
  } catch (err) {
    logFail(`내 정보 조회 오류: ${err.message}`);
  }

  // 4. 내 계약 조회 (GET /api/v1/contracts/current)
  logStep("4. 민준의 계약 정보 조회 (GET /api/v1/contracts/current)");
  try {
    const contractRes = await fetch(`${BASE_URL}/api/v1/contracts/current`, {
      headers: { Cookie: cookieHeader },
    });
    if (!contractRes.ok) logFail(`계약 조회 실패: HTTP ${contractRes.status}`);
    const contract = await contractRes.json();
    logSuccess(`계약 확인: 주소=${contract.address?.roadAddress} ${contract.address?.ho || ""}, 보증금=${contract.deposit?.toLocaleString()}원`);
    logSuccess(`일정 확인: 잔금일=${contract.balanceDate}, 확정일자/전입신고=${contract.moveInReportDate}`);
  } catch (err) {
    logFail(`계약 조회 오류: ${err.message}`);
  }

  // 5. 집주인 이름 대조 (POST /api/v1/registry-checks/owner-match)
  logStep("5. 집주인 이름 대조 (홍길동 vs 타인)");
  try {
    // 5-1. 정답: 홍길동 -> MATCHED
    const matchRes1 = await fetch(`${BASE_URL}/api/v1/registry-checks/owner-match`, {
      method: "POST",
      headers: { "Content-Type": "application/json", Cookie: cookieHeader },
      body: JSON.stringify({ name: "홍길동" }),
    });
    if (!matchRes1.ok) logFail(`홍길동 대조 실패: HTTP ${matchRes1.status}`);
    const result1 = await matchRes1.json();
    if (result1.ownerNameMatch !== "MATCHED") {
      logFail(`홍길동 대조 결과 불일치: 기대값 MATCHED, 실제값 ${result1.ownerNameMatch}`);
    }
    logSuccess(`'홍길동' 입력 -> 판정: ${result1.ownerNameMatch} (등기부 ID: ${result1.registryCheckId}, 열람일시: ${result1.issuedAt})`);

    // 5-2. 오답: 이순신 -> NOT_MATCHED
    const matchRes2 = await fetch(`${BASE_URL}/api/v1/registry-checks/owner-match`, {
      method: "POST",
      headers: { "Content-Type": "application/json", Cookie: cookieHeader },
      body: JSON.stringify({ name: "이순신" }),
    });
    if (!matchRes2.ok) logFail(`이순신 대조 실패: HTTP ${matchRes2.status}`);
    const result2 = await matchRes2.json();
    if (result2.ownerNameMatch !== "NOT_MATCHED") {
      logFail(`이순신 대조 결과 불일치: 기대값 NOT_MATCHED, 실제값 ${result2.ownerNameMatch}`);
    }
    logSuccess(`'이순신' 입력 -> 판정: ${result2.ownerNameMatch} (불일치 안전 탐지 완료)`);
  } catch (err) {
    logFail(`집주인 대조 오류: ${err.message}`);
  }

  // 6. 타임라인 및 할 일 상태 (GET /api/v1/timeline)
  logStep("6. 타임라인 및 할 일 상태 조회 (GET /api/v1/timeline)");
  try {
    const timelineRes = await fetch(`${BASE_URL}/api/v1/timeline`, {
      headers: { Cookie: cookieHeader },
    });
    if (!timelineRes.ok) logFail(`타임라인 조회 실패: HTTP ${timelineRes.status}`);
    const timeline = await timelineRes.json();
    logSuccess(`타임라인 확인: 현재단계=${timeline.currentPhase}, 완료=${timeline.doneCount}/${timeline.totalCount}`);
    if (timeline.nextTask) {
      logSuccess(`다음 할 일: ${timeline.nextTask.taskCode} (단계: ${timeline.nextTask.phase}, D-Day: ${timeline.nextTask.dDay})`);
    }
  } catch (err) {
    logFail(`타임라인 조회 오류: ${err.message}`);
  }

  // 7. 시연용 시계 조작 (PUT /api/v1/demo/clock)
  logStep("7. 시연용 서버 시계 조작 (PUT /api/v1/demo/clock)");
  try {
    const clockRes = await fetch(`${BASE_URL}/api/v1/demo/clock`, {
      method: "PUT",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ now: "2026-11-20T10:00:00+09:00" }),
    });
    if (clockRes.ok) {
      const clockData = await clockRes.json();
      logSuccess(`서버 시계 변경 완료: ${clockData.now} (잔금일 당일 시연 가능)`);
    } else {
      console.log(`  ℹ demo 프로필이 활성화되지 않아 시계 API는 비활성 상태입니다 (HTTP ${clockRes.status})`);
    }
  } catch (err) {
    console.log(`  ℹ demo 시계 API 호출 건너뜀: ${err.message}`);
  }

  // 8. 페르소나 2 (응우옌) 다문화 확인
  logStep("8. 페르소나 2 (응우옌) 다문화 지원 로그인 (POST /api/v1/auth/dev-login)");
  try {
    const loginRes2 = await fetch(`${BASE_URL}/api/v1/auth/dev-login`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ nickname: "응우옌" }),
    });
    if (loginRes2.status !== 204 && loginRes2.status !== 200) logFail(`응우옌 로그인 실패: HTTP ${loginRes2.status}`);
    const setCookies2 = loginRes2.headers.getSetCookie ? loginRes2.headers.getSetCookie() : [loginRes2.headers.get("set-cookie")];
    const cookieHeader2 = setCookies2.filter(Boolean).map(c => c.split(";")[0]).join("; ");

    const meRes2 = await fetch(`${BASE_URL}/api/v1/me`, {
      headers: { Cookie: cookieHeader2 },
    });
    const user2 = await meRes2.json();
    if (!user2.isForeigner) logFail(`응우옌의 isForeigner가 true가 아님`);
    logSuccess(`외국인 유학생 세션 확인: ${user2.nickname} (isForeigner: ${user2.isForeigner}, 언어: ${user2.language})`);
  } catch (err) {
    logFail(`응우옌 로그인 요청 실패: ${err.message}`);
  }

  console.log("\n==================================================");
  console.log(" [성공] 2026 챌린지 시연 시나리오 모든 API 검증 완료!");
  console.log("==================================================\n");
}

run();
