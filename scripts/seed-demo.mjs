#!/usr/bin/env node

/**
 * 2026 챌린지 시연용 시드 데이터 주입 스크립트.
 *
 * Docker 컨테이너(ansimzip-postgres)가 실행 중이면 docker exec를 통해 주입하고,
 * 컨테이너가 없으면 로컬 psql CLI를 통해 주입합니다.
 */

import { execSync, spawnSync } from "node:child_process";
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const rootDir = path.resolve(__dirname, "..");
const seedSqlPath = path.resolve(rootDir, "infra/seed/demo-seed.sql");

if (!fs.existsSync(seedSqlPath)) {
  console.error(`[seed:demo] 시드 SQL 파일을 찾을 수 없습니다: ${seedSqlPath}`);
  process.exit(1);
}

const sqlContent = fs.readFileSync(seedSqlPath, "utf-8");

console.log("==================================================");
console.log(" 안심집(AnsimZip) 2026 챌린지 시연 시드 데이터 주입");
console.log("==================================================");

function isDockerContainerRunning(name) {
  try {
    const out = execSync(`docker ps --filter "name=${name}" --format "{{.Names}}"`, {
      encoding: "utf-8",
      stdio: ["pipe", "pipe", "ignore"],
    }).trim();
    return out.split("\n").includes(name);
  } catch {
    return false;
  }
}

function runSeedWithDocker() {
  console.log("-> 실행 중인 Docker 컨테이너 'ansimzip-postgres' 발견. 컨테이너 내부로 SQL을 전달합니다.");
  const result = spawnSync(
    "docker",
    ["exec", "-i", "ansimzip-postgres", "psql", "-U", "ansimzip", "-d", "ansimzip"],
    {
      input: sqlContent,
      encoding: "utf-8",
      stdio: ["pipe", "inherit", "inherit"],
    }
  );

  if (result.status !== 0) {
    throw new Error(`docker exec psql failed with code ${result.status}`);
  }
}

function runSeedWithLocalPsql() {
  console.log("-> 로컬 psql CLI로 SQL을 주입합니다. (localhost:5432 / ansimzip)");
  const host = process.env.PGHOST || "localhost";
  const port = process.env.PGPORT || "5432";
  const user = process.env.PGUSER || "ansimzip";
  const db = process.env.PGDATABASE || "ansimzip";
  const env = { ...process.env, PGPASSWORD: process.env.PGPASSWORD || "ansimzip" };

  const result = spawnSync(
    "psql",
    ["-h", host, "-p", port, "-U", user, "-d", db],
    {
      input: sqlContent,
      encoding: "utf-8",
      env,
      stdio: ["pipe", "inherit", "inherit"],
    }
  );

  if (result.status !== 0) {
    throw new Error(`psql failed with code ${result.status}`);
  }
}

try {
  if (isDockerContainerRunning("ansimzip-postgres")) {
    runSeedWithDocker();
  } else {
    runSeedWithLocalPsql();
  }

  console.log("\n==================================================");
  console.log(" [성공] 시연 시드 데이터 주입 완료!");
  console.log("==================================================");
  console.log("  * 페르소나 1 (민준): user_id=1, 계약_id=1 (구산동 502호)");
  console.log("    - 잔금일: 2026-11-20 (D-13)");
  console.log("    - 집주인 이름: 홍길동 (사전 등기 해시 일치 완료)");
  console.log("  * 페르소나 2 (응우옌): user_id=2 (새 계약 작성 체험용)");
  console.log("==================================================");
  console.log("  팁: 로컬 서버 구동 후 dev-login 또는 demo clock 활용 가능");
  console.log("==================================================\n");
} catch (err) {
  console.error(`\n[seed:demo] 시드 주입 실패: ${err.message}`);
  console.error("  안내: 'npm run db:up' 으로 데이터베이스 컨테이너를 먼저 실행해주세요.\n");
  process.exit(1);
}
