# Panduan Pasang & Operasional — POS Kasir Pintar UMKM

Created by Cyber004 · Versi 1.2.0 · Repo: `cyber0404/pembukuan-warung`

## Cara paling mudah: STB / server Linux

```bash
git clone https://github.com/cyber0404/pembukuan-warung.git
cd pembukuan-warung
sudo bash quick-install.sh
```

Installer akan:

1. Memasang Node.js 22 otomatis bila belum ada atau versi di bawah 20 (ARM64 dan x64, checksum diverifikasi).
2. Mencadangkan `database.db` dan `.env` yang sudah ada ke `backups/pre-install-<waktu>/`.
3. Memilih port 5000, atau menggeser otomatis bila bentrok, lalu menyimpannya di `.env`.
4. Membuat `.env` dengan `SESSION_SECRET` acak (hanya bila belum ada; `.env` lama tidak ditimpa).
5. Memasang dependensi produksi saja (`npm ci --omit=dev`), mencoba ulang otomatis bila unduhan gagal sesaat.
6. Membuat admin pertama berpassword acak bila database masih kosong, ditampilkan sekali di akhir instalasi.
7. Menjalankan service systemd `pembukuan-warung` (menyala sendiri sesudah restart) dan health check sampai aplikasi menjawab.

Login pertama: username `admin`, password acak dari installer. Buat akun kasir lewat menu **Manajemen User**.

Perintah service:

```bash
systemctl status pembukuan-warung
systemctl restart pembukuan-warung
journalctl -u pembukuan-warung -n 50
```

## Update

Dari aplikasi: login admin → Pengaturan Toko → Cek → Update Sekarang.
Dari terminal:

```bash
cd pembukuan-warung
git pull
sudo bash quick-install.sh
```

Database, `.env`, password, dan pengaturan toko tidak ditimpa pada kedua cara.

## Manual tanpa installer

Prasyarat Node.js 22 (minimal 20):

```bash
npm install --omit=dev
npm run seed
npm start
```

Aplikasi di `http://localhost:5000`. Bila database kosong, password admin acak tampil sekali di log server.

Mode PM2 (alternatif systemd): `npm run prod` memakai `ecosystem.config.js`, port 5000.

## Akses dari HP kasir

HP dan server harus satu Wi-Fi/LAN. Buka `http://<IP-server>:5000`. Kamera scan barcode di browser HP hanya jalan di HTTPS atau localhost; pilihan:

1. Cloudflare Tunnel + domain sendiri (HTTPS resmi, paling rapi):
   `cloudflared tunnel run --url http://localhost:5000 pos-toko`
2. Flag Chrome HP: `chrome://flags` → "Insecure origins treated as secure" → isi `http://<IP-server>:5000` → Enabled → Relaunch.

## Backup

- Dari aplikasi: Pengaturan Toko → Backup Database (unduh `.db`), Restore untuk memulihkan.
- Installer otomatis mencadangkan ke `backups/` sebelum update.
- Simpan salinan backup di luar STB secara berkala.

## Masalah umum

- **Port bentrok**: installer menggeser port otomatis; alamat final ditampilkan di akhir instalasi dan tersimpan di `.env`.
- **Lupa password admin**: tidak ada password bawaan. Reset lewat database oleh pemilik server, atau pulihkan dari backup. Jaga password acak dari installer baik-baik.
- **Aplikasi tidak menjawab**: `journalctl -u pembukuan-warung -n 50`, periksa port di `.env`.

Created by Cyber004
