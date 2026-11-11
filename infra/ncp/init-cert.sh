#!/usr/bin/env bash
# HTTPS 인증서 처음 발급 (서버에서 한 번). 도메인 A 레코드가 이 서버 공인 IP 를 가리킨 뒤에 돌린다.
#   sudo ./init-cert.sh 연락받을-메일@example.com
# 80 포트를 잠깐 certbot 이 쓰므로 nginx(frontend) 가 떠 있으면 먼저 내린다.
set -euo pipefail
cd "$(dirname "$0")"

EMAIL="${1:?인증서 만료 안내를 받을 메일 주소를 적어 주세요}"
DOMAINS=(-d ansimzip.kr -d www.ansimzip.kr)

docker compose stop frontend 2>/dev/null || true
mkdir -p certbot-www

docker run --rm -p 80:80 \
  -v /etc/letsencrypt:/etc/letsencrypt \
  certbot/certbot:v2.11.0 certonly --standalone \
  --non-interactive --agree-tos -m "$EMAIL" "${DOMAINS[@]}"

echo "발급 완료. 이제 docker compose up -d --wait"
