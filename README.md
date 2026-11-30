# Taniku

Aplikasi pencatatan usahatani cabai. Antarmuka dibangun dari `index.html`,
`styles.css`, dan `app.js`, lalu dibungkus WebView Android menjadi APK. Versi
website dan APK memakai file yang sama sehingga tampilannya selaras.

Website: **https://taniku.infinityfree.me/**  
APK: **[GitHub Releases](https://github.com/itahbtw/taniku/releases/latest)**

## Fitur

- Home: musim aktif, ringkasan biaya, panen, laba/rugi, dan aktivitas terbaru
- Lahan & musim tanam; aktivitas, biaya produksi, panen, dan penjualan
- Laporan laba-rugi (cetak lewat dialog print; teks tetap hitam di dark mode)
- Akun: daftar/masuk dengan konfirmasi password, verifikasi email, lupa kata
  sandi, ganti email/password, keluar dari semua perangkat, dan hapus akun
  (soft-delete 30 hari)
- Sinkronisasi inkremental ke server PHP/MySQL: hanya catatan yang berubah yang
  dikirim, merge per field di server, waktu mengikuti server, refresh token,
  rate-limit, dan percobaan ulang saat versi bentrok
- Tempat sampah untuk memulihkan catatan yang dihapus
- Mode gelap (tersimpan di perangkat, mengikuti preferensi sistem awal)
- Pencarian selalu tampil di samping tombol Filter; filter lahan, rentang
  tanggal (Aktivitas/Panen), serta lokasi/luas (Lahan)
- Unduh APK, notifikasi update otomatis (maksimal tiap 6 jam, sekali per versi)
- Tetap bisa dipakai tanpa akun dengan data lokal; fallback aset lokal saat
  offline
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

Untuk rilis versi baru:

```bash
./gradlew assembleDebug
cp app/build/outputs/apk/debug/app-debug.apk apk/taniku.apk
git add apk/taniku.apk && git commit -m "Update APK"
git push origin main
git tag v2.1.5
git push origin v2.1.5
```

Workflow `.github/workflows/release.yml` meng-upload `apk/taniku.apk` sebagai
aset Release. Nama aset wajib `taniku.apk`.

## Build release bertanda tangan

Butuh `keystore/taniku-release.jks` dan `keystore.properties` (keduanya tidak
di-commit). Jalankan `./gradlew assembleRelease`.

## Struktur & pengembangan

- `index.html` — markup
- `styles.css` — seluruh gaya, termasuk dark mode dan layout mobile
- `app.js` — logika aplikasi, sinkronisasi, dan UI
- `server/api/` — REST API PHP (auth + sync)
- `server/schema.sql` — skema MySQL
- `tests/` — unit test sinkronisasi dan test skema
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

- Karena InfinityFree memblokir AJAX lintas domain dan PWA/service worker, APK
  memuat halaman online agar sinkronisasi berjalan same-origin.
- `local.properties` berisi lokasi Android SDK dan tidak perlu di-commit.
- Password/token tidak pernah disimpan di repository.
