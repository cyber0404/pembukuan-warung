// Created by Cyber004
// Membuat akun admin pertama HANYA bila belum ada user sama sekali.
// Password: dari POS_ADMIN_PASSWORD bila diisi installer, selain itu acak
// dan ditampilkan sekali di log. Tidak ada password bawaan yang diketahui.
const crypto = require('crypto');
const db = require('./db');

function hashPassword(password) {
  const salt = crypto.randomBytes(16).toString('hex');
  const hash = crypto.pbkdf2Sync(password, salt, 100000, 64, 'sha512').toString('hex');
  return { hash, salt };
}

function randomPassword() {
  // 16 karakter mudah dibaca, tanpa karakter membingungkan
  const chars = 'ABCDEFGHJKLMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz23456789';
  const bytes = crypto.randomBytes(16);
  return Array.from(bytes, (b) => chars[b % chars.length]).join('');
}

// Mengembalikan password yang baru dibuat, atau null bila user sudah ada.
function ensureFirstAdmin() {
  const count = db.prepare('SELECT COUNT(*) AS c FROM m_users').get().c;
  if (count > 0) return null;
  const password = process.env.POS_ADMIN_PASSWORD || randomPassword();
  const { hash, salt } = hashPassword(password);
  db.prepare("INSERT INTO m_users (username, password, salt, name, role) VALUES ('admin', ?, ?, 'Administrator Toko', 'ADMIN')")
    .run(hash, salt);
  return password;
}

module.exports = { ensureFirstAdmin, hashPassword, randomPassword };
