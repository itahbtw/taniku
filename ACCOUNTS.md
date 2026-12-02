# Taniku — Akun & Integrasi (NON-SECRET)

> File ini **tidak berisi password, token, key, atau kredensial rahasia**.
> Rahasia disimpan di file ter-gitignore / env / keyring. Model lain yang mengerjakan
> harus membaca konfigurasi lokal; jangan commit secret ke repo.

Repo: `itahbtw/taniku` (GitHub). App Android `com.taniku.app`. Web + app WebView.

---

## InfinityFree (hosting website + backend PHP/MySQL)

**Domain / URL**
- Site: `https://taniku.infinityfree.me/`
- API base: `https://taniku.infinityfree.me/api/` (`/api/auth.php`, `/api/sync.php`, `/api/bootstrap.php`, `/api/config.php`)
- APK remote `taniku.apk` juga di host; website `https://taniku.infinityfree.me/`
- HTTP + HTTPS; origin `https://appassets.androidplatform.net` (app offline fallback asset host)
- **`X-Taniku-Token`** dipakai karena InfinityFree **menghapus header `Authorization`**
- **InfinityFree bot protection**: halaman HTML + `/aes.js`, AES challenge, cookie `__test`, retry `?i=1`
- **SMTP blokir** InfinityFree → email pakai **Brevo SMTP** (di bawah)

**FTP / deploy web**
- FTP host: `ftp.infinityfree.com` (Pure-FTPd, port 21, non-anonymous)
- remote dir `taniku.infinityfree.me/htdocs/`, `/api/`, `/assets/`
- deploy file via `curl --user "$U" -T file "$B/..."` atau `ftp`
- **`config.php` ada di `taniku.infinityfree.me/htdocs/api/config.php`** server, tidak di repo

**Database (MySQL/MariaDB)**
- host `sql202.infinityfree.com`
- db `if0_43491565_taniku`
- user `if0_43491565`
- **DB password di `server/api/config.php`** (gitignored), tidak dicantum
- schema `server/schema.sql`; `rate_limits`, `taniku_data`, `sessions`, `users`; `deleted_at`, `delete_after` 30 hari

**Akun InfinityFree**
- panel login user `if0_43491565` (username dashboard); password **tidak dicantum**
- FTP user `if0_43491565`; password **tidak dicantum**
- email/support akun `tanikuapp@gmail.com` (kamu); password email **tidak dicantum**

**Rahasia disimpan di**
- `server/api/config.php` (gitignored; disalin dari `server/config.example.php`) berisi `db_*`, `smtp_*`, `allowed_origins`, `token_ttl`, `max_payload_bytes`
- `config.php` **tidak boleh di repo**; `.htaccess` memblokir akses

---

## Brevo (email verification & password reset)

- SMTP host `smtp-relay.brevo.com`, port `587`, TLS
- SMTP user `c5aa0d001@smtp-brevo.com` (Brevo SMTP login), password **`smtp_pass` di `config.php`, tidak dicantum**
- From `tanikuapp@gmail.com` (sender terverifikasi), `smtp_from`
- email `tanikuapp@gmail.com` akun pengirim; password email **tidak dicantum**
- dipakai untuk verifikasi email, reset kata sandi, verify/resend
- `smtp_host/port/user/pass/from` di `config.php`

---

## GitHub

- repo `https://github.com/itahbtw/taniku`, owner `itahbtw`, default `main`
- SSH key `id_ed25519_taniku` untuk push, `GIT_SSH_COMMAND`, user `itah`, email `103980435+itahbtw@users.noreply.github.com` commit
- **GitHub token** `gh auth` keyring (`gh auth login`), tidak dicantum; **SSH key privat** `~/.ssh/id_ed25519_taniku`, tidak dicantum
- **GitHub CLI** `gh`, repo `itahbtw/taniku`, `gh auth status`
- Release **`v1.0.0`** Latest, `versionCode=1`, `versionName=1.0.0`, asset `taniku-1.0.0.apk`, workflow `.github/workflows/release.yml` `workflow_dispatch` + tag `v*`, `contents: write`
- `apkUrl` version.json → `releases/download/v1.0.0/taniku-1.0.0.apk`
- CI `.github/workflows/ci.yml`, `release.yml`, `deploy.yml`; Actions secrets **FTP/DB/GIT/SMTP** disimpan GitHub secrets, tidak dicantum

---

## Android (Waydroid + build)

- app `com.taniku.app`, minSdk 24, targetSdk 36, compileSdk 37, `versionCode=1`, `versionName=1.0.0`
- WebView `webView`, `TanikuAndroid` bridge `saveState/loadState/removeState`, SharedPreferences `taniku_prefs`, `LOAD_NO_CACHE`, `appassets.androidplatform.net`
- **keystore signing** `keystore.properties` + `release.keystore`, `keyAlias`, `keyPassword`, `storePassword` **gitignored, tidak dicantum**; `taniku-release.keystore` kamu; debug keystore `~/.android/debug.keystore`
- `local.properties` `sdk.dir=/opt/android-sdk`, gitignored; `ANDROID_HOME=/opt/android-sdk`
- Gradle 9.8.2, AGP, JDK 17+, `gradlew`, assets `app/src/main/assets/`
- Waydroid device `192.168.240.112:5555`, `adb`, `com.taniku.app`, app data SharedPreferences

---

## Konfigurasi lokal (gitignored) — model lain WAJIB membaca, bukan ini

| File | Isi |
|------|-----|
| `server/api/config.php` | `db_*`, `smtp_*`, `allowed_origins`, `token_ttl`, `max_payload_bytes` |
| `server/config.example.php` | template `config.php` (non-secret) |
| `local.properties` | `sdk.dir`, `api` URL |
| `keystore.properties` + `*.keystore` | `storeFile`, `storePassword`, `keyAlias`, `keyPassword` |
| `app/gradle.properties`, `~/.gradle/gradle.properties` | Gradle, `android.*`, optional `TANIKU_API` |
| `~/.ssh/id_ed25519_taniku` | SSH key push |
| `~/.android/debug.keystore` | Android debug keystore |
| `~/.git-credentials`, `gh` keyring | GitHub token |

**Jangan commit** secret; `.gitignore`. `taniku-java` sisa rewrite dihapus. Tempat sampah dihapus. `forceResync` dihapus.

---

## Akun uji

- akun test `tunnelbroker.patio957@passinbox.com`, verified. **Password test tidak dicantum** (jangan commit).
- **Kamu menentukan password test terpisah**, bukan di file ini.

---

## Lainnya / kamu tambahkan manual

Kalau ada akun lain, tambah **non-secret** di sini; **password/token di `config.php`/env**, bukan repo.