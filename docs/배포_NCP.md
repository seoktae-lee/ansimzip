# NCP 배포

`https://ansimzip.kr` 을 NCP 서버 1대에 올리는 순서입니다. 처음 한 번만 하는 일(1~7)과 그 뒤 자동으로 되는 일(8)로 나뉩니다.

```
GitHub main 머지 → docker-build (이미지 → ghcr.io) → deploy (서버에서 pull · 재기동) → https://ansimzip.kr
                                                    서버: nginx(HTTPS) · Spring · Redis ── Cloud DB for PostgreSQL
```

| 파일 | 하는 일 |
| --- | --- |
| `infra/ncp/docker-compose.yml` | 서버에서 띄우는 컨테이너 3개. 이미지는 받기만 하고 서버에서 빌드하지 않는다 |
| `infra/ncp/nginx-https.conf` | 80 → 443 이동, 인증서, `www` → `ansimzip.kr`. 규칙 본문은 `frontend/nginx/app.conf` 를 같이 쓴다 |
| `infra/ncp/env.ncp.example` | 서버 `.env` 틀 |
| `infra/ncp/init-cert.sh` / `renew-cert.sh` | Let's Encrypt 인증서 처음 발급 / 갱신 |
| `.github/workflows/deploy.yml` | 이미지가 다 만들어지면 서버에 올린다. 변수 `DEPLOY_ENABLED=true` 전에는 건너뛴다 |

로컬에서 배포 모양 그대로 띄워 보는 건 지금처럼 `npm run prod:up` (`infra/docker-compose.prod.yml`, HTTP · 로컬 DB)입니다.

---

## 1. NCP 콘솔 자원

콘솔 들어가는 길: digitalsolveup.kr 로그인 → 상단 **클라우드** → 네이버 클라우드 → Assignment **콘솔 접근**. 리전은 한국, 모두 **VPC** 상품으로 만듭니다.

| 순서 | 자원 | 값 |
| --- | --- | --- |
| 1 | VPC | `ansimzip-vpc`, `10.0.0.0/16` |
| 2 | Subnet | `ansimzip-public` `10.0.1.0/24` (Public, 일반) · `ansimzip-private` `10.0.2.0/24` (Private, 일반) |
| 3 | ACG (서버) | `ansimzip-web`: 인바운드 TCP 80 · 443 `0.0.0.0/0`, TCP 22 **우리 IP만** |
| 4 | 서버 | Ubuntu 24.04, Standard g3 2vCPU · 8GB, `ansimzip-public`, ACG `ansimzip-web`. 인증키(.pem)는 새로 만들어 각자 안전한 곳에 보관 (저장소 X) |
| 5 | 공인 IP | 서버에 연결 |
| 6 | Cloud DB for PostgreSQL | **16**, 가장 작은 사양, `ansimzip-private`, DB 이름 `ansimzip`. 관리자 비밀번호는 서버 `.env` 에만 |
| 7 | ACG (DB) | Cloud DB 의 ACG 인바운드 TCP 5432 를 **`ansimzip-web` ACG 에서만** |

GitHub Actions 가 SSH 로 들어오므로 22번에 Actions IP 를 열어야 합니다. Actions IP 는 자주 바뀌어서 하나씩 열 수 없습니다. 22번을 `0.0.0.0/0` 으로 열 경우 **비밀번호 로그인을 끄고 키 로그인만** 둡니다 (3장).

## 2. 도메인

`ansimzip.kr` 을 산 곳의 DNS 설정에서:

| 이름 | 종류 | 값 |
| --- | --- | --- |
| `@` (ansimzip.kr) | A | 서버 공인 IP |
| `www` | A | 서버 공인 IP |

확인: `nslookup ansimzip.kr` 결과가 공인 IP 이면 다음 단계로. 바뀌는 데 몇 분~몇 시간 걸릴 수 있습니다.

## 3. 서버 처음 설정 (SSH 로 접속해서)

```bash
# Docker (공식 저장소) — compose v2 의 --wait 가 필요하다
sudo apt-get update && sudo apt-get install -y ca-certificates curl
sudo install -m 0755 -d /etc/apt/keyrings
sudo curl -fsSL https://download.docker.com/linux/ubuntu/gpg -o /etc/apt/keyrings/docker.asc
echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.asc] https://download.docker.com/linux/ubuntu $(. /etc/os-release && echo $VERSION_CODENAME) stable" \
  | sudo tee /etc/apt/sources.list.d/docker.list > /dev/null
sudo apt-get update && sudo apt-get install -y docker-ce docker-ce-cli containerd.io docker-compose-plugin

# 배포용 사용자 (Actions 가 이 사용자로 들어온다)
sudo adduser --disabled-password --gecos "" deploy
sudo usermod -aG docker deploy
sudo install -d -o deploy -g deploy /opt/ansimzip

# 비밀번호 SSH 로그인 끄기 (키만 허용)
sudo sed -i 's/^#\?PasswordAuthentication .*/PasswordAuthentication no/' /etc/ssh/sshd_config
sudo systemctl restart ssh

# 시간대
sudo timedatectl set-timezone Asia/Seoul
```

## 4. 배포 키 (내 PC 에서)

```bash
ssh-keygen -t ed25519 -f ansimzip_deploy -N "" -C "github-actions-deploy"
```

- `ansimzip_deploy.pub` 내용 → 서버 `/home/deploy/.ssh/authorized_keys` (권한 700 / 600, 소유자 deploy)
- `ansimzip_deploy` (개인키) → GitHub Secrets `DEPLOY_SSH_KEY`. **PC 에서는 등록 후 지운다**
- `ssh-keyscan <공인 IP>` 결과 → Secrets `DEPLOY_KNOWN_HOSTS`

## 5. 서버 파일 · `.env` · 이미지 로그인

```bash
# 내 PC 에서 (저장소 루트) — 첫 배포 전이라 직접 올린다. 그 뒤로는 deploy.yml 이 올린다
scp -i ansimzip_deploy infra/ncp/* deploy@<공인 IP>:/opt/ansimzip/

# 서버에서 (deploy 사용자)
cd /opt/ansimzip
cp env.ncp.example .env && chmod 600 .env
nano .env          # 값 채우기. NAME_HASH_SECRET 은 openssl rand -hex 32 로 새로 만든다
chmod +x init-cert.sh renew-cert.sh
```

저장소가 비공개라 ghcr.io 이미지도 비공개입니다. GitHub → Settings → Developer settings → **Personal access token (classic)**, 권한 `read:packages` 만 주고 만들어서:

```bash
echo <토큰> | docker login ghcr.io -u <GitHub 아이디> --password-stdin
```

## 6. 인증서 · 첫 실행

```bash
cd /opt/ansimzip
sudo ./init-cert.sh <인증서 만료 안내 받을 메일>
docker compose pull
docker compose up -d --wait
crontab -e   # 한 줄 추가: 17 4 * * * /opt/ansimzip/renew-cert.sh >> /opt/ansimzip/cert.log 2>&1
```

`deploy` 사용자가 `/etc/letsencrypt` 를 읽기만 하면 되므로 발급만 `sudo` 로 합니다.

확인:

| 확인 | 정상 |
| --- | --- |
| `docker compose ps` | 3개 모두 `running`, backend `healthy` |
| `http://ansimzip.kr` | `https://ansimzip.kr` 로 이동 |
| `https://ansimzip.kr` | 앱 첫 화면, 자물쇠 표시 |
| `docker compose logs backend \| grep -i flyway` | 마이그레이션 성공 |

## 7. GitHub 설정 (저장소 Settings)

| 종류 | 이름 | 값 |
| --- | --- | --- |
| Secret | `DEPLOY_HOST` | 서버 공인 IP |
| Secret | `DEPLOY_USER` | `deploy` |
| Secret | `DEPLOY_SSH_KEY` | 4장 개인키 전체 |
| Secret | `DEPLOY_KNOWN_HOSTS` | 4장 `ssh-keyscan` 결과 |
| Variable | `DEPLOY_ENABLED` | `true` (이걸 넣는 순간부터 자동 배포) |

외부 서비스 콘솔도 바꿉니다:

- 카카오: Redirect URI 에 `https://ansimzip.kr/api/v1/auth/kakao/callback` 추가 (로컬 것은 남겨 둔다)
- 브이월드: 키 사용 도메인에 `ansimzip.kr` 추가

## 8. 그 뒤 (자동)

- main 에 `backend/` · `frontend/` 가 바뀐 PR 이 머지되면 → `docker-build` → `deploy` 가 그 커밋 이미지로 바꾼다
- `infra/ncp/` 만 바꿨거나 다시 올리고 싶으면 Actions → **deploy → Run workflow** (가장 최근 `latest` 이미지). 배포 마지막에 `nginx -t` 로 설정을 검사하고 `nginx -s reload` 로 다시 읽으므로 `nginx-https.conf` 만 바꿔도 적용된다. 검사가 실패하면 이전 설정 그대로 두고 잡이 실패한다
- 되돌리기: 서버 `.env` 의 `IMAGE_TAG` 를 이전 커밋 앞 7자리로 바꾸고 `docker compose up -d --wait`

## 9. 막혔을 때

| 증상 | 원인 · 해결 |
| --- | --- |
| frontend 가 계속 재시작, 로그에 `cannot load certificate` | 인증서 발급 전에 띄움 → 6장 `init-cert.sh` 먼저 |
| `init-cert.sh` 가 `Timeout during connect` | DNS 가 아직 안 바뀜, 또는 ACG 80 이 닫힘 |
| `docker compose pull` 이 `denied` | 5장 ghcr.io 로그인 안 함 / 토큰 권한 부족 |
| backend 가 `unhealthy` | `docker compose logs backend`. DB 연결이면 DB ACG(1장 7번)와 `DB_URL` 의 Private 도메인 확인 |
| 로그인하면 바로 풀림 | HTTPS 가 아닌 주소로 들어옴 (prod 쿠키는 Secure). `https://ansimzip.kr` 로만 쓰기 |
| deploy 잡이 `nginx: [emerg] ...` 로 실패 | 바꾼 `nginx-https.conf` 에 오류. 서버는 이전 설정으로 계속 동작 중이니 고쳐서 다시 배포 |
| 서버에서 `nginx-https.conf` 를 편집기로 고쳤는데 reload 해도 그대로 | 편집기가 새 파일로 바꿔 쓰면 컨테이너는 옛 파일을 계속 본다(파일 하나 마운트). `docker compose up -d --force-recreate frontend`. 설정은 저장소에서 고쳐 배포하는 것이 원칙 |
| deploy 잡이 `Host key verification failed` | `DEPLOY_KNOWN_HOSTS` 가 비었거나 서버를 새로 만듦 → 다시 `ssh-keyscan` |
