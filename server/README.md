# Taniku Server (PHP + MySQL)

Backend untuk akun dan sinkronisasi. Cocok untuk shared hosting seperti
alwaysdata (PHP 8.x + MySQL/MariaDB, dengan akses SSH/SFTP).

Sudah dipasang di: **https://taniku.alwaysdata.net/** (document root
`/home/taniku/www/`).

## Isi folder

```
server/
  schema.sql          -> struktur tabel (jalankan sekali di phpMyAdmin)
  api/
    config.example.php -> template kredensial + daftar origin
    config.php         -> salinan template yang sudah diisi (JANGAN commit)
    bootstrap.php     -> CORS, koneksi PDO, helper
    auth.php          -> daftar, masuk, keluar, cek sesi
    sync.php          -> tarik data + simpan data (merge per catatan)
    .htaccess         -> blok akses langsung ke config.php / bootstrap.php
```

## Cara pasang di alwaysdata

### 1. Siapkan akun / subdomain

- Buat akun di **alwaysdata**; subdomain otomatis berbentuk
  `NAMA-AKUN.alwaysdata.net`.
- SSL untuk `*.alwaysdata.net` sudah disediakan.
- Struktur URL yang dipakai:
  - Website: `https://taniku.alwaysdata.net/`
  - API: `https://taniku.alwaysdata.net/api/auth.php` dan `.../api/sync.php`

### 2. Buat database

- Login ke panel alwaysdata → **Databases → MySQL** → tambahkan database,
  misalnya `taniku_app`.
- User database default adalah nama akun (`taniku`) dengan password akun.
- Host database: `mysql-taniku.alwaysdata.net`.

### 3. Import schema

Lewat SSH atau phpMyAdmin:

```bash
mariadb -h mysql-taniku.alwaysdata.net -u taniku -p taniku_app < server/schema.sql
```

### 4. Isi konfigurasi

Salin `server/api/config.example.php` menjadi `server/api/config.php`, lalu edit:

```php
'db_host' => 'mysql-taniku.alwaysdata.net',
'db_name' => 'taniku_app',
'db_user' => 'taniku',
'db_pass' => 'password-kamu',
```

Pada `allowed_origins`, ganti placeholder dengan domain aslimu:

```php
'allowed_origins' => [
    'https://appassets.androidplatform.net', // WebView Android (wajib)
    'https://taniku.alwaysdata.net',
],
'site_url' => 'https://taniku.alwaysdata.net/',
```

`site_url` dipakai untuk tautan verifikasi dan reset kata sandi di email.

> Jangan commit file ini jika berisi password. Ia sudah masuk `.gitignore`.

### 5. Upload

Upload ke `~/www/` lewat SFTP/SSH (`ssh-taniku.alwaysdata.net`) atau FTPS
(`ftp-taniku.alwaysdata.net`, port 990):

- dari folder `web/`: `index.html`, `styles.css`, `app.js`, `chart.umd.min.js`, `manifest.json`,
  `sw.js`, `favicon.svg`, `favicon.png`, `icon-192.png`, `icon-512.png`
- `server/version.json`
- `server/root.htaccess` → `.htaccess`
- seluruh isi `server/api/` (termasuk `config.php`) → `api/`

Setelah itu buka `https://taniku.alwaysdata.net/`. Halaman pendaftaran akan
muncul saat pertama kali dibuka.

### 6. Arahkan APK ke server yang sama

Edit nilai default di `app/build.gradle.kts` (atau bangun dengan
`-PtanikuApiBase=https://taniku.alwaysdata.net/api`):

```kotlin
val apiBase = "https://taniku.alwaysdata.net/api"
buildConfigField("String", "SITE_URL", "\"https://taniku.alwaysdata.net/\"")
```

Lalu build ulang APK. Versi website dan APK memakai alamat API yang sama,
jadi fitur dan tampilannya selalu selaras.

## Cara kerja sinkronisasi

- Setiap catatan (lahan, musim, aktivitas, panen) punya metadata `{u, d}`:
  `u` = waktu terakhir diubah (ms), `d` = 1 jika dihapus (tombstone).
- ID baru dibuat dari waktu + angka acak supaya tidak bentrok antar perangkat
  yang sama-sama offline.
- Saat sinkron: client menarik data server, menggabungkan per catatan
  (yang lebih baru menang; penghapusan ikut digabung), lalu mengirim hasilnya
  dengan nomor versi. Jika ada perangkat lain mengirim bersamaan, server
  menolak (`409`) dan client mengulang penggabungan otomatis.
- Token login disimpan ter-hash di database dan berlaku 30 hari. Token
  dikirim lewat header `X-Taniku-Token` agar kompatibel dengan shared hosting
  yang membuang header `Authorization` (header `Authorization` tetap dikirim
  sebagai cadangan).

## Verifikasi email & SMTP

Pendaftaran baru memerlukan konfirmasi password dan verifikasi email. Karena
`mail()` sering tidak bisa dipakai di shared hosting, kirim email memakai SMTP
eksternal (contoh: Brevo). Isi di `config.php`:

```php
'smtp_host' => 'smtp-relay.brevo.com',
'smtp_port' => 587,
'smtp_user' => 'login-smtp',
'smtp_pass' => 'smtp-key',
'smtp_from' => 'email-yang-sudah-diverifikasi-di-Brevo',
```

Di Brevo: buat SMTP key, lalu **Settings → Senders, domains, IPs → Add sender**
dengan alamat email yang bisa kamu terima, dan konfirmasi lewat email. Jangan
aktifkan *Block unauthorized IP addresses* kecuali IP keluar server sudah
didaftarkan (IP shared hosting bisa berubah).

Alur: daftar → email berisi tautan `?verify=...` → klik → akun aktif → login.
Akun belum terverifikasi tidak bisa login atau sinkronisasi. Tautan berlaku 24
jam dan bisa diminta kirim ulang (maksimal tiap 60 detik).

> Semua perhitungan masa berlaku memakai waktu PHP (`date()`), bukan `NOW()`
> dari MySQL, karena timezone keduanya bisa berbeda.

## Format sinkronisasi

Sinkron sekarang **inkremental**: client hanya mengirim `changes` berisi
catatan yang berubah sejak `baseVersion`.

```json
{
  "baseVersion": 3,
  "deviceId": "abc123",
  "changes": [
    {
      "uid": "lahan:12",
      "key": "lahan",
      "id": 12,
      "d": 0,
      "rec": { "id": 12, "nama": "Kebun", "luas": 1000 },
      "f": { "nama": 1700000000000, "luas": 1700000000000 }
    }
  ]
}
```

Server yang menetapkan `u`/`f` baru memakai `serverTime * 1000`, jadi jam
perangkat tidak dipakai sebagai wasit. `f` menyimpan versi per field, sehingga
perubahan di field berbeda dari dua perangkat bisa digabung. `d = 1` adalah
tombstone beserta salinan `rec` untuk fitur Tempat Sampah.

Token akses bisa diperbarui lewat `action: refresh` dengan `refreshToken`.
Login/register/forgot/resend dibatasi lewat tabel `rate_limits`.
Hapus akun bersifat soft-delete (`deleted_at`, `delete_after`) dan dibersihkan
setelah 30 hari.

## Akun: reset password & pengaturan

Endpoint `api/auth.php` juga menyediakan:

- `forgot` — kirim tautan reset (berlaku 1 jam) lewat SMTP yang sama.
- `reset` — ganti kata sandi memakai token dari tautan; semua sesi dicabut.
- `change_password` — butuh kata sandi lama (harus login).
- `change_email` — butuh kata sandi; email baru harus diverifikasi ulang.
- `logout_all` — cabut token semua perangkat.
- `delete_account` — butuh kata sandi dan konfirmasi teks `hapus akun`;
  data cloud ikut terhapus karena FK `ON DELETE CASCADE`.

Kolom `reset_token` dan `reset_expires` ditambahkan ke tabel `users`
(migration sudah dijalankan di server yang aktif).

## Catatan alwaysdata

alwaysdata tidak memakai challenge `aes.js`, jadi API bisa dipanggil langsung
oleh APK native maupun browser. Akses SSH/SFTP juga tersedia untuk deployment
dan import database.

## Catatan keamanan

- Aktifkan SSL dan selalu pakai `https://`.
- Registrasi terbuka sesuai permintaan. Jika ingin ditutup, hapus `case
  'register'` di `auth.php` atau tambahkan kode undangan.
- Batasi akses phpMyAdmin dan jangan simpan cadangan JSON di folder publik.

## Deploy otomatis dari GitHub (opsional)

Workflow `.github/workflows/deploy.yml` (manual, lewat **Actions → Deploy
Taniku ke alwaysdata → Run workflow**) meng-upload website, gambar, dan folder
`api/` lewat SSH/rsync. Tambahkan repository secrets berikut di GitHub →
**Settings → Secrets and variables → Actions**:

| Secret | Isi |
| --- | --- |
| `ALWAYSDATA_SSH_KEY` | private key SSH untuk deploy |
| `ALWAYSDATA_USER` | `taniku` |
| `DB_HOST` | `mysql-taniku.alwaysdata.net` |
| `DB_NAME` | `taniku_app` |
| `DB_USER` | `taniku` |
| `DB_PASS` | password database |
| `SITE_DOMAIN` | `taniku.alwaysdata.net` |
| `SMTP_HOST` | `smtp-relay.brevo.com` |
| `SMTP_PORT` | `587` |
| `SMTP_USER` | login SMTP |
| `SMTP_PASS` | SMTP key |
| `SMTP_FROM` | email pengirim yang sudah diverifikasi |

Workflow membuat `api/config.php` dari secrets tersebut lewat
`scripts/write-config.php`, jadi file dengan password tidak pernah masuk ke
repository.

## Uji cepat API

```bash
curl -X POST https://NAMA-DOMAIN/api/auth.php \
  -H 'Content-Type: application/json' \
  -d '{"action":"register","email":"aku@contoh.com","password":"rahasia123"}'

curl https://NAMA-DOMAIN/api/sync.php \
  -H 'Authorization: Bearer <token-dari-hasil-atas>'
```
