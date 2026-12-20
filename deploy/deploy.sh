#!/usr/bin/env bash
# Ships the server and web app to the VPS and restarts it. Run from anywhere in the repo:
#   deploy/deploy.sh user@host [ssh-port]
# First-time setup: deploy/setup.sh (see docs/self-hosting.md). /opt/lunapad belongs to the deploying user,
# so only the restart needs sudo (passwordless if setup.sh was run with --allow-restart).
set -euo pipefail
HOST="${1:?usage: deploy/deploy.sh user@host [port]}"
PORT="${2:-22}"
# Another ssh client if needed, e.g. in Git Bash on Windows: SSH=/c/Windows/System32/OpenSSH/ssh.exe
SSH="${SSH:-ssh}"
cd "$(dirname "$0")/.."
tar czf - server/package.json server/package-lock.json server/src server/scripts web shared \
  | "$SSH" -p "$PORT" "$HOST" 'set -e
      tar xzf - -C /opt/lunapad
      cd /opt/lunapad/server && npm ci --omit=dev --no-audit --no-fund --loglevel=error
      sudo systemctl restart lunapad
      sleep 1; systemctl is-active lunapad && echo deployed'
