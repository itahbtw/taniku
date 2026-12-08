# Tugas Tester Taniku

Dokumen ini merangkum tanggung jawab dan checklist pengujian APK Android serta
website Taniku. Tester tidak perlu memperbaiki kode; fokusnya menemukan masalah,
mencatat langkah reproduksi, dan memastikan perbaikan benar-benar bekerja.

## Tanggung jawab utama

1. Menguji build **pre-release/beta** sebelum dianggap stabil.
2. Memeriksa kesamaan perilaku antara **APK** dan **website**.
3. Menguji kondisi normal, data kosong, data besar, dan koneksi buruk.
4. Mencatat bug dengan langkah reproduksi yang jelas.
5. Menguji ulang bug setelah diperbaiki.
6. Tidak memakai data usaha asli tanpa cadangan.

## Persiapan

- Pasang APK beta terbaru dari GitHub Pre-release.
- Siapkan akun uji, bukan akun pengguna asli.
- Siapkan minimal:
  - satu HP Android,
  - satu browser desktop,
  - koneksi WiFi dan data seluler,
  - kondisi tanpa internet (mode pesawat).
- Cadangkan data sebelum menguji restore atau perubahan besar.
- Catat versi aplikasi, tipe HP, versi Android, browser, dan waktu pengujian.

## Checklist pengujian

### 1. Instalasi dan pembaruan

- [ ] APK bisa dipasang di perangkat baru.
- [ ] APK baru bisa memperbarui APK lama tanpa menghapus data.
- [ ] Versi aplikasi tampil benar di menu Tentang.
- [ ] Kanal stabil dan beta menampilkan manifest yang benar.
- [ ] Pre-release tidak muncul di kanal stabil.
- [ ] Dialog update menampilkan changelog dan tombol unduh bekerja.
- [ ] Notifikasi update muncul saat aplikasi tertutup, maksimal sekali per versi.

### 2. Akun dan autentikasi

- [ ] Daftar akun baru dan terima email verifikasi.
- [ ] Login sebelum verifikasi ditolak dengan pesan jelas.
- [ ] Login, logout, dan logout semua perangkat.
- [ ] Lupa kata sandi mengirim tautan yang benar.
- [ ] Tautan reset membuka halaman/dialog reset, bukan halaman depan.
- [ ] Reset dengan kata sandi salah atau token kedaluwarsa ditolak.
- [ ] Ganti email, ganti kata sandi, dan hapus akun.
- [ ] Sesi kedaluwarsa menampilkan ajakan masuk lagi.

### 3. Data usaha

- [ ] Tambah, edit, dan hapus lahan.
- [ ] Musim tanam: buat, pilih aktif, ganti aktif, dan tutup musim.
- [ ] Aktivitas: tambah, edit, hapus, tanggal, biaya, jumlah, satuan.
- [ ] Panen: tambah, edit, hapus, dan beberapa pembeli/penjualan.
- [ ] Laporan: total biaya, panen, penjualan, laba/rugi, margin.
- [ ] Cetak/PDF laporan.
- [ ] Menghapus lahan/musim tidak menghapus data milik musim lain.

### 4. Sinkronisasi APK ↔ web

- [ ] Data dari APK muncul di web setelah sinkron.
- [ ] Data dari web muncul di APK setelah sinkron.
- [ ] Edit di dua tempat tidak menghilangkan perubahan.
- [ ] Hapus di satu tempat ikut terhapus di tempat lain.
- [ ] Konflik versi memunculkan dialog penyelesaian.
- [ ] “Sinkron ulang” mencoba lagi.
- [ ] “Pakai server” mengambil data server dan membuang perubahan lokal.
- [ ] Perubahan offline terkirim setelah koneksi kembali.
- [ ] Musim aktif tidak kembali ke item pertama setelah sinkron.

### 5. Pencarian dan filter

- [ ] Pencarian nama lahan, lokasi, dan komoditas.
- [ ] Filter komoditas di Lahan, Aktivitas, dan Panen.
- [ ] Filter lokasi dan rentang luas di Lahan.
- [ ] Filter lahan dan tanggal di Aktivitas/Panen.
- [ ] Indikator filter aktif muncul di dalam tombol.
- [ ] Ringkasan filter tampil di bawah kolom pencarian.
- [ ] Tombol × menghapus isi pencarian.
- [ ] Tombol Hapus/Reset mengembalikan daftar penuh.
- [ ] Hasil kosong menampilkan pesan yang membantu.

### 6. Gambar dan komoditas

- [ ] Semua komoditas bisa dipilih: Cabai, Tomat, Terong, Jagung, Padi, Kangkung, Bawang Merah, Kedelai, Sawit, Lainnya.
- [ ] Komoditas dengan foto menampilkan gambar yang sesuai.
- [ ] Komoditas tanpa foto tetap tampil rapi tanpa gambar.
- [ ] Isian “Lainnya” menyimpan nama komoditas bebas.
- [ ] Gambar tidak terpotong aneh di kartu musim.
- [ ] Tema terang dan gelap sama-sama terbaca.

### 7. Tema dan tampilan

- [ ] Mode sistem, terang, dan gelap.
- [ ] Semua palet warna bisa dipilih dan tersimpan setelah restart.
- [ ] Mode Monet hanya muncul di Android 12+.
- [ ] Kontras teks dan ikon tetap baik.
- [ ] Navigasi bawah: indikator hanya di item aktif.
- [ ] Ukuran ikon navigasi tidak berubah saat pindah menu.
- [ ] Kartu, judul halaman, dan jarak antarkartu konsisten.

### 8. Cadangan dan pemulihan

- [ ] Export cadangan biasa.
- [ ] Export cadangan terkunci kata sandi.
- [ ] Import cadangan biasa.
- [ ] Import cadangan terkunci dengan kata sandi benar.
- [ ] Kata sandi salah ditolak tanpa merusak data.
- [ ] Cadangan APK bisa dibuka di web dan sebaliknya.
- [ ] Konfirmasi ringkasan jumlah data tampil sebelum restore.
- [ ] Data lama diganti hanya setelah konfirmasi.

### 9. Offline dan koneksi

- [ ] Mode pesawat: data tetap bisa dibaca dan diubah.
- [ ] Badge Offline hanya muncul saat benar-benar tanpa koneksi.
- [ ] Setelah koneksi kembali, badge hilang dan sinkron berjalan.
- [ ] Tidak ada data hilang saat aplikasi ditutup dalam keadaan offline.
- [ ] Koneksi lambat/terputus tidak membuat aplikasi macet.

### 10. Kasus batas

- [ ] Nominal sampai miliaran tetap tampil di kartu Home.
- [ ] Nama lahan/komoditas yang sangat panjang.
- [ ] Banyak lahan, aktivitas, dan panen.
- [ ] Tanggal tidak valid atau rentang tanggal terbalik.
- [ ] Angka nol, negatif, dan desimal.
- [ ] Rotasi layar dan ukuran font besar.
- [ ] Data kosong di setiap halaman.
- [ ] Token atau file cadangan rusak.

### 11. Aksesibilitas

- [ ] TalkBack membaca tombol, ikon, dan judul dengan benar.
- [ ] Semua tombol ikon punya label.
- [ ] Touch target minimal 48 dp.
- [ ] Kontras teks memenuhi standar.
- [ ] Aplikasi tetap bisa dipakai dengan font sistem besar.
- [ ] Navigasi keyboard di web.

### 12. Keamanan dan privasi

- [ ] HTTPS aktif di web.
- [ ] Logout menyembunyikan data akun dari perangkat.
- [ ] Hapus akun benar-benar menghapus data server.
- [ ] Tidak ada kata sandi/token di log atau tangkapan layar.
- [ ] File cadangan berisi data pribadi disimpan dengan aman.
- [ ] Halaman yang butuh login tidak bisa dibuka tanpa sesi.

### 13. Web dan PWA

- [ ] Halaman bisa dibuka di Firefox dan Chrome.
- [ ] Refresh tidak menghilangkan sesi/data.
- [ ] Tombol unduh APK mengarah ke APK versi terbaru.
- [ ] Service worker memperbarui aset tanpa halaman rusak.
- [ ] Tautan reset, halaman Lahan, Aktivitas, Panen, dan Laporan.
- [ ] Layout tetap baik di layar HP dan desktop.

## Format laporan bug

```
Judul:
Versi aplikasi:
Perangkat / browser:
Langkah reproduksi:
1.
2.
3.
Hasil yang diharapkan:
Hasil sebenarnya:
Frekuensi: selalu / kadang / sekali
Bukti: screenshot / rekaman / log
```

## Tingkat keparahan

- **Kritis** — data hilang, tidak bisa login, aplikasi crash, kebocoran data.
- **Tinggi** — fitur utama gagal, sinkronisasi rusak, pembayaran/penjualan salah.
- **Sedang** — tampilan rusak, filter salah, pesan tidak jelas.
- **Rendah** — salah ketik, jarak, ikon, atau polesan kecil.

## Kriteria rilis stabil

- Tidak ada bug kritis atau tinggi yang terbuka.
- Semua alur utama lulus di APK dan web.
- Sinkronisasi dua arah dan pemulihan cadangan sudah diuji.
- Bug dari beta sebelumnya sudah diuji ulang.
- `version.json` stabil hanya diperbarui setelah hasil beta disetujui.
