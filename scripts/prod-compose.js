// Compose 파일은 infra/에 있지만 보간에 쓰는 .env는 저장소 루트에 있다.
// .env가 없을 때도 기본값으로 로컬 구성을 확인할 수 있게 선택해서 넘긴다.
const { spawnSync } = require("node:child_process");
const { existsSync } = require("node:fs");
const path = require("node:path");

const root = path.join(__dirname, "..");
const args = ["compose"];
if (existsSync(path.join(root, ".env"))) args.push("--env-file", ".env");
args.push("-f", "infra/docker-compose.prod.yml", ...process.argv.slice(2));

const result = spawnSync("docker", args, { cwd: root, stdio: "inherit" });
if (result.error) {
  process.stderr.write(`Docker Compose 실행 실패: ${result.error.message}\n`);
}
process.exit(result.status ?? 1);
