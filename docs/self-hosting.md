# Running your own Lunapad server

The server is one Node.js program. It keeps notes in a SQLite file and serves the web app. These steps
assume a Linux VPS with nginx, and no Docker.

## 1. Google sign-in

In [Google Cloud Console](https://console.cloud.google.com/), in a project of your own:

1. **APIs & Services → OAuth consent screen**: set it up as *External*. While it's in *Testing*, add every account
   that will sign in as a *test user*.
2. **APIs & Services → Credentials → Create credentials → OAuth client ID**:
   - **Web application**. Authorized JavaScript origins: `https://your.domain`. Copy its **client ID**:
     the server and the Android app both use this one.
   - **Android**, package `com.lunapad`, with the SHA-1 of the key that signs your APK
     (`keytool -list -v -keystore your.jks`). Make a second Android client for the debug key if you run debug builds.
     Nothing from these is copied anywhere; they only let the app ask Google for sign-in.

## 2. The server

```sh
# Node 20 or newer
curl -fsSL https://deb.nodesource.com/setup_22.x | sudo bash - && sudo apt-get install -y nodejs

sudo useradd --system --home /var/lib/lunapad --shell /usr/sbin/nologin lunapad
sudo mkdir -p /opt/lunapad /var/lib/lunapad /etc/lunapad
sudo chown lunapad:lunapad /var/lib/lunapad

sudo cp server/.env.example /etc/lunapad/lunapad.env   # then edit it: domain, client ID, allowed emails
sudo chmod 600 /etc/lunapad/lunapad.env

sudo cp deploy/lunapad.service deploy/lunapad-backup.service deploy/lunapad-backup.timer /etc/systemd/system/
sudo systemctl daemon-reload
sudo systemctl enable lunapad lunapad-backup.timer
```

Then, from your computer, copy the code over and start it: `deploy/deploy.sh user@host [ssh-port]`.
The same command ships later updates.

## 3. nginx and HTTPS

```sh
sudo cp deploy/nginx-luna.conf /etc/nginx/sites-available/your.domain   # edit server_name
sudo ln -s /etc/nginx/sites-available/your.domain /etc/nginx/sites-enabled/
sudo nginx -t && sudo systemctl reload nginx
sudo certbot --nginx -d your.domain
```

Open `https://your.domain`, sign in, and in the Android app use **Start → Synchronize…**.
Build the app with `lunapad.googleClientId` and `lunapad.syncUrl` in `local.properties`.

## Updating

From your computer, in the repo (after `git pull`):

```sh
deploy/deploy.sh user@host [ssh-port]
# Git Bash on Windows, with your key in the Windows ssh-agent:
SSH=/c/Windows/System32/OpenSSH/ssh.exe deploy/deploy.sh user@host [ssh-port]
```

It copies `server/`, `web/` and `shared/` to `/opt/lunapad`, installs packages and restarts the service.
Your notes, settings and backups are not touched. Without `--allow-restart` at setup it needs a terminal
for the sudo password: then copy the files the same way and run `sudo systemctl restart lunapad` on the server.

Or on the server itself, from a fresh copy of the repo:

```sh
git clone https://github.com/AYJAYY/lunapad.git ~/lunapad-src   # or: cd ~/lunapad-src && git pull
cp -r ~/lunapad-src/server/src ~/lunapad-src/server/scripts ~/lunapad-src/server/package*.json /opt/lunapad/server/
cp -r ~/lunapad-src/web ~/lunapad-src/shared /opt/lunapad/
cd /opt/lunapad/server && npm ci --omit=dev && sudo systemctl restart lunapad
```

## Looking after it

- Logs: `journalctl -u lunapad -f`
- Backups: one copy a night in `/var/lib/lunapad/backups`, 14 kept. Run one now with `sudo systemctl start lunapad-backup`.
- Allow another account: add it to `ALLOWED_EMAILS` and `sudo systemctl restart lunapad`.
