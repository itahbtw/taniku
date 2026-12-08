# Taniku

Aplikasi pencatatan usahatani cabai. Versi Android kini **native** (Kotlin +
Jetpack Compose) dan memakai REST API PHP/MySQL yang sama dengan website.
Website tetap dibangun dari `index.html`, `styles.css`, dan `app.js`.

Website: **https://taniku.alwaysdata.net/**  
APK: **[GitHub Releases](https://github.com/itahbtw/taniku/releases/latest)**

## Fitur

- Home: musim aktif, ringkasan biaya, panen, laba/rugi, dan aktivitas terbaru
- Lahan & musim tanam; aktivitas, biaya produksi, panen, dan penjualan
  (satu panen bisa dijual ke beberapa pembeli langsung dari form + Catat/Edit;
  sisa panen tetap bisa dijual lagi)
- Laporan laba-rugi (cetak lewat dialog print; teks tetap hitam di dark mode)
- Akun: daftar/masuk dengan konfirmasi password, verifikasi email, lupa kata
  sandi, ganti email/password, keluar dari semua perangkat, dan hapus akun
  (soft-delete 30 hari)
- Sinkronisasi inkremental ke server PHP/MySQL: hanya catatan yang berubah yang
  dikirim, merge per field di perangkat, waktu mengikuti server, refresh token,
  rate-limit, dan percobaan ulang saat versi bentrok
- Undo 6 detik untuk aktivitas/panen yang baru dihapus
- Cadangkan & pulihkan data ke file JSON (berguna tanpa server atau pindah perangkat)
- Mode gelap (tersimpan di perangkat, mengikuti preferensi sistem awal)
- APK native: UI Compose, cetak laporan sebagai PDF native, dan migrasi otomatis
  data APK WebView lama (key penyimpanan yang sama)
- Pencarian selalu tampil di samping tombol Filter; filter lahan, rentang
  tanggal (Aktivitas/Panen), serta lokasi/luas (Lahan)
- Unduh APK, notifikasi update otomatis (maksimal tiap 6 jam, sekali per versi)
- Tetap bisa dipakai tanpa akun dengan data lokal; fallback aset lokal saat
  offline, dan perubahan yang dibuat saat offline otomatis dipulihkan serta
  disinkronkan begitu koneksi kembali
- PWA: `manifest.json` + `sw.js` disertakan saat deploy (dukungan service
  worker tetap tergantung hosting)
- Favicon/logo vektor, menu hamburger di APK, dan tombol web tetap tersedia di
  website

## Kebutuhan build

- JDK 17+ (kompatibel dengan JDK 27 memakai Gradle 9.8.2)
- Android SDK: platform 37 (`compileSdk`), build-tools 37.0.0, platform-tools
- Gradle wrapper 9.8.2 dan Android Gradle Plugin 9.6.0-alpha07 (diunduh otomatis
  saat build pertama). AGP 9 sudah memuat dukungan Kotlin bawaan; plugin Compose
  (`org.jetbrains.kotlin.plugin.compose`) mengikuti versi Kotlin tersebut.

```bash
git clone https://github.com/itahbtw/taniku.git
cd taniku
./gradlew assembleDebug
```

Hasil: `app/build/outputs/apk/debug/app-debug.apk`.

Unit test logika data (merge per field, sinkronisasi, penjualan multi-pembeli,
adopsi edit offline):

```bash
./gradlew :app:testDebugUnitTest
```

## Rilis APK

Tombol unduh website dan *Cek update* memakai `apkUrl` dari
`server/version.json`, misalnya:

```
https://github.com/itahbtw/taniku/releases/download/v2.3.1/taniku-2.3.1.apk
```

Rilis dibuat oleh CI. Untuk merilis versi baru:

```bash
git tag v2.3.1
git push origin v2.3.1
```

Workflow `.github/workflows/release.yml` akan:

1. menghitung `versionCode` dari tag,
2. membangun `assembleRelease`,
3. menolak APK yang masih memakai debug key,
4. meng-upload satu file: `taniku-<versi>.apk`.

Pre-release adalah default. Isi versi dengan suffix, misalnya
`2.6.0-beta.1`, dan isi `version_code` di bawah versi stabil berikutnya
(misalnya `20599` untuk stabil `2.6.0` = `20600`). Pre-release tidak mengubah
`version.json`; hanya `version-beta.json` yang diperbarui.

Setelah release jadi, perbarui `server/version.json` agar fitur cek update
menunjuk ke versi tersebut, lalu jalankan workflow **Deploy Taniku ke
alwaysdata**.

### Secret yang dibutuhkan

Tambahkan di **Settings → Secrets and variables → Actions**:

- `ANDROID_KEYSTORE_BASE64` — isi file `.jks` yang di-encode base64
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`

## Build release bertanda tangan (lokal)

Butuh `keystore/taniku-release.jks` dan `keystore.properties` (keduanya tidak
di-commit). Buat sekali, lalu **backup keduanya** — tanpa file ini kamu tidak
bisa merilis update dengan signature yang sama.

```bash
mkdir -p keystore
keytool -genkeypair -v \
  -keystore keystore/taniku-release.jks \
  -alias taniku \
  -keyalg RSA -keysize 4096 -validity 10000 \
  -dname "CN=Taniku, O=Taniku, C=ID"

cat > keystore.properties <<'EOF'
storeFile=keystore/taniku-release.jks
storePassword=GANTI_PASSWORD
keyAlias=taniku
keyPassword=GANTI_PASSWORD
EOF

./gradlew assembleRelease
```

Hasil: `app/build/outputs/apk/release/app-release.apk`.

Untuk mengisi secret CI:

```bash
base64 -w0 keystore/taniku-release.jks
```

## Struktur & pengembangan

- `index.html`, `styles.css`, `app.js` — website Taniku
- `manifest.json`, `sw.js`, `icon-*.png` — dukungan PWA website
- `server/api/` — REST API PHP (auth + sync)
- `server/schema.sql` — skema MySQL
- `scripts/write-config.php` — membuat `config.php` saat deploy dari secrets
- `tests/` — unit test web (sinkronisasi, merge, offline fallback, penjualan
  multi-pembeli) dan test skema
- `app/src/main/java/com/taniku/app/` — aplikasi Android native:
  - `data/` — model JSON, mesin merge per field, repository sinkronisasi,
    klien API, penyimpanan lokal, dan pembuat PDF laporan
  - `ui/screens/` — Home, Lahan, Aktivitas, Panen, Laporan
  - `ui/components/` — form, dialog akun/auth, komponen bersama
  - `app/src/test/java/com/taniku/app/data/` — unit test logika data
- `.github/workflows/test.yml` — PHP lint, cek JS, unit test JS, test MySQL,
  dan unit test Android
- `.github/workflows/release.yml` — publish APK
- `.github/workflows/deploy.yml` — deploy manual ke alwaysdata

## Backend & hosting

Backend PHP/MySQL dipasang di alwaysdata (`https://taniku.alwaysdata.net/`).
Panduan lengkap ada di
[`server/README.md`](server/README.md). Konfigurasi database dan SMTP ada di
`server/api/config.php` (tidak di-commit; salin dari `config.example.php`).

## Catatan

- Upgrade dari APK WebView lama cukup dilakukan seperti biasa (applicationId
  dan signature sama). Saat pertama dibuka, data dari penyimpanan lama
  (termasuk edit offline) dimigrasikan otomatis ke aplikasi native.
- Backend native dan website memakai API yang sama; tidak ada perubahan
  protokol sinkronisasi.
- `manifest.json`, `sw.js`, dan ikon PWA ikut di-deploy untuk website. Jika hosting
  memblokir service worker, website tetap berjalan normal.
- Logout menyembunyikan data akun dari tampilan. Data lokal tetap tersimpan
  dengan key akun dan dimuat lagi saat akun yang sama masuk kembali.
- `local.properties` berisi lokasi Android SDK dan tidak perlu di-commit.
- Password/token tidak pernah disimpan di repository.
