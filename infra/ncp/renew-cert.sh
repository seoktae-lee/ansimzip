#!/usr/bin/env bash
# HTTPS 인증서 갱신. 만료 30일 전부터만 실제로 바꾸므로 매일 돌려도 된다. cron 예:
#   17 4 * * * /opt/ansimzip/renew-cert.sh >> /var/log/ansimzip-cert.log 2>&1
# nginx 를 끄지 않고 80 포트의 /.well-known/acme-challenge/ 로 확인받는다 (nginx-https.conf).
set -euo pipefail
cd "$(dirname "$0")"

docker run --rm \
  -v /etc/letsencrypt:/etc/letsencrypt \
  -v "$PWD/certbot-www:/var/www/certbot" \
  certbot/certbot:v2.11.0 renew --webroot -w /var/www/certbot --quiet

# 새 인증서를 읽게 한다. 갱신이 없었으면 그대로다
docker compose exec -T frontend nginx -s reload
