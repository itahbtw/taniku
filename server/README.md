# Taniku Server (PHP + MySQL)

Backend untuk akun dan sinkronisasi. Cocok untuk shared hosting seperti
InfinityFree (PHP 8.x + MySQL/MariaDB, tanpa Node.js / SSH).

Sudah dipasang di: **https://taniku.infinityfree.me/** (folder FTP
`/taniku.infinityfree.me/htdocs/`).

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

## Cara pasang di InfinityFree

### 1. Buat domain / subdomain

- Login ke **client area InfinityFree**, buat **Free Domain** atau tambahkan
  domain sendiri, lalu tunggu statuses *Active*.
- Di **cPanel**, aktifkan **SSL Free** supaya API dipanggil lewat `https://`.
- Struktur URL yang dipakai contoh di sini:
  - Website: `https://NAMA-DOMAIN/index.html`
  - API: `https://NAMA-DOMAIN/api/auth.php` dan `.../api/sync.php`

### 2. Buat database

- cPanel → **MySQL Databases** → buat database baru, misalnya `epiz_xxx_taniku`.
- Buat user baru dengan password kuat, lalu **Add User to Database** dengan
  hak **All Privileges**.
- Catat **database hostname** (biasanya `sql###.infinityfree.com`, beda dengan
  host website) — lihat di halaman detail database.

### 3. Import schema

- cPanel → **phpMyAdmin** → pilih database → tab **SQL** → salin isi
  `server/schema.sql` → jalankan.

### 4. Isi konfigurasi

Salin `server/api/config.example.php` menjadi `server/api/config.php`, lalu edit file hasil salinan itu:

```php
'db_host' => 'sql123.infinityfree.com',
'db_name' => 'epiz_xxx_taniku',
'db_user' => 'epiz_xxx',
'db_pass' => 'password-kamu',
```

Lalu pada `allowed_origins`, ganti placeholder dengan domain aslimu dan
tambahkan domain lain yang dipakai, misalnya:

```php
'allowed_origins' => [
    'https://appassets.androidplatform.net', // WebView Android (wajib)
    'https://namadomain.infinityfreeapp.com',
],
'site_url' => 'https://namadomain.infinityfreeapp.com/',
```

`site_url` dipakai untuk tautan verifikasi dan reset kata sandi di email.

> Jangan commit file ini jika berisi password. Ia sudah masuk `.gitignore`.

### 5. Upload

Upload lewat cPanel → **File Manager** (atau FTP):

- `index.html`, `styles.css`, `app.js`, `chart.umd.min.js`, `manifest.json`,
  `sw.js`, `favicon.svg`, `favicon.png`, `icon-192.png`, `icon-512.png` dari
  root repo → `htdocs/`
- `server/version.json` → `htdocs/version.json`
- `server/root.htaccess` → `htdocs/.htaccess`
- seluruh isi `server/api/` (termasuk `config.php`) → `htdocs/api/`

Setelah itu buka `https://NAMA-DOMAIN/` di browser. Halaman pendaftaran akan
muncul saat pertama kali dibuka.

### 6. Arahkan APK ke server yang sama

Edit `app/src/main/res/values/strings.xml`:

```xml
<string name="api_base_url">https://NAMA-DOMAIN/api</string>
```

Lalu build ulang APK. Versi website dan APK memakai `index.html` yang sama,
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
- Token login disimpan ter-hash di database dan berlaku 30 hari. Karena
  InfinityFree membuang header `Authorization`, token dikirim lewat header
  `X-Taniku-Token` (header `Authorization` tetap dikirim sebagai cadangan).

## Verifikasi email & SMTP

Pendaftaran baru memerlukan konfirmasi password dan verifikasi email. `mail()`
tidak bisa dipakai di InfinityFree free, jadi kirim email memakai SMTP eksternal
(contoh: Brevo). Isi di `config.php`:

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
> dari MySQL, karena timezone keduanya bisa berbeda di InfinityFree.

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

## Batasan penting InfinityFree

InfinityFree free hosting punya *browser security system* (`__test` / `aes.js`)
yang **tidak bisa dimatikan**. Dampaknya:

- API hanya bisa dipanggil dari halaman yang **sama domainnya** dengan API.
- AJAX lintas domain dan HTTP client dari aplikasi native diblokir.

Karena itu APK memuat `https://taniku.infinityfree.me/` langsung di WebView.
Jika offline saat pertama dibuka, APK memakai `index.html` dari aset lokal dan
akan membuka versi online lagi saat koneksi kembali. Data tetap tersimpan di
`localStorage` dan tersinkron saat halaman online.

Jika ingin APK benar-benar offline-first dengan API lintas domain, perlu
hosting yang tidak memakai challenge ini (atau hosting premium / VPS).

## Catatan keamanan

- Aktifkan SSL dan selalu pakai `https://`.
- Registrasi terbuka sesuai permintaan. Jika ingin ditutup, hapus `case
  'register'` di `auth.php` atau tambahkan kode undangan.
- Batasi akses phpMyAdmin dan jangan simpan cadangan JSON di folder publik.

## Deploy otomatis dari GitHub (opsional)

Workflow `.github/workflows/deploy.yml` (manual, lewat **Actions → Deploy
Taniku ke InfinityFree → Run workflow**) akan meng-upload `index.html`,
`styles.css`, `app.js`, `manifest.json`, `sw.js`, ikon, dan folder `api/`.
Tambahkan repository secrets berikut di GitHub → **Settings → Secrets and
variables → Actions → New repository secret**:

| Secret | Isi contoh |
| --- | --- |
| `FTP_SERVER` | `ftpupload.net` |
| `FTP_USERNAME` | `epiz_xxxxxxx` |
| `FTP_PASSWORD` | password FTP cPanel |
| `DB_HOST` | `sql123.infinityfree.com` |
| `DB_NAME` | `epiz_xxxxxxx_taniku` |
| `DB_USER` | `epiz_xxxxxxx` |
| `DB_PASS` | password database |
| `SITE_DOMAIN` | `namadomain.infinityfreeapp.com` |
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
