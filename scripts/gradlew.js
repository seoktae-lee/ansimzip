// 맥은 ./gradlew, 윈도우는 gradlew.bat — 루트 package.json 스크립트가 OS 안 가리고 쓰도록 감싼다.
//   node scripts/gradlew.js bootRun
const { spawnSync } = require("node:child_process");
const path = require("node:path");

const backend = path.join(__dirname, "..", "backend");
const isWin = process.platform === "win32";
const cmd = isWin ? "gradlew.bat" : "./gradlew";

const r = spawnSync(cmd, process.argv.slice(2), { cwd: backend, stdio: "inherit", shell: isWin });
process.exit(r.status ?? 1);
