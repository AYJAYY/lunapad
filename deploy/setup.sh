#!/usr/bin/env bash
# One-time setup of a Lunapad server on Ubuntu/Debian with nginx. Run as root (sudo), from the folder the
# code was copied to (it has server/, web/ and shared/):
#
#   sudo bash deploy/setup.sh DOMAIN GOOGLE_WEB_CLIENT_ID ALLOWED_EMAILS [PORT] [--allow-restart]
#
# It creates a `lunapad` system user, puts the code in /opt/lunapad (owned by you, so later updates with
# deploy/deploy.sh need no sudo), data in /var/lib/lunapad, settings in /etc/lunapad/lunapad.env, installs the
# systemd service and nightly backup, adds an nginx site and gets a certificate with certbot.
#
# --allow-restart adds /etc/sudoers.d/lunapad so YOUR user may run exactly `systemctl restart lunapad`
# without a password (used by deploy.sh). Nothing else is allowed. Leave it out to type the password each time.
set -euo pipefail

DOMAIN="${1:?domain}"; CLIENT_ID="${2:?Google web client ID}"; EMAILS="${3:?allowed emails, comma-separated}"
PORT="${4:-8797}"; ALLOW_RESTART=0
for a in "$@"; do [ "$a" = "--allow-restart" ] && ALLOW_RESTART=1; done
[ "$PORT" = "--allow-restart" ] && PORT=8797
[ "$(id -u)" = 0 ] || { echo "Run with sudo."; exit 1; }
OWNER="${SUDO_USER:-root}"
SRC="$(cd "$(dirname "$0")/.." && pwd)"
[ -f "$SRC/server/src/index.js" ] || { echo "Can't find the code next to this script."; exit 1; }
if ss -ltn | grep -q ":$PORT "; then
  systemctl is-active --quiet lunapad || { echo "Port $PORT is already in use. Pick another: ... $EMAILS 8798"; exit 1; }
fi

echo "== user and folders"
id lunapad >/dev/null 2>&1 || useradd --system --home /var/lib/lunapad --shell /usr/sbin/nologin lunapad
install -d -o lunapad -g lunapad -m 750 /var/lib/lunapad /var/lib/lunapad/backups
install -d -o "$OWNER" -g "$OWNER" -m 755 /opt/lunapad
install -d -m 755 /etc/lunapad

echo "== code"
cp -r "$SRC/server" "$SRC/web" "$SRC/shared" /opt/lunapad/
chown -R "$OWNER:$OWNER" /opt/lunapad
[ -d /opt/lunapad/server/node_modules ] || sudo -u "$OWNER" sh -c 'cd /opt/lunapad/server && npm ci --omit=dev --no-audit --no-fund'

echo "== settings (/etc/lunapad/lunapad.env)"
umask 077
cat > /etc/lunapad/lunapad.env <<EOF
NODE_ENV=production
HOST=127.0.0.1
PORT=$PORT
PUBLIC_ORIGIN=https://$DOMAIN
DB_PATH=/var/lib/lunapad/lunapad.db
GOOGLE_CLIENT_ID=$CLIENT_ID
ALLOWED_EMAILS=$EMAILS
EOF
chown root:lunapad /etc/lunapad/lunapad.env; chmod 640 /etc/lunapad/lunapad.env
umask 022

echo "== systemd"
cp "$SRC/deploy/lunapad.service" "$SRC/deploy/lunapad-backup.service" "$SRC/deploy/lunapad-backup.timer" /etc/systemd/system/
systemctl daemon-reload
systemctl enable --now lunapad lunapad-backup.timer
systemctl restart lunapad
sleep 1
curl -fsS "http://127.0.0.1:$PORT/api/health" >/dev/null && echo "service is up on 127.0.0.1:$PORT"

echo "== nginx"
SITE=/etc/nginx/sites-available/$DOMAIN
if [ ! -f "$SITE" ]; then
  sed -e "s/luna\.bullserv\.dev/$DOMAIN/g" -e "s/127\.0\.0\.1:8787/127.0.0.1:$PORT/" "$SRC/deploy/nginx-luna.conf" > "$SITE"
  ln -sf "$SITE" /etc/nginx/sites-enabled/
fi
nginx -t && systemctl reload nginx

echo "== HTTPS"
certbot --nginx -d "$DOMAIN" --redirect --non-interactive --agree-tos --keep-until-expiring || \
  echo "certbot didn't finish: run  sudo certbot --nginx -d $DOMAIN  by hand."

if [ "$ALLOW_RESTART" = 1 ]; then
  echo "== sudoers: $OWNER may restart lunapad without a password"
  echo "$OWNER ALL=(root) NOPASSWD: /usr/bin/systemctl restart lunapad" > /etc/sudoers.d/lunapad
  chmod 440 /etc/sudoers.d/lunapad
  visudo -cf /etc/sudoers.d/lunapad
fi

echo
echo "Done. Open https://$DOMAIN"
