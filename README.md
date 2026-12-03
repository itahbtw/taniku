# Taniku

Aplikasi pencatatan usahatani cabai. Antarmuka dibangun dari `index.html`,
`styles.css`, dan `app.js`, lalu dibungkus WebView Android menjadi APK. Versi
website dan APK memakai file yang sama sehingga tampilannya selaras.

Website: **https://taniku.infinityfree.me/**  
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
- Mode gelap (tersimpan di perangkat, mengikuti preferensi sistem awal)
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
  saat build pertama)

```bash
git clone https://github.com/itahbtw/taniku.git
cd taniku
./gradlew assembleDebug
```

Hasil: `app/build/outputs/apk/debug/app-debug.apk`.

## Rilis APK

Tombol unduh website dan *Cek update* memakai:

```
https://github.com/itahbtw/taniku/releases/latest/download/taniku.apk
```

Rilis dibuat oleh CI. APK di `apk/taniku.apk` hanya cadangan lokal; aset rilis
yang dipakai tombol unduh selalu berasal dari GitHub Releases. Untuk merilis
versi baru:

```bash
git tag v1.1.0
git push origin v1.1.0
```

Workflow `.github/workflows/release.yml` akan:

1. menghitung `versionCode` dari tag,
2. membangun `assembleRelease`,
3. menolak APK yang masih memakai debug key,
4. meng-upload `taniku.apk` dan `taniku-<versi>.apk`.

Setelah release jadi, perbarui `server/version.json` agar fitur cek update
menunjuk ke versi tersebut, lalu jalankan workflow **Deploy Taniku ke
InfinityFree**.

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

- `index.html` — markup
- `styles.css` — seluruh gaya, termasuk dark mode dan layout mobile
- `app.js` — logika aplikasi, sinkronisasi, dan UI
- `manifest.json`, `sw.js`, `icon-*.png` — dukungan PWA
- `server/api/` — REST API PHP (auth + sync)
- `server/schema.sql` — skema MySQL
- `scripts/write-config.php` — membuat `config.php` saat deploy dari secrets
- `tests/` — unit test sinkronisasi, merge, offline fallback, penjualan multi-pembeli, dan test skema
- `.github/workflows/test.yml` — PHP lint, cek JS, unit test, test MySQL
- `.github/workflows/release.yml` — publish APK
- `.github/workflows/deploy.yml` — deploy manual ke InfinityFree

Task `syncWebAssets` menyalin `index.html`, `styles.css`, `app.js`, dan
`chart.umd.min.js` ke `app/src/main/assets/` sebelum build.

## Backend & hosting

Backend PHP/MySQL dipasang di InfinityFree. Panduan lengkap ada di
[`server/README.md`](server/README.md). Konfigurasi database dan SMTP ada di
`server/api/config.php` (tidak di-commit; salin dari `config.example.php`).

## Catatan

- `manifest.json`, `sw.js`, dan ikon PWA ikut di-deploy. Jika hosting memblokir
  service worker, aplikasi tetap berjalan normal sebagai website biasa.
- Logout menyembunyikan data akun dari tampilan. Data lokal tetap tersimpan
  dengan key akun dan dimuat lagi saat akun yang sama masuk kembali.
- `local.properties` berisi lokasi Android SDK dan tidak perlu di-commit.
- Password/token tidak pernah disimpan di repository.
