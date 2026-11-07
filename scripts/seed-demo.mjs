#!/usr/bin/env node

import { spawnSync } from "node:child_process";
import { createHmac } from "node:crypto";
import { readFileSync } from "node:fs";
import { pathToFileURL } from "node:url";

export function seedDemo({
    env = process.env,
    spawn = spawnSync,
    log = console.log,
} = {}) {
    const db = env.PGDATABASE || "ansimzip";
    const user = env.PGUSER || "ansimzip";
    let container = env.DEMO_DB_CONTAINER;
    // 지정한 접속 대상을 자동 감지한 개발 DB로 덮지 않는다.
    if (!container && !env.PGHOST && !env.PGPORT) {
        const probe = spawn("docker", ["ps", "--format", "{{.Names}}"], {
            encoding: "utf8",
        });
        if (
            probe.status === 0 &&
            probe.stdout.trim().split("\n").includes("ansimzip-postgres")
        )
            container = "ansimzip-postgres";
    }
    const secret = env.NAME_HASH_SECRET?.trim()
        ? env.NAME_HASH_SECRET
        : "local-only-name-hash-key";
    const hash = (value) =>
        createHmac("sha256", secret).update(value).digest("hex");
    const args = [
        "-X",
        "-v",
        "ON_ERROR_STOP=1",
        "-v",
        `demo_owner_hash=${hash("홍길동")}`,
        "-v",
        `demo_property_hash=${hash("registry-unique-no:11012006000001")}`,
        "-U",
        user,
        "-d",
        db,
    ];
    const command = container ? "docker" : "psql";
    const targetArgs = container
        ? ["exec", "-i", container, "psql", ...args]
        : [
              "-h",
              env.PGHOST || "localhost",
              "-p",
              env.PGPORT || "5432",
              ...args,
          ];
    log(
        `[seed:demo] 대상: ${container ? `Docker ${container}` : `${env.PGHOST || "localhost"}:${env.PGPORT || "5432"}`} / DB ${db}`,
    );
    const result = spawn(command, targetArgs, {
        input: readFileSync(
            new URL("../infra/seed/demo-seed.sql", import.meta.url),
            "utf8",
        ),
        encoding: "utf8",
        env: { ...env, PGPASSWORD: env.PGPASSWORD || "ansimzip" },
        stdio: ["pipe", "inherit", "inherit"],
    });
    if (result.error || result.status !== 0)
        throw new Error(
            `시드 실패 (${result.error?.code || result.status}). 트랜잭션은 커밋되지 않았습니다.`,
        );
    log(
        "[seed:demo] 완료: 민준(id=1) · 응우옌(id=2), 계약일 2026-11-22 · 잔금/입주일 2026-12-06",
    );
}

if (
    process.argv[1] &&
    import.meta.url === pathToFileURL(process.argv[1]).href
) {
    try {
        seedDemo();
    } catch (error) {
        console.error(`[seed:demo] ${error.message}`);
        process.exitCode = 1;
    }
}
