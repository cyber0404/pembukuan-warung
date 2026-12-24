// Created by Cyber004
// Seed awal yang aman dijalankan berulang: TIDAK menghapus data apa pun.
// Hanya membuat admin pertama (password acak / dari POS_ADMIN_PASSWORD)
// dan pengaturan awal bila belum ada. Akun kasir dibuat admin lewat
// menu Manajemen User di aplikasi.
const db = require('./db');
const { ensureFirstAdmin } = require('./bootstrapAdmin');

const defaults = {
  store_name: 'Toko Saya',
  store_address: '',
  store_phone: '',
  receipt_footer: 'Terima kasih atas kunjungan Anda\nStruk ini adalah bukti pembayaran sah',
  qris_static_payload: '',
  github_repo_url: 'cyber0404/pembukuan-warung',
  quick_products_mode: 'top_selling',
  quick_products_pinned_ids: '[]',
  wa_gateway_type: 'direct',
  wa_gateway_token: '',
  wa_gateway_url: ''
};
const insert = db.prepare('INSERT OR IGNORE INTO m_settings (key, value) VALUES (?, ?)');
for (const [k, v] of Object.entries(defaults)) insert.run(k, v);

const password = ensureFirstAdmin();
if (password) {
  console.log('Admin pertama dibuat. Username: admin');
  console.log('POS_ADMIN_PASSWORD_CREATED=' + password);
} else {
  console.log('User sudah ada, seed tidak mengubah data.');
}
