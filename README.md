# Taniku (Android)

Aplikasi Android untuk manajemen usahatani sederhana. Tampilan dan logika
berada di `index.html` yang dibungkus WebView native agar berjalan offline
sebagai APK.

APK release tersedia di halaman
[Releases](https://github.com/itahbtw/taniku/releases/latest).

## Fitur

- Home: musim aktif, biaya, total panen, laba, dan aktivitas terbaru
- Lahan dan musim tanam
- Catatan aktivitas dan biaya produksi
- Catatan panen dan penjualan
- Laporan laba-rugi (bisa dicetak lewat dialog print Android)
- Data tersimpan lokal di WebView (`localStorage`)
- **Akun (daftar/masuk)** dengan konfirmasi password, verifikasi email, lupa
  kata sandi, ganti email/password, keluar dari semua perangkat, dan hapus akun
- Sinkronisasi inkremental ke server PHP/MySQL: hanya catatan yang berubah yang
  dikirim, merge per field di server, waktu mengikuti server, refresh token,
  rate-limit, dan soft-delete akun 30 hari
- Tempat sampah untuk memulihkan catatan yang dihapus
- **Merge per catatan**: perubahan dari beberapa perangkat digabungkan, bukan
  ditimpa seluruhnya; penghapusan ikut tersinkron
- Mode gelap (toggle di header website / menu aplikasi, mengikuti preferensi
  sistem pada kunjungan pertama, tersimpan di perangkat)
- Website punya favicon, logo yang bisa diklik untuk kembali ke beranda, tombol
  unduh APK, pencarian & filter tanggal, aksi massal ringan (tampil lebih
  banyak), undo hapus, jadwal musim, dan ekspor laporan CSV
- Aplikasi memakai menu hamburger: akun, tema, cek update, tentang, dan
  keluar/masuk
- Notifikasi otomatis saat ada versi aplikasi baru (sekali per versi, maksimal
  tiap 6 jam pengecekan)
- Tetap bisa dipakai offline tanpa akun
- Kode dipisah menjadi `index.html`, `styles.css`, `app.js`, dan `chart.umd.min.js`;
  ada unit test sinkronisasi (`tests/`) dan workflow CI (`test.yml`)
- Saat pertama dipasang, aplikasi dimulai tanpa data; pengguna menambahkan
  lahan dan musim tanam sendiri

## Kebutuhan

- JDK 17+ (kompatibel dengan JDK 27 memakai Gradle 9.8.2)
- Android SDK: platform 37 (`compileSdk`), build-tools 36.0.0, platform-tools
- Gradle wrapper 9.8.2 dan Android Gradle Plugin 9.6.0-alpha07 (di-download
  otomatis saat build pertama)

## Build

```bash
git clone https://github.com/itahbtw/taniku.git
cd taniku
./gradlew assembleDebug
```

APK dihasilkan di:

```
app/build/outputs/apk/debug/app-debug.apk
```

## Rilis APK ke GitHub

Tombol unduh di website dan fitur *Cek update* mengarah ke:
`https://github.com/itahbtw/taniku/releases/latest/download/taniku.apk`.

Untuk publish versi baru:

```bash
# build APK lokal, lalu salin ke folder apk/
./gradlew assembleDebug
cp app/build/outputs/apk/debug/app-debug.apk apk/taniku.apk

git add apk/taniku.apk && git commit -m "Update APK"
git push origin main
git tag v1.4.2
git push origin v1.4.2
```

Workflow `.github/workflows/release.yml` akan meng-upload `apk/taniku.apk`
sebagai aset Release. Nama aset wajib `taniku.apk` agar tautan `latest`
tetap valid. (Build tidak dilakukan di Actions karena instalasi SDK di sana
tidak stabil; APK sudah disiapkan lokal.)

## Build release (bertanda tangan)

Build release memakai keystore lokal yang tidak di-commit:

- `keystore/taniku-release.jks`
- `keystore.properties` (berisi path, alias, dan password)

Keduanya wajib dicadangkan. Jika hilang, APK dengan `applicationId` yang sama
tidak bisa diperbarui lagi.

```bash
./gradlew assembleRelease
```

Hasil:

```
app/build/outputs/apk/release/app-release.apk
```

APK release ditandatangani dengan skema v2.

## Pasang ke perangkat

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Mengubah tampilan

Edit `index.html` di folder ini, lalu build ulang. Task `syncWebAssets`
otomatis menyalin `index.html` dan `chart.umd.min.js` ke
`app/src/main/assets/` sebelum build, jadi tidak perlu menyalin manual.

Chart.js dimuat terpisah dan baru diambil saat halaman Laporan dibuka, sehingga
proses start aplikasi tidak perlu mem-parse seluruh bundle grafik.

## Website + akun + sinkronisasi

Folder `server/` berisi backend PHP + MySQL (REST API) yang bisa dipasang di
shared hosting seperti InfinityFree. Panduan lengkap ada di
[`server/README.md`](server/README.md). Ringkasnya:

Sudah dipasang di **https://taniku.infinityfree.me/**. Untuk memasang di
 hosting lain:

1. Buat domain/subdomain + database MySQL di hosting, import `server/schema.sql`.
2. Salin `server/api/config.example.php` menjadi `server/api/config.php`, isi
   kredensial dan daftar domain yang diizinkan.
3. Upload `index.html`, `chart.umd.min.js` ke folder domain, dan isi
   `server/api/` ke folder `api/` di dalamnya.

Halaman website dan APK memakai `index.html` yang sama. Karena InfinityFree
memblokir AJAX lintas domain, APK memuat halaman online agar sinkronisasi
berjalan same-origin. Saat offline, APK memakai aset lokal dan akan membuka
versi online lagi saat koneksi kembali.

## Catatan

- `local.properties` berisi lokasi Android SDK dan tidak perlu di-commit.
- `server/api/config.php` berisi password database dan sengaja tidak
  di-commit.
- Menghapus data aplikasi akan menghapus data Taniku di perangkat itu, tetapi
  data yang sudah tersinkron bisa diambil lagi dengan masuk ke akun yang sama.
- Build release memakai R8 (minify + resource shrink). APK kini memerlukan
  izin `INTERNET` untuk sinkronisasi.
- Kunci JavaScript bridge (`TanikuAndroid`) dijaga lewat
  `app/proguard-rules.pro` agar tetap bisa dipanggil setelah minifikasi.
