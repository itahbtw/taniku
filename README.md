# Taniku

## English overview

Taniku is a farm bookkeeping app for chili growers, available as a native
Android app (Kotlin + Jetpack Compose) and a web/PWA frontend backed by the
same PHP/MySQL REST API. It records plots and growing seasons, farm activities
and costs, harvests and multi-buyer sales, and derived saprotan (input) stock
that is deducted when related activities are saved. Reports show profit/loss
and cost-vs-income comparisons; local JSON backup (optionally password locked),
CSV export, and incremental offline-first sync are supported across both
platforms. The UI is in Indonesian.

Web: **https://taniku.alwaysdata.net/**  
APK: **[GitHub Releases](https://github.com/itahbtw/taniku/releases/latest)**

---

Aplikasi pencatatan usahatani cabai. Versi Android kini **native** (Kotlin +
Jetpack Compose) dan memakai REST API PHP/MySQL yang sama dengan website.
Website dibangun dari folder `web/` (`web/index.html`, `web/styles.css`, dan `web/app.js` yang dirakit dari `web/js/parts/*.js` lewat `scripts/build-web.sh`).

Website: **https://taniku.alwaysdata.net/**  
APK: **[GitHub Releases](https://github.com/itahbtw/taniku/releases/latest)**

## Fitur

- Home: musim aktif, ringkasan biaya, panen, laba/rugi, aktivitas terbaru,
  dan riwayat gabungan termasuk gerakan stok Saprotan
- Lahan & musim tanam; aktivitas, biaya produksi, panen, dan penjualan
  (satu panen bisa dijual ke beberapa pembeli langsung dari form + Catat/Edit;
  sisa panen tetap bisa dijual lagi)
- Tab Saprotan: stok pupuk, pestisida, benih/bibit, dan alat dengan stok
  derivatif (berkurang otomatis saat dipakai aktivitas yang relevan),
  kapasitas stok, riwayat gerakan stok, dan nilai terpakai yang ikut
  diperhitungkan ke biaya produksi
- Laporan laba-rugi (cetak lewat dialog print; teks tetap hitam di dark mode)
- Akun: daftar/masuk dengan konfirmasi password, verifikasi email, lupa kata
  sandi, ganti email/password, keluar dari semua perangkat, dan hapus akun
  (soft-delete 30 hari)
- Sinkronisasi inkremental ke server PHP/MySQL: hanya catatan yang berubah yang
  dikirim, merge per field di perangkat, waktu mengikuti server, refresh token,
  rate-limit, dan percobaan ulang saat versi bentrok
- Undo 6 detik untuk aktivitas/panen yang baru dihapus
- Cadangkan & pulihkan data ke file JSON, dapat dikunci kata sandi
  (berguna tanpa server atau pindah perangkat)
- Tema Sistem/Terang/Gelap/AMOLED dan enam palet warna (tersimpan di
  perangkat, mengikuti preferensi sistem di awal)
- Tur produk (coach marks) saat pertama dibuka, bisa diulang dari Bantuan
- Mode pilih banyak (ketuk lama) dengan hapus massal di daftar Lahan,
  Aktivitas, Panen, dan Saprotan
- APK native: UI Compose, cetak laporan sebagai PDF native, dan migrasi otomatis
  data APK WebView lama (key penyimpanan yang sama)
- Pencarian selalu tampil di samping tombol Filter; filter lahan, rentang
  tanggal (Aktivitas/Panen), serta lokasi/luas (Lahan)
- Unduh APK, notifikasi update otomatis (maksimal tiap 6 jam, sekali per versi)
- Tetap bisa dipakai tanpa akun dengan data lokal; perubahan yang dibuat
  saat offline tersimpan di perangkat dan tersinkron otomatis begitu koneksi
  kembali. Website juga tersedia sebagai PWA yang dapat dipasang
- PWA: `manifest.json` + `sw.js` disertakan saat deploy (dukungan service
  worker tetap tergantung hosting)
- Website paritas aplikasi: kelima tab (Home, Lahan, Aktivitas, Panen,
  Saprotan), laporan, tema dan palet, bantuan/FAQ, dan menu yang sama;
  *Unduh aplikasi* di web membuka rilis terbaru GitHub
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

Unit test web (Node) dan perakitan web:

```bash
sh scripts/build-web.sh
for f in tests/*.test.js; do node "$f"; done
```

## Rilis APK

*Cek update* di aplikasi membaca manifest `version.json` (stabil) atau
`version-beta.json` (beta) sesuai kanal yang dipilih pengguna, sedangkan
*Unduh aplikasi* di website langsung membuka rilis terbaru di GitHub.
URL APK pada manifest menunjuk file di GitHub, misalnya:

```
https://github.com/itahbtw/taniku/releases/download/v2.6.2/taniku-2.6.2.apk
```

Rilis dibuat oleh CI lewat workflow **Publish APK Release**
(`.github/workflows/release.yml`), dipicu manual dari tab Actions atau
dengan push tag `v*`:

```bash
git tag v2.6.2
git push origin v2.6.2
```

Workflow tersebut akan:

1. menghitung `versionCode` dari nama versi: `((major*10000+minor*100+patch)*100) + offset`, dengan offset `1..98` untuk pre-release dan `99` untuk versi stabil (jadi stabil selalu menimpa beta),
2. membangun `assembleRelease`,
3. menolak APK yang masih memakai debug key,
4. meng-upload satu file: `taniku-<versi>.apk`.

Mode stabil (`prerelease=false`): rilis diterbitkan sebagai rilis terbaru
GitHub (bukan pre-release) dan workflow memperbarui `server/version.json`
**dan** `server/version-beta.json` agar keduanya menunjuk APK stabil
tersebut; perubahan manifest di-commit bot ke `main`. Mode pre-release
(default workflow): nama versi wajib memakai suffix, misalnya
`2.6.0-beta.1`, dan hanya `version-beta.json` yang diperbarui.

Manifest produksi di server diperbarui lewat workflow **Deploy Taniku ke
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

- `web/` — website Taniku (`index.html`, `styles.css`, `app.js` hasil rakitan `web/js/parts/*.js`)
- `web/manifest.json`, `web/sw.js`, `web/icon-*.png` — dukungan PWA website
- `server/api/` — REST API PHP (auth + sync)
- `server/schema.sql` — skema MySQL
- `scripts/write-config.php` — membuat `config.php` saat deploy dari secrets
- `scripts/build-web.sh` — merakit `web/app.js` dari `web/js/parts/*.js`
- `tests/` — unit test web (sinkronisasi, merge, offline fallback, penjualan
  multi-pembeli), fixture kontrak bersama JS-x-Kotlin, dan test skema
- `app/src/main/java/com/taniku/app/` — aplikasi Android native:
  - `data/` — model JSON, mesin merge per field, repository sinkronisasi,
    klien API, penyimpanan lokal, dan pembuat PDF laporan
  - `ui/screens/` — Home, Lahan, Aktivitas, Panen, Saprotan, Laporan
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

## Kredit foto komoditas

Foto pada kartu "Musim aktif" di aplikasi Android dan situs web berasal dari
[Wikimedia Commons](https://commons.wikimedia.org/). Foto sudah dipotong
(crop) dan diperkecil untuk kebutuhan tampilan kartu.

| Komoditas | Berkas asli | Fotografer | Lisensi | Sumber |
| --- | --- | --- | --- | --- |
| Cabai | Shan Hills, Myanmar, Red chili pepper plant.jpg | Vyacheslav Argenberg | CC BY 4.0 | [Commons](https://commons.wikimedia.org/wiki/File:Shan_Hills,_Myanmar,_Red_chili_pepper_plant.jpg) |
| Tomat | Solanum lycopersicum 'Brandywine Red' (tomato), ripe fruits on the plant (SaatPilot).jpg | Steffen Bauer (www.saatpilot.de) | CC BY 4.0 | [Commons](https://commons.wikimedia.org/wiki/File:Solanum_lycopersicum_%27Brandywine_Red%27_(tomato),_ripe_fruits_on_the_plant_(SaatPilot).jpg) |
| Terong | Eggplant, Farmers Market 20090828.10D.51884.P1 SML (3869527982).jpg | See-ming Lee | CC BY-SA 2.0 | [Commons](https://commons.wikimedia.org/wiki/File:Eggplant,_Farmers_Market_20090828.10D.51884.P1_SML_(3869527982).jpg) |
| Jagung | Starr-110621-6260-Zea mays-cv Sugar Dots cob-Hawea Pl Olinda-Maui (25070939936).jpg | Forest and Kim Starr | CC BY 3.0 us | [Commons](https://commons.wikimedia.org/wiki/File:Starr-110621-6260-Zea_mays-cv_Sugar_Dots_cob-Hawea_Pl_Olinda-Maui_(25070939936).jpg) |
| Padi | Rice grains (IRRI).jpg | IRRI Images | CC BY 2.0 | [Commons](https://commons.wikimedia.org/wiki/File:Rice_grains_(IRRI).jpg) |
| Kangkung | Ipomoea aquatica (water spinach), harvested stems and leaves (SaatPilot).jpg | Steffen Bauer (www.saatpilot.de) | CC BY 4.0 | [Commons](https://commons.wikimedia.org/wiki/File:Ipomoea_aquatica_(water_spinach),_harvested_stems_and_leaves_(SaatPilot).jpg) |
| Bawang | YosriBawangMerah.jpg | Yosri | GFDL | [Commons](https://commons.wikimedia.org/wiki/File:YosriBawangMerah.jpg) |
| Sawit | Buah kelapa sawit hybrida.jpg | Yohanafrile | CC BY-SA 4.0 | [Commons](https://commons.wikimedia.org/wiki/File:Buah_kelapa_sawit_hybrida.jpg) |

Teks lisensi lengkap tersedia di halaman sumber masing-masing.

## Screenshot

Contoh tampilan dengan data demo (lebar ponsel):

- [Beranda web](docs/screenshots/web-home.png)
- [Laporan web](docs/screenshots/web-laporan.png)
- [Mode gelap web](docs/screenshots/web-dark.png)
- [Sheet Tema & warna web](docs/screenshots/web-theme-sheet.png)
- [Beranda Android](docs/screenshots/android-home.png)

Perubahan pengguna dirangkum di [CHANGELOG.md](CHANGELOG.md).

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
