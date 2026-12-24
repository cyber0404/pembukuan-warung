# Perintah npm — POS Kasir Pintar UMKM

Created by Cyber004 · Versi 1.2.0 · Node.js 22 (minimal 20) · Port bawaan 5000

| Perintah | Kegunaan |
|---|---|
| `sudo bash quick-install.sh` | Instal/update STB satu perintah (systemd, health check, password admin acak) |
| `npm start` | Jalankan server di `http://localhost:5000` |
| `npm run seed` | Buat admin pertama + pengaturan awal. Aman berulang, data lama tidak dihapus |
| `POS_DEMO_RESET=1 npm run seed:demo` | Isi data demo untuk pengujian. Menghapus seluruh data, password acak tampil di log |
| `npm run migrate` | Migrasi user lama ke salt per-user (interaktif) |
| `npm run health` | Cek `GET /health` di port dari `.env`/`PORT` (bawaan 5000) |
| `npm run prod` | Jalankan dengan PM2 (`ecosystem.config.js`, port 5000) |
| `npm run prod:stop` / `prod:restart` / `prod:logs` | Kelola proses PM2 `pembukuan-warung` |
| `npm run db:vacuum` / `db:optimize` | Perawatan database SQLite |
| `npm run test:hash -- <password>` | Hitung hash PBKDF2 untuk keperluan manual |
| `npm run desktop` | Jalankan mode desktop Electron (perlu `npm install` penuh) |
| `npm run build:win` / `build:portable` / `build:all` | Bangun installer/portable Windows dengan electron-builder |

Catatan:

- Instalasi server cukup dependensi produksi: `npm install --omit=dev`. Electron hanya untuk mode desktop.
- Tidak ada password bawaan di perintah mana pun; seed dan boot pertama membuat password acak dan menampilkannya sekali.

Created by Cyber004
