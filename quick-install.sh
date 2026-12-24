#!/usr/bin/env bash
# POS Kasir Pintar UMKM - Point of Sale
# Created by Cyber004
#
# Instal / update di STB atau server Linux cukup satu perintah:
#   sudo bash quick-install.sh
#
# Aman dijalankan berulang (update): database, .env, password, dan
# pengaturan toko tidak ditimpa. Sebelum mengubah apa pun, database
# dan .env dicadangkan ke folder backups/.
set -euo pipefail

APP_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$APP_DIR"
SERVICE_NAME="pembukuan-warung"
DEFAULT_PORT=5000
CREATED_PASSWORD=""
BACKUP_DIR=""

log() { echo "[POS] $*"; }
fail() { echo "[POS] GAGAL: $*" >&2; exit 1; }

# ---------- rollback bila gagal di tengah ----------
rollback() {
  if [ -n "$BACKUP_DIR" ] && [ -d "$BACKUP_DIR" ]; then
    log "Mengembalikan database dan .env dari cadangan $BACKUP_DIR"
    [ -f "$BACKUP_DIR/database.db" ] && cp -f "$BACKUP_DIR/database.db" database.db || true
    [ -f "$BACKUP_DIR/.env" ] && cp -f "$BACKUP_DIR/.env" .env || true
  fi
}
trap 'rc=$?; if [ $rc -ne 0 ]; then rollback; fi; exit $rc' EXIT

# ---------- Node.js 22 bila belum ada / terlalu lama ----------
node_major() {
  command -v node >/dev/null 2>&1 || { echo 0; return; }
  node -p 'process.versions.node.split(".")[0]' 2>/dev/null || echo 0
}
install_node22() {
  local arch tarball url tmp
  case "$(uname -m)" in
    aarch64|arm64) arch="arm64" ;;
    x86_64|amd64) arch="x64" ;;
    *) fail "Arsitektur $(uname -m) belum didukung installer otomatis. Pasang Node.js 22 manual lalu jalankan lagi." ;;
  esac
  tarball="node-v22.14.0-linux-${arch}.tar.xz"
  url="https://nodejs.org/dist/v22.14.0/${tarball}"
  tmp="$(mktemp -d)"
  log "Memasang Node.js 22 (${arch})..."
  if command -v curl >/dev/null 2>&1; then
    curl -fsSL "$url" -o "$tmp/$tarball" || fail "Unduh Node.js gagal. Periksa internet STB."
    curl -fsSL "https://nodejs.org/dist/v22.14.0/SHASUMS256.txt" -o "$tmp/SHASUMS256.txt" || fail "Unduh checksum Node.js gagal."
  elif command -v wget >/dev/null 2>&1; then
    wget -q "$url" -O "$tmp/$tarball" || fail "Unduh Node.js gagal. Periksa internet STB."
    wget -q "https://nodejs.org/dist/v22.14.0/SHASUMS256.txt" -O "$tmp/SHASUMS256.txt" || fail "Unduh checksum Node.js gagal."
  else
    fail "curl/wget tidak ada. Pasang salah satunya lalu jalankan lagi."
  fi
  (cd "$tmp" && grep " ${tarball}\$" SHASUMS256.txt | sha256sum -c - >/dev/null) \
    || fail "Checksum Node.js tidak cocok, instalasi dibatalkan."
  local prefix="/usr/local"
  [ -w "$prefix" ] || prefix="$HOME/.local"
  mkdir -p "$prefix"
  tar -xJf "$tmp/$tarball" -C "$prefix" --strip-components=1 || fail "Ekstrak Node.js gagal (perlu xz-utils)."
  export PATH="$prefix/bin:$PATH"
  rm -rf "$tmp"
}
if [ "$(node_major)" -lt 20 ]; then
  install_node22
fi
log "Node.js $(node -v)"

# ---------- cadangan sebelum mengubah apa pun ----------
if [ -f database.db ] || [ -f .env ]; then
  BACKUP_DIR="backups/pre-install-$(date +%Y%m%d-%H%M%S)"
  mkdir -p "$BACKUP_DIR"
  [ -f database.db ] && cp -f database.db "$BACKUP_DIR/database.db"
  [ -f .env ] && cp -f .env "$BACKUP_DIR/.env"
  log "Cadangan database dan .env: $BACKUP_DIR"
fi

# ---------- hentikan service lama agar cek port jujur ----------
USE_SYSTEMD=0
if [ "${POS_INSTALL_NO_SYSTEMD:-0}" != "1" ] && command -v systemctl >/dev/null 2>&1 && [ -d /run/systemd/system ]; then
  USE_SYSTEMD=1
  if [ "$(id -u)" -ne 0 ]; then
    fail "Jalankan dengan sudo: sudo bash quick-install.sh"
  fi
  systemctl stop "$SERVICE_NAME" >/dev/null 2>&1 || true
fi
if [ -f .pos.pid ]; then
  kill "$(cat .pos.pid)" >/dev/null 2>&1 || true
  rm -f .pos.pid
  sleep 1
fi

# ---------- port: 5000, geser otomatis bila bentrok ----------
port_free() {
  node -e 'const n=require("net");const s=n.createServer();s.once("error",()=>process.exit(1));s.listen(Number(process.argv[1]),"0.0.0.0",()=>s.close(()=>process.exit(0)))' "$1"
}
read_env_port() {
  [ -f .env ] && sed -n 's/^PORT=//p' .env | tail -1 || true
}
PORT="$(read_env_port)"; PORT="${PORT:-$DEFAULT_PORT}"
if ! port_free "$PORT"; then
  NEW_PORT="$PORT"
  for i in $(seq 1 50); do
    if port_free $((PORT + i)); then NEW_PORT=$((PORT + i)); break; fi
  done
  [ "$NEW_PORT" != "$PORT" ] || fail "Port $PORT sampai $((PORT + 50)) semua terpakai."
  log "Port $PORT terpakai aplikasi lain, memakai port $NEW_PORT"
  PORT="$NEW_PORT"
fi

# ---------- .env: buat sekali, sesudah itu tidak ditimpa ----------
if [ ! -f .env ]; then
  SECRET="$(node -e 'console.log(require("crypto").randomBytes(32).toString("hex"))')"
  cat > .env <<EOF
PORT=$PORT
HOST=0.0.0.0
NODE_ENV=production
SESSION_SECRET=$SECRET
SESSION_TIMEOUT=86400000
POS_RESTART_ON_UPDATE=1
EOF
  chmod 600 .env
  log ".env dibuat (port $PORT, SESSION_SECRET acak)."
else
  CURRENT_PORT="$(read_env_port)"
  if [ "$CURRENT_PORT" != "$PORT" ]; then
    if grep -q '^PORT=' .env; then
      sed -i "s/^PORT=.*/PORT=$PORT/" .env
    else
      echo "PORT=$PORT" >> .env
    fi
    log "Port di .env diperbarui menjadi $PORT (isi lain tidak diubah)."
  else
    log ".env lama dipertahankan apa adanya."
  fi
fi

# ---------- dependensi produksi, coba ulang bila unduhan gagal sesaat ----------
log "Memasang dependensi..."
NPM_LOG="$(mktemp)"
ok=0
for attempt in 1 2 3; do
  if [ -f package-lock.json ]; then
    npm ci --omit=dev --no-audit --no-fund >"$NPM_LOG" 2>&1 && ok=1 && break
  else
    npm install --omit=dev --no-audit --no-fund >"$NPM_LOG" 2>&1 && ok=1 && break
  fi
  log "Percobaan $attempt gagal, mencoba lagi..."
  sleep 3
done
if [ "$ok" != "1" ]; then
  tail -n 30 "$NPM_LOG" >&2
  fail "Instal dependensi gagal sesudah 3 percobaan. Log ringkas di atas."
fi
rm -f "$NPM_LOG"

# ---------- seed aman: admin pertama saja, data lama tidak disentuh ----------
SEED_OUT="$(node src/seed.js)"
CREATED_PASSWORD="$(printf '%s\n' "$SEED_OUT" | sed -n 's/^POS_ADMIN_PASSWORD_CREATED=//p' | tail -1)"

# ---------- jalankan service ----------
if [ "$USE_SYSTEMD" = "1" ]; then
  NODE_BIN="$(command -v node)"
  cat > "/etc/systemd/system/${SERVICE_NAME}.service" <<EOF
[Unit]
Description=POS Kasir Pintar UMKM - Point of Sale (Created by Cyber004)
After=network.target

[Service]
Type=simple
WorkingDirectory=$APP_DIR
EnvironmentFile=$APP_DIR/.env
ExecStart=$NODE_BIN src/server.js
Restart=always
RestartSec=3
User=root

[Install]
WantedBy=multi-user.target
EOF
  systemctl daemon-reload
  systemctl enable "$SERVICE_NAME" >/dev/null 2>&1 || true
  systemctl restart "$SERVICE_NAME"
  log "Service systemd $SERVICE_NAME jalan (otomatis menyala sesudah restart)."
else
  nohup node src/server.js > pos.log 2>&1 &
  echo $! > .pos.pid
  log "Aplikasi jalan di latar belakang (log: pos.log)."
fi

# ---------- health check sampai benar-benar menjawab ----------
healthy=0
for i in $(seq 1 30); do
  if node -e 'const h=require("http");h.get("http://127.0.0.1:"+process.argv[1]+"/health",r=>{r.resume();process.exit(r.statusCode===200?0:1)}).on("error",()=>process.exit(1))' "$PORT"; then
    healthy=1; break
  fi
  sleep 1
done
[ "$healthy" = "1" ] || fail "Aplikasi belum menjawab di port $PORT sesudah 30 detik. Cek log: journalctl -u $SERVICE_NAME -n 50 (atau pos.log)."

LAN_IP="$(hostname -I 2>/dev/null | awk '{print $1}')"; LAN_IP="${LAN_IP:-127.0.0.1}"
echo ""
echo "===================================================="
echo " POS Kasir Pintar UMKM siap dipakai"
echo " Created by Cyber004"
echo " Buka di browser: http://${LAN_IP}:${PORT}"
echo " Username: admin"
if [ -n "$CREATED_PASSWORD" ]; then
  echo " Password admin (catat sekarang, hanya tampil sekali):"
  echo "   $CREATED_PASSWORD"
else
  echo " Password: tetap password lama Anda (tidak diubah)."
fi
echo "===================================================="
trap - EXIT
