# POS Kasir Pintar UMKM — Point of Sale

**Created by Cyber004** · Versi 1.2.0

Aplikasi kasir (Point of Sale) terpusat untuk toko kelontong, retail, dan grosir skala kecil–menengah. Berjalan mandiri (self-hosted) di STB/server lokal/PC toko, diakses dari laptop, tablet, dan HP lewat Wi-Fi/LAN yang sama. Database SQLite ringan, tanpa biaya bulanan.

## Fitur

- **Kasir pintar**: multi-satuan (Pcs/Pak/Dus dengan konversi), harga grosir bertingkat, diskon per transaksi, tahan & panggil keranjang, shortcut keyboard, scan barcode kamera HP.
- **QRIS dinamis**: QRIS statis merchant toko diubah otomatis menjadi QRIS dinamis sesuai nominal belanja (standar EMVCo), tampil layar penuh untuk di-scan pembeli.
- **Pembayaran**: tunai (kalkulator uang cepat + kembalian), QRIS, dan tempo/bon.
- **Stok**: import/export Excel (.xlsx/.csv) + template, stok opname, stok masuk dari supplier, label barcode produk.
- **Pembukuan**: piutang pelanggan + cicilan, hutang toko ke supplier + pelunasan, buku kas & shift (Z-Report), laporan laba-rugi, retur penjualan, poin loyalitas.
- **Riwayat penjualan**: filter tanggal/kata kunci/status, cetak ulang struk, void transaksi oleh admin dengan pemulihan stok otomatis, ekspor CSV.
- **Cetak struk thermal** 58mm/80mm: RawBT Android, Bluetooth langsung dari HP, dan printer biasa.
- **Manajemen User & Karyawan**: terbuka permanen untuk admin, tanpa kode apa pun. Admin membuat akun kasir dan mengatur hak akses.
- **Keamanan**: password hash PBKDF2 salt unik per user, rate limiting login, token sesi 256-bit, **password admin acak saat instalasi** (tidak ada password bawaan).
- **Backup & restore** database 1 klik dari menu Pengaturan, dengan validasi dan cadangan pengaman otomatis.
- **Update dari dalam aplikasi** (menu Pengaturan Toko): mengambil versi baru dari `cyber0404/pembukuan-warung`, dengan backup dan rollback; database, `.env`, dan pengaturan toko tidak ditimpa.
- **PWA**: bisa di-install ke layar utama HP/desktop. Source Android (`android-app/`, package `com.cyber004.pos`) dan desktop Electron (`desktop/`) disertakan untuk dibangun sendiri.

## Instal di STB / Server Linux (paling mudah)

Satu perintah sesudah clone. Installer memasang Node.js 22 otomatis bila belum ada/terlalu lama, memasang dependensi, membuat `.env` dan database awal, membuat password admin acak, menjalankan service systemd (menyala sendiri sesudah restart), dan memeriksa aplikasi benar-benar menjawab. Port bawaan **5000**; bila bentrok dengan aplikasi lain, port digeser otomatis dan tersimpan.

```bash
git clone https://github.com/cyber0404/pembukuan-warung.git
cd pembukuan-warung
sudo bash quick-install.sh
```

Selesai. Buka alamat yang ditampilkan installer, contoh `http://192.168.1.100:5000`, lalu login:

- Username: `admin`
- Password: password acak yang ditampilkan installer **sekali** di akhir instalasi — catat dan simpan baik-baik.

Sesudah login pertama: ganti nama/alamat toko dan isi QRIS statis toko sendiri di **Pengaturan Toko**, lalu buat akun kasir di **Manajemen User**.

## Update

Cara 1 — dari dalam aplikasi: login admin → Pengaturan Toko → **Cek** → **Update Sekarang** bila ada versi baru.

Cara 2 — dari terminal STB:

```bash
cd pembukuan-warung
git pull
sudo bash quick-install.sh
```

Keduanya aman: database, `.env`, password, dan pengaturan toko tidak ditimpa. Installer mencadangkan database dan `.env` ke folder `backups/` sebelum mengubah apa pun, dan mengembalikannya bila instalasi gagal di tengah.

## APK Android

APK Android (package `com.cyber004.pos`, minimal Android 7) dibuat **otomatis oleh GitHub Actions** dari source `android-app/` setiap ada perubahan Android di branch `main`, dan hasil build yang lolos pemeriksaan branding diterbitkan sebagai asset Release:

**[Unduh APK di halaman Release](https://github.com/cyber0404/pembukuan-warung/releases)** — cari file `Pembukuan-Warung-v1.2.0-Cyber004.apk` pada Release **v1.2.0**.

Catatan jujur: APK baru tersedia sesudah build pertama di GitHub Actions terbukti berhasil. Bila halaman Release masih kosong, berarti build belum selesai atau gagal — statusnya bisa dilihat di tab **Actions** repo ini. Saat pertama dibuka, APK meminta alamat server Pembukuan Warung Anda (contoh `http://192.168.1.100:5000`), jadi servernya harus sudah jalan dan HP berada di jaringan yang sama.

## Menjalankan manual (tanpa installer)

Prasyarat: Node.js 22 (minimal 20).

```bash
npm install --omit=dev
npm run seed     # hanya membuat admin pertama + pengaturan awal, data lama tidak dihapus
npm start        # http://localhost:5000
```

Bila database masih kosong dan server dijalankan langsung (`npm start`), admin pertama dibuat otomatis dengan password acak yang ditampilkan sekali di log server. Tidak ada password bawaan yang bisa ditebak.

Data demo untuk pengujian saja (menghapus seluruh data, password acak ditampilkan di log):

```bash
POS_DEMO_RESET=1 npm run seed:demo
```

## Konfigurasi

File `.env` (dibuat installer, jangan di-commit ke Git):

| Kunci | Arti | Bawaan |
|---|---|---|
| `PORT` | Port server | `5000` |
| `HOST` | Alamat bind | `0.0.0.0` |
| `SESSION_SECRET` | Rahasia sesi, acak per instalasi | dibuat installer |
| `SESSION_TIMEOUT` | Masa sesi (ms) | `86400000` (24 jam) |
| `POS_RESTART_ON_UPDATE` | `1` bila di bawah systemd/PM2 agar update dari aplikasi me-restart service | `1` dari installer |

Template contoh ada di `env.example.txt`.

## Catatan kamera & HTTPS

Browser HP hanya mengizinkan kamera (scan barcode) di HTTPS atau `localhost`. Untuk akses LAN biasa, gunakan Cloudflare Tunnel dengan domain sendiri, atau aktifkan flag Chrome `Insecure origins treated as secure` untuk alamat server POS. Detail di [DEPLOYMENT.md](DEPLOYMENT.md).

## Dokumen lain

- [DEPLOYMENT.md](DEPLOYMENT.md) — panduan pasang & operasional
- [SECURITY.md](SECURITY.md) — panduan keamanan
- [SCRIPTS.md](SCRIPTS.md) — perintah npm yang tersedia
- [CHANGELOG.md](CHANGELOG.md) — riwayat versi

## Lisensi

Repo ini tidak menyertakan file LICENSE. README versi sebelumnya menyebut lisensi MIT, tetapi dokumen lisensinya tidak ditemukan di dalam repo, jadi status lisensi dinyatakan apa adanya dan tidak dikarang. Penggunaan dan modifikasi kode ini oleh Cyber004 berdasarkan izin pemilik kode sebelumnya menurut pernyataan Imam.

---

POS Kasir Pintar UMKM — Point of Sale · Created by Cyber004
