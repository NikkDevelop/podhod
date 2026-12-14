#!/usr/bin/env bash
set -euo pipefail

if ! command -v node >/dev/null 2>&1; then
  apt-get update
  apt-get install -y nodejs
fi

# Служба работает от отдельного пользователя, а не от root.
if ! id podhod >/dev/null 2>&1; then
  useradd --system --home /opt/podhod --shell /usr/sbin/nologin podhod
fi

mkdir -p /opt/podhod/android /opt/podhod/crashes /opt/podhod/tls
chown -R podhod:podhod /opt/podhod
chmod 600 /opt/podhod/.env /opt/podhod/.coach-token 2>/dev/null || true
# Реестр токенов устройств: только хеши, читает и пишет служба под podhod.
chmod 600 /opt/podhod/.device-tokens.json 2>/dev/null || true
chown podhod:podhod /opt/podhod/.device-tokens.json 2>/dev/null || true
chmod 600 /opt/podhod/tls/server.key 2>/dev/null || true
chmod 644 /opt/podhod/tls/server.crt /opt/podhod/tls/server-chain.crt /opt/podhod/tls/ca.crt 2>/dev/null || true

install -m 644 /opt/podhod/vps/podhod.service /etc/systemd/system/podhod.service
systemctl daemon-reload
systemctl enable podhod
systemctl restart podhod

if command -v ufw >/dev/null 2>&1 && ufw status | grep -q "Status: active"; then
  ufw allow 8765/tcp || true
fi

sleep 1
systemctl --no-pager --full status podhod | head -20
# Проверка живости. Адрес сервера задай в HOST_NAME, иначе берётся локальный:
# HOST_NAME=твой.домен bash vps/install.sh
HOST_NAME="${HOST_NAME:-127.0.0.1}"
curl -fsS --cacert /opt/podhod/tls/ca.crt --resolve "$HOST_NAME:8765:127.0.0.1" \
  "https://$HOST_NAME:8765/api/health" || true
echo
