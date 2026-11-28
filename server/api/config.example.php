<?php
/**
 * Konfigurasi server Taniku.
 * Salin file ini menjadi config.php, isi kredensial database milikmu,
 * lalu JANGAN commit config.php ke GitHub (sudah masuk .gitignore).
 *
 * Di InfinityFree: cPanel -> MySQL Databases -> "New Database" dan "New User".
 * Host database biasanya berbeda dengan host website (lihat detail di cPanel).
 */

return [
    'db_host' => 'sqlXXX.infinityfree.com', // ganti, mis. sql123.infinityfree.com
    'db_name' => 'epiz_xxxxxxx_taniku',     // ganti
    'db_user' => 'epiz_xxxxxxx',            // ganti
    'db_pass' => 'password-database-kamu',  // ganti

    /**
     * Origin yang diizinkan memanggil API (dipakai untuk CORS).
     * Tambahkan domain website kamu setelah domain dibuat.
     * Origin WebView Android sudah include secara default.
     */
    'allowed_origins' => [
        'https://appassets.androidplatform.net',
        'https://GANTI-DENGAN-DOMAIN-KAMU.infinityfreeapp.com',
        // 'https://taniku.epizy.com',
        // 'https://domainkamu.com',
    ],

    // Masa berlaku token login (detik). Default 30 hari.
    'token_ttl' => 60 * 60 * 24 * 30,

    // Batas ukuran payload sinkronisasi (byte). Default 2 MB.
    'max_payload_bytes' => 2 * 1024 * 1024,
];
