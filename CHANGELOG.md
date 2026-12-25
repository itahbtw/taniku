# Changelog

Perubahan yang terlihat oleh pengguna, dikelompokkan menurut rilis berdasarkan
riwayat git. Tidak ada tanggal atau nomor versi yang ditambahkan di luar tag
yang sudah ada.

## Belum dirilis (di atas `v2.6.2`)

- Ekspor CSV untuk Lahan, Aktivitas, Panen, dan Saprotan di web dan Android,
  dengan quoting RFC 4180 dan penetralan awalan rumus spreadsheet (`=`, `+`,
  `-`, `@`).
- Notifikasi lokal Android saat stok Saprotan jatuh di bawah batas minimum
  (memakai izin `POST_NOTIFICATIONS` yang sudah ada); badge stok menipis di web
  dan Android tetap ada.
- Duplikat cepat Aktivitas di web dan Android: entri baru bertanggal hari ini
  lewat jalur simpan biasa, setelah konfirmasi.
- Grafik perbandingan Pendapatan vs Biaya di Home dan Laporan, kedua platform.
- Tombol aksi pada empty state daftar (Lahan, Aktivitas, Panen, Saprotan) dan
  riwayat kosong di Home.
- Hover tint + angkatan kartu pada daftar, baris menu, dan tile musim; feedback
  tekan dan fokus navigasi bawah mengikuti bentuk pil, bukan kotak.
- Urutan riwayat Beranda pada tanggal sama mengikuti id terbaru (paritas
  Android), dan sudut tile metrik berkelompok dihasilkan per posisi di web
  (paritas Android).
- Ringkasan bahasa Inggris di awal README.
- Perbaikan internal: pemecahan `TanikuRepository`/`Forms`/`AppRoot`, delegasi
  event web, token CSS, dan konsolidasi aturan mati.

## `2.6.3-beta.5` (tag belum dibuat; manifest `server/version-beta.json`)

- Sudut tile metrik mengikuti posisi grup di Android, menjaga tampilan
  berkelompok yang sama dengan web.

## `v2.6.2`

- Angka kuantitas kartu Panen dan Saprotan ditebalkan agar mudah dibaca.
- Tampilan dan fitur web disamakan dengan aplikasi Android 2.6.1.

## `v2.6.0`

- Pilihan satuan per penjualan pada panen; satuan tak sebanding (mis. ikat vs
  kg) tidak dihitung ke sisa panen.
- Urutan Saprotan berdasarkan waktu terakhir diubah, tambah stok item lama
  tanpa masuk mode edit, dan bar stok penuh setelah restok.
- Timestamp lengkap pada catatan, label "Beranda", tur panduan coach marks,
  dan aksi pada empty state Laporan.
- Stok Saprotan turunan, pilihan banyak item, filter, dan laporan musim lampau.
