# Panduan Keamanan — POS Kasir Pintar UMKM

Created by Cyber004 · Versi 1.2.0

## Password

- Tidak ada password bawaan. Admin pertama dibuat dengan password acak saat instalasi, ditampilkan sekali oleh installer (atau sekali di log server bila dijalankan manual dengan database kosong).
- Akun kasir dibuat admin lewat menu Manajemen User; beri password berbeda tiap orang.
- Password disimpan sebagai hash PBKDF2 (100.000 iterasi, salt unik per user).
- Login dibatasi 5 percobaan gagal per 15 menit per IP.
- Token sesi 256-bit, kedaluwarsa 24 jam (diatur `SESSION_TIMEOUT`).

## Rahasia yang tidak boleh bocor

- File `.env` berisi `SESSION_SECRET`: jangan di-commit, jangan dibagikan.
- Token gateway WhatsApp hanya tampil untuk admin dan tidak dikirim ke kasir.
- `database.db` berisi seluruh data toko dan hash password: backup simpan di tempat aman, jangan upload ke repo publik.
- Payload QRIS statis toko diisi sendiri di Pengaturan Toko; bawaan aplikasi kosong.

## Akses jaringan

- Server mendengarkan `0.0.0.0:5000` agar HP kasir di LAN bisa masuk. Jangan membuka port ini langsung ke internet tanpa HTTPS dan perlindungan tambahan; gunakan Cloudflare Tunnel/domain sendiri bila perlu akses luar.
- Endpoint data wajib login; menu admin (laporan, pengaturan, manajemen user, backup/restore, update) hanya untuk role ADMIN dan diperiksa di server, bukan hanya disembunyikan di tampilan.
- Update dari aplikasi hanya bisa dijalankan admin dan hanya mengambil dari repo resmi `cyber0404/pembukuan-warung`.

## Checklist sesudah instal

- [ ] Password admin acak dicatat dan disimpan aman
- [ ] Nama/alamat toko dan QRIS statis toko sendiri sudah diisi
- [ ] Akun kasir dibuat dengan password masing-masing
- [ ] Backup database pertama diunduh dan disimpan di luar STB
- [ ] Port 5000 tidak terbuka langsung ke internet

Created by Cyber004
